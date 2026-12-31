package a90pn.p2pc.mixin;

import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 1.20.1–1.21.11 没有 unpublishServer()，本地的「对局域网开放」状态只存在
 * IntegratedServer 的 publishedPort 字段（&gt;= 0 表示已开放）。停房时置回 -1
 * 就能让游戏不再是局域网主机状态、窗口标题也能恢复。
 */
@Mixin(IntegratedServer.class)
public interface IntegratedServerAccessor {
    //? if <26.3 {
    @Accessor("publishedPort")
    void p2pc$setPublishedPort(int port);
    //?}
}
