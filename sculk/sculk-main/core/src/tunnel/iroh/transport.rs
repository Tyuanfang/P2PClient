//! 双向字节流桥接：iroh QUIC 双向流与 TCP 连接互转。

use std::time::Duration;

use tokio::io::{AsyncRead, AsyncReadExt, AsyncWrite, AsyncWriteExt};

use super::*;

/// 半关闭后等待另一方向排空的超时。
const DRAIN_TIMEOUT: Duration = Duration::from_secs(5);
/// 桥接时每个方向用的拷贝缓冲区大小。
///
/// `tokio::io::copy` 默认只有 8 KiB；游戏流量里既有很小的包（移动、聊天），
/// 也有整块的区块数据，放大到 32 KiB 可以减少系统调用，也更容易凑出接近整包的 QUIC 帧。
const COPY_BUFFER_SIZE: usize = 32 * 1024;

/// 判断桥接错误是否仅表示任一端已经正常或主动断开。
pub(super) fn is_connection_closed(error: &crate::error::SculkError) -> bool {
    let crate::error::SculkError::Tunnel(error) = error else {
        return false;
    };
    let source = match error {
        crate::error::TunnelError::BridgeTcpToQuic(source)
        | crate::error::TunnelError::BridgeQuicToTcp(source) => source,
        _ => return false,
    };
    let Some(error) = source.downcast_ref::<std::io::Error>() else {
        return false;
    };
    matches!(
        error.kind(),
        std::io::ErrorKind::BrokenPipe
            | std::io::ErrorKind::ConnectionReset
            | std::io::ErrorKind::ConnectionAborted
            | std::io::ErrorKind::NotConnected
            | std::io::ErrorKind::UnexpectedEof
    )
}

/// 在 QUIC 双向流与 TCP 连接之间桥接数据。
///
/// 一方向结束后，等待另一方向剩余数据排空（带超时），避免截断。
pub(super) async fn bridge(
    mut send: SendStream,
    mut recv: RecvStream,
    tcp: TcpStream,
) -> crate::Result<()> {
    let (mut tcp_read, mut tcp_write) = tcp.into_split();
    let mut tcp_to_quic = vec![0u8; COPY_BUFFER_SIZE];
    let mut quic_to_tcp = vec![0u8; COPY_BUFFER_SIZE];

    tokio::select! {
        r = copy_with_buffer(&mut tcp_read, &mut send, &mut tcp_to_quic) => {
            let _ = send.finish();
            r.map_err(|e| crate::error::TunnelError::BridgeTcpToQuic(e.into()))?;
            // TCP->QUIC 方向结束，等待 QUIC->TCP 方向排空
            match tokio::time::timeout(
                DRAIN_TIMEOUT,
                copy_with_buffer(&mut recv, &mut tcp_write, &mut quic_to_tcp),
            ).await {
                Ok(result) => {
                    result.map_err(|e| {
                        crate::error::TunnelError::BridgeQuicToTcp(e.into())
                    })?;
                }
                Err(_) => tracing::debug!("quic->tcp drain timed out"),
            }
        }
        r = copy_with_buffer(&mut recv, &mut tcp_write, &mut quic_to_tcp) => {
            r.map_err(|e| crate::error::TunnelError::BridgeQuicToTcp(e.into()))?;
            // QUIC->TCP 方向结束，等待 TCP->QUIC 方向排空
            let drain = tokio::time::timeout(
                DRAIN_TIMEOUT,
                copy_with_buffer(&mut tcp_read, &mut send, &mut tcp_to_quic),
            ).await;
            let _ = send.finish();
            match drain {
                Ok(result) => {
                    result.map_err(|e| {
                        crate::error::TunnelError::BridgeTcpToQuic(e.into())
                    })?;
                }
                Err(_) => tracing::debug!("tcp->quic drain timed out"),
            }
        }
    }

    Ok(())
}

/// 与 `tokio::io::copy` 语义相同，但用调用方给的缓冲区（默认实现只有 8 KiB）。
async fn copy_with_buffer<R, W>(
    reader: &mut R,
    writer: &mut W,
    buffer: &mut [u8],
) -> std::io::Result<u64>
where
    R: AsyncRead + Unpin + ?Sized,
    W: AsyncWrite + Unpin + ?Sized,
{
    let mut copied = 0u64;
    loop {
        let read = reader.read(buffer).await?;
        if read == 0 {
            return Ok(copied);
        }
        writer.write_all(&buffer[..read]).await?;
        copied += read as u64;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn bridge_error(kind: std::io::ErrorKind) -> crate::error::SculkError {
        crate::error::TunnelError::BridgeTcpToQuic(Box::new(std::io::Error::from(kind))).into()
    }

    #[test]
    fn treats_connection_shutdown_as_normal_bridge_end() {
        for kind in [
            std::io::ErrorKind::BrokenPipe,
            std::io::ErrorKind::ConnectionReset,
            std::io::ErrorKind::ConnectionAborted,
            std::io::ErrorKind::NotConnected,
            std::io::ErrorKind::UnexpectedEof,
        ] {
            assert!(is_connection_closed(&bridge_error(kind)));
        }
    }

    #[test]
    fn preserves_unexpected_bridge_errors() {
        assert!(!is_connection_closed(&bridge_error(
            std::io::ErrorKind::Other
        )));
    }
}
