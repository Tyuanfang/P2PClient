package a90pn.p2pc.net;

import net.minecraft.server.level.ServerPlayer;

/**
 * 加入验证的传输层：Fabric 走原版 payload 注册表，Forge 走 {@code SimpleChannel}，
 * NeoForge 走 mod 总线上的 {@code RegisterPayloadHandlersEvent}。
 *
 * <p>{@link #registerPayloads()} 在公共初始化里调用一次；{@link #registerServerReceiver()}
 * 与 {@link #registerClientReceiver()} 只在对应侧调用。</p>
 */
public final class GateNet {
    private GateNet() {
    }

    //? if forge {
    /*// Forge 的通道是静态的，类加载时创建即可；optional() 允许对端没装本模组。
    // 1.21.11 起原版把 ResourceLocation 改名成 Identifier，通道名的类型也要跟着换。
    //? if <1.21.11 {
    private static final net.minecraft.resources.ResourceLocation CHANNEL_ID =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    GateProtocol.NAMESPACE, GateProtocol.PATH);
    //?} else {
    /^private static final net.minecraft.resources.Identifier CHANNEL_ID =
            net.minecraft.resources.Identifier.fromNamespaceAndPath(
                    GateProtocol.NAMESPACE, GateProtocol.PATH);
    ^///?}
    private static final net.minecraftforge.network.SimpleChannel CHANNEL =
            net.minecraftforge.network.ChannelBuilder
                    .named(CHANNEL_ID)
                    .optional()
                    .simpleChannel();
    *///?}

    /** 登记 {@code p2pc:gate} 通道（两个方向）。 */
    public static void registerPayloads() {
        //? if fabric {
        /*//? if <26.3 {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C()
                .register(GatePayload.TYPE, GatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S()
                .register(GatePayload.TYPE, GatePayload.CODEC);
        //?} else {
        /^// 26.3 的 fabric-networking-api-v1 6.3.x 把方法改名成 clientbound/serverbound。
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
                .register(GatePayload.TYPE, GatePayload.REGISTRY_CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
                .register(GatePayload.TYPE, GatePayload.REGISTRY_CODEC);
        ^///?}
        *///?}
        //? if forge {
        /*// 1.21 起 messageBuilder 已弃用，改用新的 SimpleConnection 协议写法。
        CHANNEL.play(protocol -> {
            net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, GatePayload> codec =
                    net.minecraft.network.codec.StreamCodec.of(
                            (buffer, payload) -> GatePayload.encode(payload, buffer),
                            GatePayload::decode);
            protocol.bidirectional(flow -> flow.addMain(GatePayload.class, codec, (payload, context) -> {
                if (context.isServerSide()) {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        GateServer.onClientMessage(player, payload.body());
                    }
                } else {
                    GateClient.onHostMessage(payload.body());
                }
            }));
        });
        *///?}
    }

    //? if neoforge {
    // NeoForge 的 payload 注册挂在 mod 总线上，由模组构造器把事件转进来。
    public static void registerNeoForge(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        net.neoforged.neoforge.network.registration.PayloadRegistrar registrar = event.registrar("1");
        //? if <1.21.11 {
        // 早期的 PayloadRegistrar 只有单 handler 的双向注册：在 handler 里按端分发。
        registrar.playBidirectional(GatePayload.TYPE, GatePayload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> GateServer.onClientMessage(player, payload.body()));
            } else {
                context.enqueueWork(() -> GateClient.onHostMessage(payload.body()));
            }
        });
        //?} else {
        /*// 1.21.11 起同一个 payload 不能注册两次（Cannot register payload p2pc:gate as it is already registered），
        // 必须用 playBidirectional 一次登记两个方向：第 3 个 handler 是服务端（serverbound），第 4 个是客户端（clientbound）。
        registrar.playBidirectional(GatePayload.TYPE, GatePayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        context.enqueueWork(() -> GateServer.onClientMessage(player, payload.body()));
                    }
                },
                (payload, context) -> context.enqueueWork(() -> GateClient.onHostMessage(payload.body())));
        *///?}
    }
    //?}

    /** 服务端接收「请求审核 / 取消」。 */
    public static void registerServerReceiver() {
        //? if fabric {
        /*net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                GatePayload.TYPE,
                (payload, context) -> context.server()
                        .execute(() -> GateServer.onClientMessage(context.player(), payload.body())));
        *///?}
    }

    /** 客户端接收「待审核 / 通过 / 拒绝 / 队列已满」。 */
    public static void registerClientReceiver() {
        //? if fabric {
        /*net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                GatePayload.TYPE,
                (payload, context) -> context.client()
                        .execute(() -> GateClient.onHostMessage(payload.body())));
        *///?}
    }

    /** 服务端发给单个玩家。 */
    public static void sendToPlayer(ServerPlayer player, String body) {
        if (player == null) {
            return;
        }
        //? if fabric {
        /*net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new GatePayload(body));
        *///?}
        //? if neoforge {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new GatePayload(body));
        //?}
        //? if forge {
        /*CHANNEL.send(new GatePayload(body), net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
        *///?}
    }

    /** 客户端发给当前服务器。 */
    public static void sendToServer(String body) {
        //? if fabric {
        /*net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new GatePayload(body));
        *///?}
        //? if neoforge {
        // 1.21.11 起 NeoForge 把「客户端发给服务端」挪到了 ClientPacketDistributor。
        //? if <1.21.11 {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new GatePayload(body));
        //?} else {
        /*net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new GatePayload(body));
        *///?}
        //?}
        //? if forge {
        /*CHANNEL.send(new GatePayload(body), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
        *///?}
    }
}
