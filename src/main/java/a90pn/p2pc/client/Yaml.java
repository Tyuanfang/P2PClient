package a90pn.p2pc.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 YAML 读写器：只支持配置文件用得到的那一小部分语法。
 *
 * <p>支持：注释（{@code #}）、嵌套映射（两空格缩进）、布尔/整数/字符串标量、
 * 单双引号字符串。不支持列表、多行文本、锚点等。</p>
 */
final class Yaml {
    private Yaml() {
    }

    /** 解析成「键 -> 值或嵌套 Map」。 */
    static Map<String, Object> parse(List<String> lines) {
        Map<String, Object> root = new LinkedHashMap<>();
        List<Map<String, Object>> stack = new ArrayList<>();
        List<Integer> indents = new ArrayList<>();
        stack.add(root);
        indents.add(-1);

        for (String raw : lines) {
            String line = stripComment(raw);
            if (line.isBlank()) {
                continue;
            }
            int indent = 0;
            while (indent < line.length() && line.charAt(indent) == ' ') {
                indent++;
            }
            String body = line.substring(indent);
            int split = body.indexOf(':');
            if (split <= 0) {
                continue;
            }
            String key = unquote(body.substring(0, split).trim());
            String value = body.substring(split + 1).trim();

            while (indents.size() > 1 && indent <= indents.get(indents.size() - 1)) {
                indents.remove(indents.size() - 1);
                stack.remove(stack.size() - 1);
            }
            Map<String, Object> current = stack.get(stack.size() - 1);

            if (value.isEmpty()) {
                Map<String, Object> child = new LinkedHashMap<>();
                current.put(key, child);
                stack.add(child);
                indents.add(indent);
            } else {
                current.put(key, scalar(value));
            }
        }
        return root;
    }

    /** 把嵌套 Map 写成 YAML 文本。 */
    static String write(Map<String, Object> root) {
        StringBuilder out = new StringBuilder();
        writeMap(out, root, 0);
        return out.toString();
    }

    private static void writeMap(StringBuilder out, Map<String, Object> map, int depth) {
        String pad = "  ".repeat(depth);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> child) {
                out.append(pad).append(entry.getKey()).append(":\n");
                @SuppressWarnings("unchecked")
                Map<String, Object> nested = (Map<String, Object>) child;
                writeMap(out, nested, depth + 1);
            } else {
                out.append(pad).append(entry.getKey()).append(": ").append(formatScalar(value)).append('\n');
            }
        }
    }

    private static String formatScalar(Object value) {
        if (value instanceof Boolean || value instanceof Integer) {
            return String.valueOf(value);
        }
        String text = String.valueOf(value);
        boolean needsQuote = text.isEmpty()
                || text.startsWith(" ")
                || text.endsWith(" ")
                || text.contains("#")
                || text.contains(":")
                || text.contains("'")
                || text.contains("\"")
                || text.contains("\n");
        if (!needsQuote) {
            return text;
        }
        return "'" + text.replace("'", "''") + "'";
    }

    private static Object scalar(String value) {
        String text = unquote(value);
        if (text.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (text.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return text;
        }
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '\'' && last == '\'') || (first == '"' && last == '"')) {
                String inner = value.substring(1, value.length() - 1);
                return first == '\'' ? inner.replace("''", "'") : inner;
            }
        }
        return value;
    }

    /** 去掉行尾注释；引号内的 {@code #} 不当注释。 */
    private static String stripComment(String line) {
        boolean single = false;
        boolean doubleQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\'' && !doubleQuote) {
                single = !single;
            } else if (c == '"' && !single) {
                doubleQuote = !doubleQuote;
            } else if (c == '#' && !single && !doubleQuote && (i == 0 || line.charAt(i - 1) == ' ')) {
                return line.substring(0, i);
            }
        }
        return line;
    }
}
