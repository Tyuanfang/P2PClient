package a90pn.p2pc.net;

/**
 * 加入验证的线路协议：单行 UTF 文本，格式 {@code v<版本>|<动作>[|<参数>]}。
 *
 * <p>两个端都装 P2PC 时才会真正握手；没装（或版本过低）的客户端不会回应，房主端据此判定并踢出。</p>
 */
public final class GateProtocol {
    private GateProtocol() {
    }

    /** 协议版本，房主端期望客户端回报同版本号。 */
    public static final int VERSION = 1;

    /** 通道命名空间与路径，拼成 {@code p2pc:gate}。 */
    public static final String NAMESPACE = "p2pc";
    public static final String PATH = "gate";

    /** 房主 → 客户端：你被放进待审核队列了。 */
    public static final String S2C_HELLO = "hello";
    /** 房主 → 客户端：审核通过。 */
    public static final String S2C_ACCEPT = "accept";
    /** 房主 → 客户端：被拒绝，请自行退出；参数是给玩家看的原因。 */
    public static final String S2C_DENY = "deny";
    /** 房主 → 客户端：排队超限，不要重试。 */
    public static final String S2C_BUSY = "busy";

    /** 客户端 → 房主：我是 P2PC，请求审核；参数是协议版本号。 */
    public static final String C2S_JOIN = "join";
    /** 客户端 → 房主：我取消了等待，请把我移出队列。 */
    public static final String C2S_CANCEL = "cancel";

    /** 通道 id；1.21.11 起原版把 ResourceLocation 改名为 Identifier。 */
    public static Object id() {
        //? if <1.21 {
        /*return new net.minecraft.resources.ResourceLocation(NAMESPACE, PATH);
        *///?} else if <1.21.11 {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, PATH);
        //?} else {
        /*return net.minecraft.resources.Identifier.fromNamespaceAndPath(NAMESPACE, PATH);
        *///?}
    }

    public static String pack(String action) {
        return "v" + VERSION + "|" + action;
    }

    public static String pack(String action, String argument) {
        return "v" + VERSION + "|" + action + "|" + argument;
    }

    /** 动作名；无法解析时返回空串。 */
    public static String action(String body) {
        String[] parts = split(body);
        return parts.length >= 2 ? parts[1] : "";
    }

    /** 第一个参数；没有时返回空串。 */
    public static String argument(String body) {
        String[] parts = split(body);
        return parts.length >= 3 ? parts[2] : "";
    }

    /** 对端回报的协议版本；无法解析时返回 -1。 */
    public static int version(String body) {
        String[] parts = split(body);
        if (parts.length < 2 || !parts[0].startsWith("v")) {
            return -1;
        }
        try {
            return Integer.parseInt(parts[0].substring(1));
        } catch (NumberFormatException error) {
            return -1;
        }
    }

    private static String[] split(String body) {
        if (body == null || body.isEmpty()) {
            return new String[0];
        }
        return body.split("\\|", 3);
    }
}
