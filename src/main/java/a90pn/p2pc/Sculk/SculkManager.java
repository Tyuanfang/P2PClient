package a90pn.p2pc.Sculk;

import a90pn.p2pc.client.Lang;
import a90pn.p2pc.ffi.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

/**
 * sculk 隧道的唯一管理器（进程内一个，挂在 {@link a90pn.p2pc.P2PC} 上）。
 *
 * <p>状态机：{@code AVAILABLE} → {@code JOIN}/{@code HOST} → {@code IDLE}，{@code ERROR} 为需先
 * {@code close()} 复位的中间态；{@code close()} 幂等且同步，先关订阅、再停隧道（最多等 2 秒）、最后关服务对象，
 * 断线、退出世界同样会触发它。
 *
 * <p>线程约定：{@link #status} / {@link #tunnelStatus} 跨线程读写，故为 volatile；事件回调在守护线程上执行，
 * 界面需自行用 {@code Minecraft.execute} 切回客户端线程，回调抛出的异常由 {@link #emit} 吞掉以免事件泵线程退出；
 * 事件线程内不要直接 {@code close()}，用 {@link #closeAsync()}。
 */
public class SculkManager {

    Logger logger = LoggerFactory.getLogger("SculkManager");
    volatile SculkStatues status;
    TunnelService tunnelService;
    volatile JoinOptions joinOptions;
    volatile HostOptions hostOptions;
    volatile TunnelStatus tunnelStatus;
    volatile boolean isWatching = false;
    volatile boolean isClosing = false;
    /** 上一次上报的路径（relay/rtt），用于过滤核心重复的 PATH_CHANGED。 */
    Boolean lastPathRelay;
    long lastPathRtt;
    volatile SculkClient.Watcher watcher;

    public SculkManager() {
        try {
            SculkClient.ensureLoaded();
            logger.info("[p2pc] sculk FFI 原生库已加载（MC 端口 {}，入站端口 {}）",
                    SculkClient.defaultMcPort(), SculkClient.defaultInletPort());
        } catch (Throwable error) {
            logger.error("[p2pc] sculk FFI 原生库加载失败", error);
        }
        tunnelService = SculkClient.newService();
        status = SculkStatues.AVAILABLE;
    }
    public SculkStatues getStatus() {
        return status;
    }

    public TunnelStatus getTunnelStatus() {
        return tunnelStatus;
    }

    public void join(JoinOptions joinOptions,ClientEvent event) {
        if (status == SculkStatues.JOIN) {
            logger.error("在尝试加入{}时发生错误：已经加入了{}，尝试关闭连接", joinOptions.joinUri(),
                    this.joinOptions == null ? "(未知)" : this.joinOptions.joinUri());
            status = SculkStatues.ERROR;
            closeAsync();
            return;
        }
        if(status == SculkStatues.HOST) {
            logger.error("在尝试加入{}时发生错误，已经是房主了，尝试复位", joinOptions.joinUri());
            status = SculkStatues.ERROR;
            closeAsync();
            return;
        }
        if(status == SculkStatues.ERROR) {
            return;
        }
        if(status == SculkStatues.IDLE) {
            tunnelService = SculkClient.newService();
        }
        status = SculkStatues.JOIN;
        this.joinOptions = joinOptions;
        // startJoin 失败（邀请码过期、端点不可用等）不会有事件回来，主动收尾并回报错误，
        // 避免界面一直等到 45 秒超时。
        tunnelService.startJoin(joinOptions).whenComplete((ignored, error) -> {
            if (error != null) {
                reportStartFailure(event, Lang.s("p2pc.status.join_failed"), error);
            }
        });
        watch(event);
    }
    public void host(HostOptions hostOptions,ClientEvent event) {
        if (status == SculkStatues.JOIN) {
            logger.error("在尝试成为房主时发生错误：处于加入状态");
            return;
        }
        if(status == SculkStatues.HOST) {
            logger.error("已经是房主了");
            return;
        }
        if(status == SculkStatues.ERROR) {
            return;
        }
        if(status == SculkStatues.IDLE) {
            tunnelService = SculkClient.newService();
        }
        status = SculkStatues.HOST;
        this.hostOptions = hostOptions;
        // 同 join：启动失败要主动收尾，避免界面停在「正在创建隧道…」。
        tunnelService.startHost(hostOptions).whenComplete((ignored, error) -> {
            if (error != null) {
                reportStartFailure(event, Lang.s("p2pc.status.host_failed"), error);
            }
        });
        watch(event);
    }

    /**
     * startJoin / startHost 的 future 失败时收尾：复位状态、通知界面、清理隧道。
     * 清理放到守护线程，因为 {@code close()} 会 {@code stop().get(2s)}，在 FFI 执行线程上直调会卡住两秒。
     */
    private void reportStartFailure(ClientEvent event, String message, Throwable error) {
        Throwable cause = error instanceof java.util.concurrent.CompletionException && error.getCause() != null
                ? error.getCause()
                : error;
        logger.error("{}：{}", message, cause.toString());

        this.status = SculkStatues.AVAILABLE;
        emit(event, MassageKind.ERROR, message, cause.getMessage());
        closeAsync();
    }

    /** 在后台线程上跑 {@link #close()}，避免在事件线程/客户端线程上阻塞。 */
    private void closeAsync() {
        Thread cleanup = new Thread(this::close, "p2pc-tunnel-cleanup");
        cleanup.setDaemon(true);
        cleanup.start();
    }

    /**
     * 向界面回调一次事件；界面异常只记日志，不让事件泵线程挂掉。
     * 回调内可能关闭隧道改写状态，因此传入状态快照，保证上报的是事件发生时的状态。
     */
    private void emit(ClientEvent event, MassageKind kind, String message, String reason) {
        try {
            event.clientEvent(status, kind, message, reason);
        } catch (RuntimeException error) {
            logger.warn("[p2pc] 事件回调抛异常（已忽略）", error);
        }
    }

    /** 沿 cause 链判断是否是「隧道没在运行」；CompletableFuture.get 会包一层 ExecutionException。 */
    private static boolean isNotRunning(Throwable error) {
        Throwable current = error;
        for (int depth = 0; current != null && depth < 16; depth++) {
            if (current instanceof ScuLkException.NotRunning) {
                return true;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return false;
    }

    public synchronized void close(){
        if(isClosing) {
            return;
        }
        isClosing = true;
        try {
            if (watcher != null) {
                watcher.close();
                watcher = null;
            }
            isWatching = false;

            if (tunnelService != null) {
                // 先停隧道（最多等 2 秒）再关服务对象；TunnelService 是 UniFFI 原生对象，
                // 不 close() 要等 GC 才释放句柄。
                TunnelService service = tunnelService;
                tunnelService = null;
                try {
                    SculkClient.stop(service).get(2, TimeUnit.SECONDS);
                } catch (Exception e) {
                    // 退出世界时 DISCONNECT 也会调 close()，但隧道可能根本没启动过；
                    // 核心此时回 NotRunning，属于正常情况，不当作异常打堆栈。
                    if (isNotRunning(e)) {
                        logger.debug("[p2pc] 隧道未在运行，无需停止");
                    } else {
                        logger.warn("[p2pc] 停止隧道超时或异常", e);
                    }
                }
                try {
                    service.close();
                } catch (RuntimeException ignored) {
                    // 已经在 Rust 侧销毁/重复关闭，忽略
                }
            }

            tunnelStatus = null;
            joinOptions = null;
            hostOptions = null;
            lastPathRelay = null;
            lastPathRtt = 0L;
            status = SculkStatues.IDLE;
        } finally {
            isClosing = false;
        }
    }

    private void watch(ClientEvent event) {
        if (isWatching) return;
        isWatching = true;
        try {
            this.watcher = SculkClient.watch(tunnelService, tunnelUpdate -> {
                try {
                    handleUpdate(tunnelUpdate, event);
                } catch (RuntimeException error) {
                    // 事件处理或界面回调出错不能让泵线程退出：记日志、复位、收尾。
                    logger.error("[p2pc] 处理隧道事件时异常", error);
                    status = SculkStatues.AVAILABLE;
                    closeAsync();
                }
            });
        } catch (RuntimeException error) {
            // 订阅未建立（原生库/服务对象异常）：复位标记，下次可重试。
            isWatching = false;
            logger.error("[p2pc] 启动事件订阅失败", error);
            return;
        }
        if (this.watcher == null) {
            isWatching = false;
        }
    }

    /** 哪些 ERROR 代表隧道已经无法继续，而不是单个连接/accept 失败。 */
    private static boolean isTerminalError(TunnelEvent tunnelEvent) {
        if (tunnelEvent.category() == ErrorCategory.AUTHORIZATION_DENIED) {
            return true;
        }
        String message = tunnelEvent.message();
        return message != null
                && (message.startsWith("reconnect timed out") || message.startsWith("host loop ended"));
    }

    /** 把一条 {@link TunnelUpdate} 翻译成界面事件。 */
    private void handleUpdate(TunnelUpdate tunnelUpdate, ClientEvent event) {
        if (tunnelUpdate == null) {
            return;
        }
        if (!tunnelUpdate.isEvent()) {
            this.tunnelStatus = tunnelUpdate.status();
            return;
        }
        TunnelEvent tunnelEvent = tunnelUpdate.event();
        if (tunnelEvent == null || tunnelEvent.kind() == null) {
            return;
        }
        switch (tunnelEvent.kind()) {
            case AUTH_FAILED -> {
                logger.error("鉴权失败：{}", tunnelEvent.message());
                emit(event, MassageKind.ERROR, Lang.s("p2pc.status.auth_failed"), tunnelEvent.message());
                // 鉴权失败后隧道不可用，复位到可重试并回收，否则会一直停在 JOIN 状态。
                status = SculkStatues.AVAILABLE;
                closeAsync();
            }
            case PLAYER_JOINED -> {
                logger.info("玩家加入 {}", tunnelEvent.playerId());
                emit(event, MassageKind.INFO, Lang.s("p2pc.status.player_joined"), tunnelEvent.playerId());
            }
            case PLAYER_LEFT -> {
                logger.info("玩家离开 {} 原因 {}", tunnelEvent.playerId(), tunnelEvent.reason());
                emit(event, MassageKind.INFO, Lang.s("p2pc.status.player_left"), tunnelEvent.playerId()
                        + (tunnelEvent.reason() != null ? " (" + tunnelEvent.reason() + ")" : ""));
            }
            case PLAYER_REJECTED -> {
                logger.warn("玩家被拒 {} 原因 {}", tunnelEvent.playerId(), tunnelEvent.reason());
                emit(event, MassageKind.WARNING, Lang.s("p2pc.status.player_rejected"), tunnelEvent.playerId()
                        + (tunnelEvent.reason() != null ? " (" + tunnelEvent.reason() + ")" : ""));
            }
            case CONNECTED -> {
                logger.info("已连接 {} relay={} rtt={}ms",
                        tunnelEvent.remoteId(), tunnelEvent.isRelay(), tunnelEvent.rttMs());
                emit(event, MassageKind.INFO, Lang.s("p2pc.status.connected"), (tunnelEvent.isRelay() ? Lang.s("p2pc.connection.relay") : Lang.s("p2pc.connection.direct"))
                        + " rtt=" + tunnelEvent.rttMs() + "ms");
            }
            case DISCONNECTED -> {
                logger.warn("连接断开 {} 原因 {}", tunnelEvent.remoteId(), tunnelEvent.reason());
                emit(event, MassageKind.WARNING, Lang.s("p2pc.status.disconnected"), tunnelEvent.reason());
                // 不要立刻关隧道：core 会按 JoinConfig.reconnectTimeoutMs 自动重连
                // （RECONNECTING → RECONNECTED）；重连超时或被拒绝时 core 会再发一个 ERROR，
                // 由下面的 ERROR 分支判断是否收尾。宿主侧不会发 DISCONNECTED。
            }
            case PATH_CHANGED -> {
                boolean relay = tunnelEvent.isRelay();
                long rtt = tunnelEvent.rttMs();
                boolean changed = this.lastPathRelay == null
                        || this.lastPathRelay != relay
                        || this.lastPathRtt != rtt;
                if (changed) {
                    this.lastPathRelay = relay;
                    this.lastPathRtt = rtt;
                    logger.info("路径切换 relay={} rtt={}ms", relay, rtt);
                    emit(event, MassageKind.INFO, Lang.s("p2pc.status.path_changed"), (relay ? Lang.s("p2pc.connection.relay") : Lang.s("p2pc.connection.direct"))
                            + " rtt=" + rtt + "ms");
                }
            }
            case RECONNECTING -> {
                Long wait = tunnelEvent.retryInMs();
                if (wait != null) {
                    logger.warn("重连中 attempt={} 下次{}ms后", tunnelEvent.attempt(), wait);
                } else {
                    logger.warn("重连中 attempt={}", tunnelEvent.attempt());
                }
                emit(event, MassageKind.WARNING, Lang.s("p2pc.status.reconnecting"), Lang.s("p2pc.status.attempt", tunnelEvent.attempt())
                        + (wait != null ? Lang.s("p2pc.status.retry_after", wait) : ""));
            }
            case RECONNECTED -> {
                logger.info("重连成功 {}", tunnelEvent.remoteId());
                emit(event, MassageKind.INFO, Lang.s("p2pc.status.reconnected"), tunnelEvent.remoteId());
            }
            case TOKEN_ROTATED -> {
                logger.info("访问令牌已轮换");
                emit(event, MassageKind.INFO, Lang.s("p2pc.status.token_rotated"), Lang.s("p2pc.status.reshare"));
            }
            case TOKEN_ROTATION_FAILED -> {
                logger.error("令牌轮换失败：{}", tunnelEvent.message());
                emit(event, MassageKind.ERROR, Lang.s("p2pc.status.token_failed"), tunnelEvent.message());
            }
            case ERROR -> {
                // 单个连接 accept 失败（常见于网络噪声包导致的 authentication failed）不影响隧道，
                // 只记日志，不把红字推到界面上吓人。
                String message = tunnelEvent.message();
                boolean acceptFailure = message != null && message.startsWith("accept host connection failed");
                if (acceptFailure) {
                    logger.warn("忽略单次连接失败：{}", message);
                } else {
                    logger.error("隧道错误[{}]：{}", tunnelEvent.category(), tunnelEvent.message());
                    emit(event, MassageKind.ERROR, Lang.s("p2pc.status.tunnel_error"), tunnelEvent.message());
                }
                // sculk 的 ERROR 事件多数是单个连接/单次 accept 失败，隧道本身仍然可用，
                // 不能因此关掉整条隧道（否则一个坏包就能把整房人踢下线）。
                // 只有重连超时、被重新拒绝或 host 主循环结束才是终态。
                if (isTerminalError(tunnelEvent)) {
                    closeAsync();
                }
            }
        }
    }
}
