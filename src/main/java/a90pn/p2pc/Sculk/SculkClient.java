package a90pn.p2pc.Sculk;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import a90pn.p2pc.ffi.AccessToken;
import a90pn.p2pc.ffi.HostConfig;
import a90pn.p2pc.ffi.HostOptions;
import a90pn.p2pc.ffi.HostProfile;
import a90pn.p2pc.ffi.HostState;
import a90pn.p2pc.ffi.HostedServiceHandle;
import a90pn.p2pc.ffi.HostedServiceOptions;
import a90pn.p2pc.ffi.HostedServiceStatus;
import a90pn.p2pc.ffi.JoinConfig;
import a90pn.p2pc.ffi.JoinOptions;
import a90pn.p2pc.ffi.JoinProfile;
import a90pn.p2pc.ffi.JoinUri;
import a90pn.p2pc.ffi.LanBroadcaster;
import a90pn.p2pc.ffi.LanScanner;
import a90pn.p2pc.ffi.NodeOptions;
import a90pn.p2pc.ffi.Profile;
import a90pn.p2pc.ffi.RelayProfile;
import a90pn.p2pc.ffi.ScuLkException;
import a90pn.p2pc.ffi.SculkFfi;
import a90pn.p2pc.ffi.SculkNode;
import a90pn.p2pc.ffi.SculkNodeStatus;
import a90pn.p2pc.ffi.SecretKey;
import a90pn.p2pc.ffi.ServiceId;
import a90pn.p2pc.ffi.Subscription;
import a90pn.p2pc.ffi.TokenRefreshKind;
import a90pn.p2pc.ffi.TokenRefreshPolicy;
import a90pn.p2pc.ffi.TokenRefreshSetting;
import a90pn.p2pc.ffi.TokenState;
import a90pn.p2pc.ffi.TunnelService;
import a90pn.p2pc.ffi.TunnelStatus;
import a90pn.p2pc.ffi.TunnelUpdate;
import a90pn.p2pc.ffi.UniffiInitializer;

/**
 * sculk 联机内核的 Java 入口，收拢常用入口、参数构造、事件泵与原生库加载。
 *
 * <p>底层是 uniffi-bindgen-java 从 {@code ffi/src/sculk_ffi.udl} 生成的 Panama FFM 绑定
 * （包 {@code a90pn.p2pc.ffi}）。原生库按平台放在 {@code /natives/<平台标识>/}，首次调用时解包到
 * 临时目录，经 {@code uniffi.component.sculk_ffi.libraryOverride} 交给生成代码加载。
 *
 * <p>要求 Java 22+，运行时加 {@code --enable-native-access=ALL-UNNAMED}（22/23 必需，24+ 仅消除警告）。
 */
public final class SculkClient {
    /** 生成代码读取的库路径覆盖属性（namespace = sculk_ffi）。 */
    public static final String LIBRARY_PROPERTY = "uniffi.component.sculk_ffi.libraryOverride";

    private static volatile boolean loaded = false;

    private SculkClient() {
    }

    /**
     * 加载原生库（幂等）。必须在首次触碰任何生成绑定之前调用，模组初始化时调一次即可。
     * 也可预置 {@code -Duniffi.component.sculk_ffi.libraryOverride=<绝对路径>} 直接加载指定文件（调试用）。
     */
    public static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }

        String override = System.getProperty(LIBRARY_PROPERTY);
        if (override == null || override.isBlank()) {
            override = extractBundledLibrary().toString();
            System.setProperty(LIBRARY_PROPERTY, override);
        }

        // 触发生成代码的静态初始化：System.load + UniFFI contract/checksum 校验。
        UniffiInitializer.ensureInitialized();
        loaded = true;
    }

    /** 当前系统对应的平台标识；不支持时返回 null。 */
    public static String platformToken() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        boolean arm64 = arch.contains("aarch64") || arch.contains("arm64");
        boolean x64 = arch.contains("amd64") || arch.contains("x86_64") || arch.equals("x64");

        if (os.contains("win")) {
            return x64 ? "windows-x86_64" : null;
        }
        if (os.contains("mac") || os.contains("darwin")) {
            return arm64 ? "macos-aarch64" : (x64 ? "macos-x86_64" : null);
        }
        if (os.contains("linux")) {
            return arm64 ? "linux-aarch64" : (x64 ? "linux-x86_64" : null);
        }
        return null;
    }

    /** 平台上动态库的文件名。 */
    public static String libraryFileName(String platformToken) {
        if (platformToken.startsWith("windows")) {
            return "sculk_ffi.dll";
        }
        if (platformToken.startsWith("macos")) {
            return "libsculk_ffi.dylib";
        }
        return "libsculk_ffi.so";
    }

    private static Path extractBundledLibrary() {
        String platform = platformToken();
        if (platform == null) {
            throw new IllegalStateException("sculk native library does not support this system: "
                    + System.getProperty("os.name") + " / " + System.getProperty("os.arch"));
        }

        String fileName = libraryFileName(platform);
        String resource = "/natives/" + platform + "/" + fileName;
        try (InputStream in = SculkClient.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing " + resource
                        + ": the sculk native library for this platform is not bundled (build sculk-ffi for " + platform
                        + " and repackage)");
            }
            Path dir = Files.createTempDirectory("p2pc-natives-");
            Path library = dir.resolve(fileName);
            Files.copy(in, library, StandardCopyOption.REPLACE_EXISTING);
            library.toFile().deleteOnExit();
            dir.toFile().deleteOnExit();
            return library;
        } catch (IOException error) {
            throw new IllegalStateException("failed to extract the sculk native library (" + resource + "）", error);
        }
    }

    /** Minecraft 服务端标准端口（Rust 侧 DEFAULT_MC_PORT）。 */
    public static int defaultMcPort() {
        ensureLoaded();
        return SculkFfi.defaultMcPort() & 0xFFFF;
    }

    /** join 端本地入站监听端口默认值（Rust 侧 DEFAULT_INLET_PORT）。 */
    public static int defaultInletPort() {
        ensureLoaded();
        return SculkFfi.defaultInletPort() & 0xFFFF;
    }

    /**
     * 用旧版服务器列表探测（0xFE/0xFF）确认目标端口是 Minecraft Java 版服务。
     *
     * @param addr      {@code host:port}
     * @param timeoutMs 探测超时（毫秒）
     */
    public static void probeServer(String addr, long timeoutMs) throws ScuLkException {
        ensureLoaded();
        SculkFfi.probeServer(addr, timeoutMs);
    }

    /*
     * SecretKey / ServiceId / AccessToken 都是 UniFFI 生成的原生对象：每个实例在 Rust 侧
     * 持有一个句柄，必须 close() 才会立刻释放（不 close 只能等 GC）。本类只取字节/字符串，
     * 统一用 try-with-resources 用完即关。
     */

    /** 生成新的 32 字节节点密钥。 */
    public static byte[] generateSecretKey() {
        ensureLoaded();
        try (SecretKey key = SculkFfi.secretKeyGenerate()) {
            return toByteArray(key.toBytes());
        }
    }

    /** 由 32 字节节点密钥导出 EndpointId 字符串。 */
    public static String secretKeyPublicKey(byte[] secretKey) throws ScuLkException {
        ensureLoaded();
        try (SecretKey key = SculkFfi.secretKeyFromBytes(requiredBytes(secretKey, 32, "secretKey"))) {
            return key.publicKey();
        }
    }

    /** 生成新的 16 字节服务标识。 */
    public static byte[] generateServiceId() {
        ensureLoaded();
        try (ServiceId serviceId = SculkFfi.serviceIdGenerate()) {
            return toByteArray(serviceId.toBytes());
        }
    }

    /** 生成新的 32 字节访问令牌。 */
    public static byte[] generateAccessToken() {
        ensureLoaded();
        try (AccessToken token = SculkFfi.accessTokenGenerate()) {
            return toByteArray(token.toBytes());
        }
    }

    /** 以常量时间比较两个 32 字节访问令牌。 */
    public static boolean accessTokenMatches(byte[] token, byte[] other) throws ScuLkException {
        ensureLoaded();
        try (AccessToken left = SculkFfi.accessTokenFromBytes(requiredBytes(token, 32, "token"));
             AccessToken right = SculkFfi.accessTokenFromBytes(requiredBytes(other, 32, "other"))) {
            return left.matches(toByteList(other));
        }
    }

    /**
     * 解析 {@code sculk://join/v1/...} 分享串；返回值是原生对象，调用方负责 close()。
     */
    public static JoinUri parseJoinUri(String uri) throws ScuLkException {
        ensureLoaded();
        return SculkFfi.joinUriParse(uri);
    }

    /** 从分享 URI 取回可分享的完整串（含访问令牌）。 */
    public static String joinUriSecret(JoinUri uri) throws ScuLkException {
        return uri.exposeSecretUri();
    }

    /** 脱敏展示形式（不含访问令牌，可安全写日志）。 */
    public static String joinUriRedacted(JoinUri uri) {
        return uri.redacted();
    }

    /** URI 里携带的自定义中继（null = iroh 默认）。 */
    public static String joinUriRelayUrl(JoinUri uri) {
        return uri.relayUrl();
    }

    /** Host 端行为配置。 */
    public static HostConfig hostConfig(long eventDelayMs, Integer maxPlayers) {
        return new HostConfig(eventDelayMs, maxPlayers);
    }

    /**
     * Host 启动参数。
     *
     * @param mcPort    本地 Minecraft 服务端端口
     * @param relayUrl  自定义中继 URL，null = iroh 默认
     * @param secretKey 稳定节点密钥 32 字节，null = 临时
     * @param serviceId 服务标识 16 字节，null = 自动生成
     * @param token     访问令牌 32 字节，null = 自动生成
     */
    public static HostOptions hostOptions(int mcPort, String relayUrl, byte[] secretKey,
                                         byte[] serviceId, byte[] token, HostConfig config) {
        return new HostOptions((short) mcPort,
                optionalBytes(secretKey, 32, "secretKey"),
                relayUrl,
                optionalBytes(serviceId, 16, "serviceId"),
                optionalBytes(token, 32, "token"),
                config);
    }

    /** Join 端行为配置。reconnectTimeoutMs 传 null = 无限等待，0 = 关闭重连。 */
    public static JoinConfig joinConfig(long eventDelayMs, Long reconnectTimeoutMs, long localSessionsMax) {
        return new JoinConfig(eventDelayMs, reconnectTimeoutMs, localSessionsMax);
    }

    /**
     * Join 启动参数。
     *
     * @param joinUri   {@code sculk://join/v1/...} 分享串
     * @param localPort 本地客户端连接端口，0 = 自动分配
     */
    public static JoinOptions joinOptions(String joinUri, int localPort, JoinConfig config) {
        return new JoinOptions(joinUri, (short) localPort, config);
    }

    /**
     * 新建一个隧道服务实例（进程内一个就够）。
     *
     * <p><b>调用方负责关闭</b>：用完（或停止后）请 {@code service.close()}，否则 Rust 侧
     * 的实例要等 GC 才释放。
     */
    public static TunnelService newService() {
        ensureLoaded();
        return new TunnelService();
    }

    /** 作为房主：把本地 Minecraft 服务端暴露到 P2P 网络。 */
    public static CompletableFuture<Void> startHost(TunnelService service, HostOptions options) {
        ensureLoaded();
        return service.startHost(options);
    }

    /** 作为加入方：把远端世界映射到本地端口，然后用 Minecraft 客户端连 127.0.0.1。 */
    public static CompletableFuture<Void> startJoin(TunnelService service, JoinOptions options) {
        ensureLoaded();
        return service.startJoin(options);
    }

    /** 当前状态快照（同步）。 */
    public static TunnelStatus status(TunnelService service) {
        ensureLoaded();
        return service.status();
    }

    /** 停止隧道，返回停止后的状态。 */
    public static CompletableFuture<TunnelStatus> stop(TunnelService service) {
        ensureLoaded();
        return service.stop();
    }

    /**
     * Host 侧可分享的 {@code sculk://join/v1/...} 分享串；还没监听时返回 null。
     * 该串包含访问令牌，发给朋友即授权。
     */
    public static String shareUri(TunnelStatus status) {
        if (status == null) {
            return null;
        }
        var state = status.state();
        return state == null ? null : state.joinUri();
    }

    /**
     * 订阅隧道更新：首条是当前状态快照，之后状态/事件交错。
     * 回调在内部守护线程上执行，不要在回调中做耗时操作。
     */
    public static Watcher watch(TunnelService service, Consumer<TunnelUpdate> listener) {
        return watch(service, listener, null);
    }

    /**
     * 订阅隧道更新，并额外接收「事件流中断」通知。
     *
     * @param listener 更新回调（守护线程上执行）
     * @param onError  事件泵遇到异常时的回调，可为 null（null 时打印到 stderr）
     */
    public static Watcher watch(TunnelService service, Consumer<TunnelUpdate> listener,
                                Consumer<Throwable> onError) {
        ensureLoaded();
        WireSubscription subscription = new WireSubscription(service.subscribe(), onError);
        Thread pump = new Thread(subscription::runPump, "p2pc-tunnel-events");
        pump.setDaemon(true);
        subscription.bind(pump, listener);
        pump.start();
        return subscription;
    }

    /**
     * 事件流句柄：关闭时释放 Rust 侧订阅并结束内部线程。
     *
     * <p>收尾顺序：{@code recv()} 是阻塞的 FFI 调用，{@code interrupt()} 打不断它，所以要先 close()
     * 再 stop(service)/closeNode()：close() 立刻释放订阅对象，Rust 侧随之让 recv 返回 null，线程自然退出。
     */
    public interface Watcher extends AutoCloseable {
        @Override
        void close();
    }

    private static final class WireSubscription implements Watcher {
        private final Subscription subscription;
        private final Consumer<Throwable> onError;
        private final AtomicBoolean released = new AtomicBoolean(false);
        private volatile Thread thread;
        private Consumer<TunnelUpdate> listener;
        private volatile boolean closed = false;

        WireSubscription(Subscription subscription, Consumer<Throwable> onError) {
            this.subscription = subscription;
            this.onError = onError;
        }

        void bind(Thread thread, Consumer<TunnelUpdate> listener) {
            this.thread = thread;
            this.listener = listener;
        }

        /** 循环拉取更新；recv 返回 null 表示订阅端已关闭。 */
        void runPump() {
            try {
                while (!closed) {
                    TunnelUpdate update;
                    try {
                        update = subscription.recv().join();
                    } catch (RuntimeException error) {
                        if (!closed) {
                            report(error);
                        }
                        return;
                    }
                    if (update == null) {
                        return;
                    }
                    Consumer<TunnelUpdate> current = listener;
                    if (current != null) {
                        try {
                            current.accept(update);
                        } catch (RuntimeException error) {
                            // 回调自己抛异常不应该把整条事件流带走
                            report(error);
                        }
                    }
                }
            } finally {
                release();
            }
        }

        /** 事件泵异常上报（主动关闭时不打扰上层）。 */
        private void report(Throwable error) {
            if (closed) {
                return;
            }
            Consumer<Throwable> handler = onError;
            if (handler == null) {
                error.printStackTrace();
                return;
            }
            try {
                handler.accept(error);
            } catch (RuntimeException ignored) {
                // 错误回调本身出错就吞掉，避免递归
            }
        }

        /** 只释放一次：关闭 Rust 侧订阅对象（幂等）。 */
        private void release() {
            if (released.compareAndSet(false, true)) {
                try {
                    subscription.close();
                } catch (RuntimeException ignored) {
                    // 已经关过 / 底层已失效，忽略
                }
            }
        }

        @Override
        public void close() {
            closed = true;
            // 立即释放订阅对象：Rust 侧随后让阻塞中的 recv 返回 null
            release();
            Thread current = thread;
            // 在事件线程内回调 close() 时不能 interrupt 自己：中断标记会让随后
            // stop()/get(2s) 这类可中断等待立刻抛 InterruptedException，隧道就停不干净。
            if (current != null && current != Thread.currentThread()) {
                current.interrupt();
            }
        }
    }

    /** 多服务节点的创建参数。 */
    public static NodeOptions nodeOptions(byte[] secretKey, String relayUrl, long unauthenticatedConnectionsMax) {
        return new NodeOptions(optionalBytes(secretKey, 32, "secretKey"), relayUrl,
                unauthenticatedConnectionsMax);
    }

    /** 令牌状态（token 32 字节 + 创建时刻 Unix 毫秒）。 */
    public static TokenState tokenState(byte[] token, long createdAtMs) {
        return new TokenState(requiredBytes(token, 32, "token"), createdAtMs);
    }

    /** 令牌刷新策略。 */
    public static TokenRefreshPolicy tokenRefresh(TokenRefreshPolicyKind kind, long periodMs) {
        return new TokenRefreshPolicy(kind.value(), periodMs);
    }

    /** 便捷的令牌刷新策略枚举（与生成代码的 TokenRefreshKind 一一对应）。 */
    public enum TokenRefreshPolicyKind {
        ALWAYS(TokenRefreshKind.ALWAYS),
        NEVER(TokenRefreshKind.NEVER),
        AFTER(TokenRefreshKind.AFTER);

        private final TokenRefreshKind value;

        TokenRefreshPolicyKind(TokenRefreshKind value) {
            this.value = value;
        }

        TokenRefreshKind value() {
            return value;
        }
    }

    /** 发布单个 Host 服务的参数。 */
    public static HostedServiceOptions hostedServiceOptions(byte[] serviceId, String targetAddr,
                                                           TokenState tokenState,
                                                           TokenRefreshPolicy tokenRefresh,
                                                           HostConfig config) {
        return new HostedServiceOptions(requiredBytes(serviceId, 16, "serviceId"), targetAddr,
                tokenState, tokenRefresh, config);
    }

    /** 创建多服务 Host 节点（单个 iroh Endpoint 上发布多个隔离服务）。 */
    public static CompletableFuture<SculkNode> bindNode(NodeOptions options) {
        ensureLoaded();
        return SculkFfi.sculptNodeBind(options);
    }

    /** 发布服务并返回其操作句柄。 */
    public static CompletableFuture<HostedServiceHandle> startService(SculkNode node, HostedServiceOptions options) {
        ensureLoaded();
        return node.startService(options);
    }

    /** 停止服务（不关闭 Node）。 */
    public static CompletableFuture<Void> stopService(SculkNode node, byte[] serviceId) {
        ensureLoaded();
        return node.stopService(requiredBytes(serviceId, 16, "serviceId"));
    }

    /** 节点稳定状态快照。 */
    public static CompletableFuture<SculkNodeStatus> nodeStatus(SculkNode node) {
        ensureLoaded();
        return node.status();
    }

    /** 节点稳定 EndpointId。 */
    public static String nodeEndpointId(SculkNode node) {
        ensureLoaded();
        return node.endpointId();
    }

    /** 为指定服务轮换令牌并返回新的分享 URI（返回的 JoinUri 调用方负责 close()）。 */
    public static CompletableFuture<JoinUri> rotateServiceToken(SculkNode node, byte[] serviceId) {
        ensureLoaded();
        return node.rotateToken(requiredBytes(serviceId, 16, "serviceId"));
    }

    /** 停止所有服务并关闭 Node。 */
    public static CompletableFuture<Void> closeNode(SculkNode node) {
        ensureLoaded();
        return node.shutdown();
    }

    /** 服务句柄：当前分享 URI（含令牌）。 */
    public static String handleSecretUri(HostedServiceHandle handle) throws ScuLkException {
        // joinUri() 返回原生对象，取完字符串就关掉。
        try (JoinUri uri = await(handle.joinUri())) {
            return uri.exposeSecretUri();
        }
    }

    /** 服务句柄：当前令牌状态。 */
    public static TokenState handleTokenState(HostedServiceHandle handle) throws ScuLkException {
        return await(handle.tokenState());
    }

    /** 服务句柄：稳定状态快照。 */
    public static HostedServiceStatus handleStatus(HostedServiceHandle handle) throws ScuLkException {
        return await(handle.status());
    }

    /** 服务句柄：立即轮换令牌并返回新的分享 URI（返回的 JoinUri 调用方负责 close()）。 */
    public static JoinUri handleRotateToken(HostedServiceHandle handle) throws ScuLkException {
        return await(handle.rotateToken());
    }

    /** 服务句柄：独立停止此服务。 */
    public static void handleStop(HostedServiceHandle handle) throws ScuLkException {
        await(handle.stop());
    }

    /** 服务句柄：服务标识（16 字节）。 */
    public static byte[] handleServiceId(HostedServiceHandle handle) {
        return toByteArray(handle.serviceId());
    }

    /** 应用数据目录（{@code {data_dir}/sculk/}）。 */
    public static String dataDir() throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistDataDir();
    }

    /** 默认节点密钥文件路径。 */
    public static String defaultKeyPath() throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistDefaultKeyPath();
    }

    /** 默认 host 状态文件路径。 */
    public static String defaultHostStatePath() throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistDefaultHostStatePath();
    }

    /** 加载稳定节点密钥；不存在时生成并写入。 */
    public static byte[] loadOrGenerateKey(String path) throws ScuLkException {
        ensureLoaded();
        try (SecretKey key = SculkFfi.persistLoadOrGenerateKey(path)) {
            return toByteArray(key.toBytes());
        }
    }

    /** 生成并写入新的节点密钥（覆盖已有文件）。 */
    public static byte[] generateNewKey(String path) throws ScuLkException {
        ensureLoaded();
        try (SecretKey key = SculkFfi.persistGenerateNewKey(path)) {
            return toByteArray(key.toBytes());
        }
    }

    /** 加载 host 状态；文件不存在时返回 null。 */
    public static HostState loadHostState(String path) throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistLoadHostState(path);
    }

    /** 原子保存 host 状态。 */
    public static void saveHostState(String path, HostState state) throws ScuLkException {
        ensureLoaded();
        SculkFfi.persistSaveHostState(path, state);
    }

    /** 加载默认位置的用户偏好 profile（不存在时返回默认值）。 */
    public static Profile loadProfile() throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistLoadProfile();
    }

    /** 保存用户偏好 profile 到默认位置。 */
    public static void saveProfile(Profile profile) throws ScuLkException {
        ensureLoaded();
        SculkFfi.persistSaveProfile(profile);
    }

    /** 从指定路径加载 profile。 */
    public static Profile loadProfileFrom(String path) throws ScuLkException {
        ensureLoaded();
        return SculkFfi.persistLoadProfileFrom(path);
    }

    /** 保存 profile 到指定路径。 */
    public static void saveProfileTo(String path, Profile profile) throws ScuLkException {
        ensureLoaded();
        SculkFfi.persistSaveProfileTo(path, profile);
    }

    /** host 端偏好配置。 */
    public static HostProfile hostProfile(int port, TokenRefreshSetting tokenRefresh) {
        return new HostProfile((short) port, tokenRefresh);
    }

    /** join 端偏好配置。 */
    public static JoinProfile joinProfile(int port) {
        return new JoinProfile((short) port);
    }

    /** relay 偏好配置。 */
    public static RelayProfile relayProfile(boolean custom, String url) {
        return new RelayProfile(custom, url);
    }

    /** 用户偏好配置根结构。 */
    public static Profile profile(HostProfile host, JoinProfile join, RelayProfile relay) {
        return new Profile(host, join, relay);
    }

    /** 开始监听 Minecraft LAN 公告（224.0.2.60:4445），发现可连接的本机服务后结束；调用方负责 close()。 */
    public static LanScanner lanScannerStart() throws ScuLkException {
        ensureLoaded();
        return SculkFfi.lanScannerStart();
    }

    /** 向本机 Minecraft 客户端周期性发布 LAN 公告（在 multiplayer 列表里出现）。调用方负责 close()。 */
    public static LanBroadcaster lanBroadcasterStart(String name, int port) throws ScuLkException {
        ensureLoaded();
        return SculkFfi.lanBroadcasterStart(name, (short) port);
    }

    private static byte[] toByteArray(List<Byte> raw) {
        if (raw == null) {
            return null;
        }
        byte[] out = new byte[raw.size()];
        for (int i = 0; i < out.length; i++) {
            Byte value = raw.get(i);
            out[i] = value == null ? 0 : value;
        }
        return out;
    }

    private static List<Byte> toByteList(byte[] raw) {
        if (raw == null) {
            return null;
        }
        List<Byte> out = new ArrayList<>(raw.length);
        for (byte b : raw) {
            out.add(b);
        }
        return out;
    }

    /** 必填字段：长度不符立即报错，不等 Rust 侧处理。 */
    private static List<Byte> requiredBytes(byte[] raw, int expected, String field) {
        if (raw == null) {
            throw new IllegalArgumentException(field + " must not be null (expected " + expected + " bytes)");
        }
        if (raw.length != expected) {
            throw new IllegalArgumentException(field + " must be " + expected + " bytes, got " + raw.length);
        }
        return toByteList(raw);
    }

    /** 可选字段：null 表示交给 Rust 侧生成或使用默认值。 */
    private static List<Byte> optionalBytes(byte[] raw, int expected, String field) {
        return raw == null ? null : requiredBytes(raw, expected, field);
    }

    /**
     * 同步等待 FFI future 完成，内部 {@code join()} 会一直阻塞到 Rust 侧返回。
     * 不要在 Minecraft 主线程调用；主线程要么用返回 future 的异步接口，要么把这段调用放到后台线程。
     */
    private static <T> T await(CompletableFuture<T> future) throws ScuLkException {
        try {
            return future.join();
        } catch (CompletionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof ScuLkException sculk) {
                throw sculk;
            }
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(cause);
        }
    }
}
