package a90pn.p2pc.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Relay 测速：从 {@code config/p2pc-relays.txt} 读取 relay 列表（一行一个 URL，{@code #} 开头为注释），
 * 在名为 {@code p2pc-relay-ping} 的守护线程里反复请求每个 relay 的 {@code /ping}，
 * 记住延迟最低的那个。开房时 {@link a90pn.p2pc.client.ui.HostUI} 通过 {@link #bestUrl()}
 * 把当前最优 relay 传给 sculk 的 {@code HostOptions.relayUrl}。
 *
 * <p>没测出结果（或全部不可达）时 {@link #bestUrl()} 返回 {@code null}，sculk 会退回 iroh 默认 relay。</p>
 */
public final class RelayPing {
    public static final String FILE_NAME = "p2pc-relays.txt";

    /** 没有配置文件时写入的默认列表：自建 relay + iroh 公共 relay。 */
    private static final List<String> DEFAULT_RELAYS = List.of(
            "https://relay.p2pc.vanity-endless.cn/",
            "https://aps1-1.relay.n0.iroh.link.",
            "https://use1-1.relay.n0.iroh.link.",
            "https://usw1-1.relay.n0.iroh.link.",
            "https://euc1-1.relay.n0.iroh.link.");

    private static final String DEFAULT_FILE = "# P2PC relay 列表：一行一个地址，# 开头为注释\n"
            + "# 启动后会在后台线程持续测速，开房时使用延迟最低的 relay\n"
            + String.join("\n", DEFAULT_RELAYS) + "\n";

    private static final int TIMEOUT_MS = 5000;
    private static final long ROUND_PAUSE_MS = 15000L;
    private static final System.Logger LOG = System.getLogger("p2pc.relay");

    private static boolean started;
    private static volatile List<String> relays = List.of();
    private static volatile String best;
    private static volatile long bestMillis = -1L;

    private RelayPing() {
    }

    /**
     * 启动测速线程（只启一次）。{@code configFile} 一般是
     * {@code <gameDir>/config/p2pc-relays.txt}；文件不存在时写入默认列表。
     */
    public static synchronized void start(Path configFile) {
        if (started) {
            return;
        }
        relays = load(configFile);
        Thread thread = new Thread(RelayPing::loop, "p2pc-relay-ping");
        thread.setDaemon(true);
        thread.start();
        started = true;
    }

    /** 当前延迟最低的 relay；还没有测出结果时为 {@code null}。 */
    public static String bestUrl() {
        return best;
    }

    /** 当前最优 relay 的延迟（毫秒）；没有结果时为 -1。 */
    public static long bestMillis() {
        return bestMillis;
    }

    /** 本次启动使用的 relay 列表（只读）。 */
    public static List<String> relays() {
        return relays;
    }

    private static void loop() {
        while (true) {
            try {
                measure();
            } catch (Throwable error) {
                LOG.log(System.Logger.Level.WARNING, "relay 测速异常", error);
            }
            try {
                Thread.sleep(ROUND_PAUSE_MS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** 对每个 relay 串行测一轮，取延迟最低的成功者。整轮全失败时保留上一轮的结果。 */
    private static void measure() {
        List<String> list = relays;
        String winner = null;
        long lowest = Long.MAX_VALUE;
        for (String relay : list) {
            long millis = ping(relay);
            if (millis >= 0 && millis < lowest) {
                lowest = millis;
                winner = relay;
            }
        }
        if (winner == null) {
            return;
        }
        boolean changed = !winner.equals(best);
        best = winner;
        bestMillis = lowest;
        if (changed) {
            LOG.log(System.Logger.Level.INFO, "relay 最优: " + winner + " (" + lowest + " ms)");
        }
    }

    /** 返回一次 {@code GET <relay>/ping} 的往返耗时（毫秒）；失败返回 -1。 */
    private static long ping(String relay) {
        String target = probeUrl(relay);
        if (target == null) {
            return -1L;
        }
        try {
            long begin = System.nanoTime();
            HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                connection.disconnect();
                return -1L;
            }
            // 把响应体读空并关流，连接会回到 keep-alive 池，下一轮测的才是纯请求往返延迟。
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[256];
                while (in.read(buffer) >= 0) {
                    // 丢弃：/ping 的响应体只有空或很短的内容
                }
            }
            return (System.nanoTime() - begin) / 1_000_000L;
        } catch (IOException | RuntimeException error) {
            return -1L;
        }
    }

    /**
     * 把 relay 地址变成探测地址：{@code <scheme>://<host>[:port]<path>/ping}。
     * iroh 的默认 relay 主机名带结尾的点（FQDN），Java 的 HTTPS 主机名校验不认，探测时去掉。
     */
    static String probeUrl(String relay) {
        String base = relay.trim();
        if (!base.endsWith("/")) {
            base = base + "/";
        }
        URI uri;
        try {
            uri = URI.create(base);
        } catch (IllegalArgumentException error) {
            return null;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || host.isEmpty()) {
            return null;
        }
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        StringBuilder url = new StringBuilder();
        url.append(scheme).append("://");
        if (uri.getUserInfo() != null) {
            url.append(uri.getUserInfo()).append('@');
        }
        url.append(host);
        if (uri.getPort() != -1) {
            url.append(':').append(uri.getPort());
        }
        String path = uri.getRawPath();
        url.append(path == null || path.isEmpty() ? "/" : path);
        if (url.charAt(url.length() - 1) != '/') {
            url.append('/');
        }
        url.append("ping");
        return url.toString();
    }

    /** 读取列表；文件不存在则写入默认列表。读不到有效地址时退回默认列表。 */
    private static List<String> load(Path file) {
        try {
            if (file != null) {
                if (!Files.isRegularFile(file)) {
                    Path parent = file.toAbsolutePath().getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8);
                }
                List<String> list = new ArrayList<>();
                for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String line = raw.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    int comment = line.indexOf(" #");
                    if (comment >= 0) {
                        line = line.substring(0, comment).trim();
                    }
                    String lower = line.toLowerCase(java.util.Locale.ROOT);
                    if (!(lower.startsWith("https://") || lower.startsWith("http://"))) {
                        continue;
                    }
                    if (!list.contains(line)) {
                        list.add(line);
                    }
                }
                if (!list.isEmpty()) {
                    return List.copyOf(list);
                }
                LOG.log(System.Logger.Level.WARNING, "p2pc-relays.txt 里没有有效地址，使用默认列表");
            }
        } catch (Throwable error) {
            LOG.log(System.Logger.Level.WARNING, "读取 p2pc-relays.txt 失败，使用默认列表", error);
        }
        return DEFAULT_RELAYS;
    }
}
