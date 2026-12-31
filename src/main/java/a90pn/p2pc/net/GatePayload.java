package a90pn.p2pc.net;

import net.minecraft.network.FriendlyByteBuf;
//? if >=1.21 {
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}
import org.jetbrains.annotations.NotNull;

/**
 * 加入验证的自定义负载，内容是 {@link GateProtocol} 的一行文本。
 *
 * <p>Fabric 与 NeoForge 走原版 payload 体系；Forge 用自己的 SimpleChannel（见 {@code GateForgeMessage}）。</p>
 */
public record GatePayload(String body)
        //? if >=1.21 {
        implements CustomPacketPayload
        //?}
{
    private static final int MAX_LENGTH = 512;

    /**
     * 通道 id：{@code p2pc:gate}。
     */
    //? if <1.21 {
    /*public static final net.minecraft.resources.ResourceLocation TYPE =
            new net.minecraft.resources.ResourceLocation(GateProtocol.NAMESPACE, GateProtocol.PATH);
    *///?} else if <1.21.11 {
    public static final Type<GatePayload> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GateProtocol.NAMESPACE, GateProtocol.PATH));
    //?} else {
    /*public static final CustomPacketPayload.Type<GatePayload> TYPE = new CustomPacketPayload.Type<>(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(GateProtocol.NAMESPACE, GateProtocol.PATH));
    *///?}

    //? if >=1.21 {
    // 1.20.1 走旧式 Fabric 通道（Identifier + FriendlyByteBuf），没有 StreamCodec。
    public static final StreamCodec<FriendlyByteBuf, GatePayload> CODEC =
            CustomPacketPayload.codec(GatePayload::encode, GatePayload::decode);
    //?}

    //? if >=26.3 {
    /*// 26.3 起 Fabric 的 play 注册表用的是 RegistryFriendlyByteBuf。
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, GatePayload> REGISTRY_CODEC =
            StreamCodec.of((buffer, payload) -> GatePayload.encode(payload, buffer), GatePayload::decode);
    *///?}

    //? if >=1.21 {
    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
    //?}

    static void encode(GatePayload payload, FriendlyByteBuf buffer) {
        buffer.writeUtf(payload.body, MAX_LENGTH);
    }

    static GatePayload decode(FriendlyByteBuf buffer) {
        return new GatePayload(buffer.readUtf(MAX_LENGTH));
    }
}
