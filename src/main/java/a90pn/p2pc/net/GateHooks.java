package a90pn.p2pc.net;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 各加载器的加入/离开/每 tick 钩子。
 *
 * <p>网络通道在 {@link GateNet#registerPayloads()} 里注册；这里只负责把服务端事件接到
 * {@link GateServer}，客户端事件接到 {@link GateClient}。</p>
 */
public final class GateHooks {
    private GateHooks() {
    }

    /** 公共侧（服务端）：玩家加入、离开、服务端 tick。 */
    public static void registerServer() {
        //? if fabric {
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> GateServer.onPlayerJoin(server, handler.player));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> GateServer.onPlayerLeave(handler.player));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
                GateServer::tick);
        //?}
        //? if neoforge {
        /*//? if <1.21 {
        /^// NeoForge 1.20.1（47.x）沿用 Forge 47 的旧事件类型。
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) ->
                        playerJoined(event.getEntity()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                        playerLeft(event.getEntity()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                        GateServer.tick(event.getServer());
                    }
                });
        ^///?} else if <26.3 {
        // 1.21+ 的 NeoForge 总线：按事件类型 addListener(Consumer)。
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) ->
                        playerJoined(event.getEntity()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                        playerLeft(event.getEntity()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) ->
                        GateServer.tick(event.getServer()));
        //?} else {
        /^net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.class,
                event -> playerJoined(event.getEntity()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class,
                event -> playerLeft(event.getEntity()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,
                event -> GateServer.tick(event.getServer()));
        ^///?}
        *///?}
        //? if forge {
        /*//? if <1.21.11 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) ->
                        playerJoined(event.getEntity()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                        playerLeft(event.getEntity()));
        //?} else {
        /^net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.BUS.addListener(
                event -> playerJoined(event.getEntity()));
        net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(
                event -> playerLeft(event.getEntity()));
        ^///?}
        //? if <1.21.11 {
        //? if <1.21 {
        /^net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                        GateServer.tick(event.getServer());
                    }
                });
        ^///?} else {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ServerTickEvent.Post event) ->
                        GateServer.tick(event.getServer()));
        //?}
        //?} else if <26.3 {
        /^net.minecraftforge.event.TickEvent.ServerTickEvent.Post.BUS.addListener(
                // 1.21.11 的 Forge 事件改成了 record，访问器是 server()。
                event -> GateServer.tick(event.server()));
        ^///?} else {
        /^net.minecraftforge.event.TickEvent.LevelTickEvent.Post.BUS.addListener(
                event -> {
                    // 26.3 的 Forge 去掉了 ServerTickEvent，用主世界 tick 代表服务端 tick。
                    if (event.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                        GateServer.tick(event.level().getServer());
                    }
                });
        ^///?}
        *///?}
    }

    /** 客户端：进入/离开服务器。 */
    public static void registerClient() {
        //? if fabric {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> GateClient.onJoinedServer());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> GateClient.onDisconnected());
        GateNet.registerClientReceiver();
        //?}
        //? if neoforge {
        /*//? if <1.21 {
        /^net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) ->
                        GateClient.onJoinedServer());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) ->
                        GateClient.onDisconnected());
        ^///?} else if <26.3 {
        // 1.21+ 的 NeoForge 总线：按事件类型 addListener(Consumer)。
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn _) ->
                        GateClient.onJoinedServer());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut _) ->
                        GateClient.onDisconnected());
        //?} else {
        /^net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn.class,
                event -> GateClient.onJoinedServer());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class,
                event -> GateClient.onDisconnected());
        ^///?}
        *///?}
        //? if forge {
        /*//? if <1.21.11 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) ->
                        GateClient.onJoinedServer());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) ->
                        GateClient.onDisconnected());
        //?} else {
        /^net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(
                event -> GateClient.onJoinedServer());
        net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(
                event -> GateClient.onDisconnected());
        ^///?}
        *///?}
    }

    /** 服务端侧接收客户端消息（需要在两端都注册的接收器不在这里）。 */
    public static void registerServerReceivers() {
        GateNet.registerServerReceiver();
    }

    /** 供各加载器的事件回调复用：把 Player 转成 ServerPlayer 并取其所在服务端。 */
    public static void playerJoined(Object player) {
        if (player instanceof ServerPlayer serverPlayer
                && serverPlayer.level() instanceof net.minecraft.server.level.ServerLevel level) {
            MinecraftServer server = level.getServer();
            GateServer.onPlayerJoin(server, serverPlayer);
        }
    }

    /** 供各加载器的事件回调复用。 */
    public static void playerLeft(Object player) {
        if (player instanceof ServerPlayer serverPlayer) {
            GateServer.onPlayerLeave(serverPlayer);
        }
    }
}
