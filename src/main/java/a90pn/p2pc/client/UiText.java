package a90pn.p2pc.client;

import java.util.Locale;

/**
 * 把底层（Rust/FFI）返回的英文错误转成玩家能看懂的文案。
 *
 * <p>先按完整文案精确匹配，再按关键字兜底；都不命中时原样返回。</p>
 */
public final class UiText {
    /** 帮助群号，展示在房间页与错误页底部。 */
    public static final String QQ_GROUP = "1136281217";

    private UiText() {
    }

    /** 「遇到问题可加 QQ 群 … 寻求帮助」。 */
    public static String helpLine() {
        return Lang.s("p2pc.help.line", QQ_GROUP);
    }

    /** 单条错误文案。 */
    public static String error(String raw) {
        if (raw == null || raw.isBlank()) {
            return Lang.s("p2pc.error.unknown");
        }
        String text = raw.trim();
        String key = exact(text);
        if (key != null) {
            return Lang.s(key);
        }
        key = byKeyword(text.toLowerCase(Locale.ROOT));
        return key != null ? Lang.s(key) : text;
    }

    /** 「消息（原因）」；没有原因时只返回消息。 */
    public static String detail(String message, String reason) {
        String head = error(message);
        if (reason == null || reason.isBlank()) {
            return head;
        }
        String tail = error(reason);
        if (tail.equals(head)) {
            return head;
        }
        return head + "（" + tail + "）";
    }

    private static String exact(String text) {
        return switch (text) {
            case "a tunnel is already starting, active, or stopping" -> "p2pc.error.busy";
            case "no tunnel is running" -> "p2pc.error.not_running";
            case "port must be non-zero" -> "p2pc.error.invalid_port";
            case "max players must be greater than zero" -> "p2pc.error.invalid_max_players";
            case "I/O error" -> "p2pc.error.io";
            case "invalid join uri" -> "p2pc.error.invalid_join_uri";
            case "invalid endpoint or relay url" -> "p2pc.error.invalid_endpoint";
            case "authorization denied" -> "p2pc.error.authorization_denied";
            case "host unreachable" -> "p2pc.error.host_unreachable";
            case "target unavailable" -> "p2pc.error.target_unavailable";
            case "local port unavailable" -> "p2pc.error.local_port_unavailable";
            case "identity unavailable" -> "p2pc.error.identity_unavailable";
            case "operation conflict" -> "p2pc.error.operation_conflict";
            case "resource limit reached" -> "p2pc.error.resource_limit";
            case "invalid configuration" -> "p2pc.error.invalid_configuration";
            case "internal error" -> "p2pc.error.internal";
            case "target address must be a loopback address" -> "p2pc.error.target_not_loopback";
            case "target port must be non-zero" -> "p2pc.error.invalid_target_port";
            case "a service with this service id is already published" -> "p2pc.error.duplicate_service";
            case "service is not published" -> "p2pc.error.service_not_found";
            case "service token rotation is already in progress" -> "p2pc.error.rotation_in_progress";
            case "token refresh period must be greater than zero" -> "p2pc.error.invalid_refresh_period";
            case "service session generation space exhausted" -> "p2pc.error.session_generation_exhausted";
            case "failed to bind node endpoint" -> "p2pc.error.bind_endpoint";
            case "unknown tunnel update variant", "unknown tunnel event variant" -> "p2pc.error.unknown_event";
            default -> null;
        };
    }

    private static String byKeyword(String text) {
        if (text.contains("connection refused")) {
            return "p2pc.error.connection_refused";
        }
        if (text.contains("connection reset")) {
            return "p2pc.error.connection_reset";
        }
        if (text.contains("timed out") || text.contains("timeout")) {
            return "p2pc.error.timeout";
        }
        if (text.contains("no route")) {
            return "p2pc.error.no_route";
        }
        if (text.contains("network is unreachable") || text.contains("network unreachable")) {
            return "p2pc.error.network_unreachable";
        }
        if (text.contains("connection aborted")) {
            return "p2pc.error.connection_aborted";
        }
        if (text.contains("permission denied")) {
            return "p2pc.error.permission_denied";
        }
        if (text.contains("invalid join uri") || text.contains("join uri")) {
            return "p2pc.error.invalid_join_uri";
        }
        if (text.contains("authorization")) {
            return "p2pc.error.authorization_denied";
        }
        return null;
    }
}
