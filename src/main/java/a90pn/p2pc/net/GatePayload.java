package a90pn.p2pc.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 加入验证的自定义负载，内容是 {@link GateProtocol} 的一行文本。
 *
 * <p>Fabric 与 NeoForge 走原版 payload 体系；Forge 用自己的 SimpleChannel（见 {@code GateForgeMessage}）。</p>
 */
public final class GatePayload implements CustomPacketPayload {
    private static final int MAX_LENGTH = 512;

    /** 通道 id：{@code p2pc:gate}。 */
    //? if <1.21.11 {
    public static final CustomPacketPayload.Type<GatePayload> TYPE = new CustomPacketPayload.Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GateProtocol.NAMESPACE, GateProtocol.PATH));
    //?} else {
    /*public static final CustomPacketPayload.Type<GatePayload> TYPE = new CustomPacketPayload.Type<>(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(GateProtocol.NAMESPACE, GateProtocol.PATH));
    *///?}

    public static final StreamCodec<FriendlyByteBuf, GatePayload> CODEC =
            CustomPacketPayload.codec(GatePayload::encode, GatePayload::decode);

    //? if >=26.3 {
    /*// 26.3 起 Fabric 的 play 注册表用的是 RegistryFriendlyByteBuf。
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, GatePayload> REGISTRY_CODEC =
            StreamCodec.of((buffer, payload) -> GatePayload.encode(payload, buffer), GatePayload::decode);
    *///?}

    private final String body;

    public GatePayload(String body) {
        this.body = body;
    }

    public String body() {
        return this.body;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void encode(GatePayload payload, FriendlyByteBuf buffer) {
        buffer.writeUtf(payload.body, MAX_LENGTH);
    }

    static GatePayload decode(FriendlyByteBuf buffer) {
        return new GatePayload(buffer.readUtf(MAX_LENGTH));
    }
}
