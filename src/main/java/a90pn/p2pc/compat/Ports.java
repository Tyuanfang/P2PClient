package a90pn.p2pc.compat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;

/**
 * 本地世界「对局域网开放」的兼容封装。
 *
 * <p>26.3 起 {@code MinecraftServer#publishServer} 的第一个参数从 {@link GameType} 换成了
 * {@code MinecraftServer.MultiplayerScope}（OFF/LAN，表示允许哪些玩家进来），游戏模式改为发布前用
 * {@code setDefaultGameType} 设置。
 */
public final class Ports {
    private Ports() {}

    /** 把本地单人世界发布到指定端口，返回是否成功。 */
    public static boolean publishServer(
            MinecraftServer server, GameType gameType, boolean allowCommands, int port) {
        //? if <26.3 {
        return server.publishServer(gameType, allowCommands, port);
        //?} else {
        /*server.setDefaultGameType(gameType);
        return server.publishServer(MinecraftServer.MultiplayerScope.LAN, allowCommands, port);
        *///?}
    }

    /**
     * 关闭「对局域网开放」（撤回 {@link #publishServer} 的状态）。
     *
     * <p>26.3 起有 {@code MinecraftServer#unpublishServer()}；更早的版本没有这个方法，
     * 只能把 {@code IntegratedServer.publishedPort} 置回 -1。</p>
     */
    public static void unpublishServer(MinecraftServer server) {
        //? if <26.3 {
        if (server instanceof net.minecraft.client.server.IntegratedServer integratedServer) {
            ((a90pn.p2pc.mixin.IntegratedServerAccessor) integratedServer).p2pc$setPublishedPort(-1);
        }
        //?} else {
        /*server.unpublishServer();
        *///?}
    }
}
