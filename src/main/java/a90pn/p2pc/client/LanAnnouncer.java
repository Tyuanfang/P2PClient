package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkClient;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.ffi.LanBroadcaster;
import a90pn.p2pc.ffi.ScuLkException;
import a90pn.p2pc.ffi.TunnelPhase;
import a90pn.p2pc.ffi.TunnelState;
import a90pn.p2pc.ffi.TunnelStatus;
import net.minecraft.client.Minecraft;

/**
 * 把加入世界时本机的隧道入口按原版 LAN 公告格式广播到 {@code 127.0.0.1:4445}；
 * 客户端连的是公告来源 IP，因此多人游戏列表会多出一条指向本机隧道入口的「局域网世界」。
 * 与其它自定义局域网模组共存：各模组各发一条公告，互不覆盖。
 */
public final class LanAnnouncer {
    /** 公告中的世界名（原版上限 64 字符）。 */
    private static final String DEFAULT_NAME = "P2PC";

    private static LanBroadcaster broadcaster;
    private static int announcedPort = -1;
    private static String announcedName;

    private LanAnnouncer() {
    }

    /** 每客户端 tick 调用：加入中且隧道已建立时保持广播，否则停止。 */
    public static void tick() {
        SculkManager manager = manager();
        if (manager == null || manager.getStatus() != SculkStatues.JOIN) {
            stop();
            return;
        }
        if (!HostSettings.lanAnnounce()) {
            stop();
            return;
        }
        int port = localInletPort(manager.getTunnelStatus());
        if (port <= 0) {
            // 还在打洞阶段，等隧道通了再广播
            stop();
            return;
        }
        String name = announceName();
        if (broadcaster != null && port == announcedPort && name.equals(announcedName)) {
            return;
        }
        stop();
        try {
            broadcaster = SculkClient.lanBroadcasterStart(name, port);
            announcedPort = port;
            announcedName = name;
        } catch (ScuLkException error) {
            P2PC.LOGGER.warn("[p2pc] 局域网公告启动失败：{}", error.getMessage());
        }
    }

    /** 停止广播（断开、退出世界、关闭功能时都会调用）。 */
    public static void stop() {
        LanBroadcaster current = broadcaster;
        broadcaster = null;
        announcedPort = -1;
        announcedName = null;
        if (current == null) {
            return;
        }
        try {
            current.stop();
        } catch (ScuLkException ignored) {
            // 广播线程已收掉时 stop 会抛异常，忽略
        } finally {
            current.close();
        }
    }

    /** 从隧道状态取本机入口端口，如 {@code 127.0.0.1:30000} → 30000。 */
    private static int localInletPort(TunnelStatus status) {
        if (status == null) {
            return -1;
        }
        TunnelState state = status.state();
        if (state == null) {
            return -1;
        }
        TunnelPhase phase = state.phase();
        if (phase != TunnelPhase.ACTIVE && phase != TunnelPhase.STOPPING) {
            return -1;
        }
        String localAddress = state.localAddr();
        if (localAddress == null) {
            return -1;
        }
        int colon = localAddress.lastIndexOf(':');
        if (colon < 0) {
            return -1;
        }
        try {
            return Integer.parseInt(localAddress.substring(colon + 1));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    /** 公告世界名：优先用 MOTD，为空时退回默认值。 */
    private static String announceName() {
        String motd = HostSettings.motd();
        if (motd == null || motd.isBlank()) {
            return DEFAULT_NAME;
        }
        // 原版世界名有长度上限，超长会被截断，先自行截断
        return motd.length() > 64 ? motd.substring(0, 64) : motd;
    }

    private static SculkManager manager() {
        P2PC mod = P2PC.getInstance();
        return mod == null ? null : mod.getSculkManager();
    }
}
