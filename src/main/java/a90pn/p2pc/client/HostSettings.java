package a90pn.p2pc.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;

/**
 * 客户端配置（YAML）。保存房间默认参数、局域网公告开关，以及「首次联机 / 首次开房」记录。
 *
 * <p>文件位于 {@code config/p2pc-client.yml}，可手动编辑，缺失项自动回落默认值。
 * 旧版本的 {@code p2pc-client.properties} 会在首次加载时迁移一份。</p>
 */
public final class HostSettings {
    private static final String FILE_NAME = "p2pc-client.yml";
    private static final String LEGACY_FILE_NAME = "p2pc-client.properties";

    private static boolean loaded;

    private static boolean firstJoin;
    private static boolean firstHost;
    private static boolean lanAnnounce = true;
    private static boolean gateEnabled;

    private static int lastPort = 25565;
    private static GameType gameMode = GameType.SURVIVAL;
    private static boolean allowCommands;
    private static boolean allowOfflinePlayers;
    private static boolean pvp = true;
    private static String motd = "";

    private HostSettings() {
    }

    // ---- 里程碑 ----

    /** 是否已经成功加入过别人的世界。 */
    public static synchronized boolean firstJoin() {
        load();
        return firstJoin;
    }

    /** 记录「首次与他人联机」已完成。 */
    public static synchronized void markFirstJoin() {
        load();
        if (!firstJoin) {
            firstJoin = true;
            save();
        }
    }

    /** 是否已经成功开过一次房间。 */
    public static synchronized boolean firstHost() {
        load();
        return firstHost;
    }

    /** 记录「首次开房」已完成。 */
    public static synchronized void markFirstHost() {
        load();
        if (!firstHost) {
            firstHost = true;
            save();
        }
    }

    // ---- 房间默认参数 ----

    public static synchronized int lastPort() {
        load();
        return lastPort;
    }

    public static synchronized void setLastPort(int port) {
        load();
        lastPort = port;
        save();
    }

    public static synchronized GameType gameMode() {
        load();
        return gameMode;
    }

    public static synchronized void setGameMode(GameType type) {
        load();
        gameMode = type;
        save();
    }

    public static synchronized boolean allowCommands() {
        load();
        return allowCommands;
    }

    public static synchronized void setAllowCommands(boolean value) {
        load();
        allowCommands = value;
        save();
    }

    public static synchronized boolean allowOfflinePlayers() {
        load();
        return allowOfflinePlayers;
    }

    public static synchronized void setAllowOfflinePlayers(boolean value) {
        load();
        allowOfflinePlayers = value;
        save();
    }

    public static synchronized boolean pvp() {
        load();
        return pvp;
    }

    public static synchronized void setPvp(boolean value) {
        load();
        pvp = value;
        save();
    }

    /** 房间描述；未设置过时使用语言表里的默认值。 */
    public static synchronized String motd() {
        load();
        return motd.isEmpty() ? Lang.s("p2pc.default.motd") : motd;
    }

    public static synchronized void setMotd(String value) {
        load();
        motd = value == null ? "" : value;
        save();
    }

    public static synchronized boolean lanAnnounce() {
        load();
        return lanAnnounce;
    }

    public static synchronized void setLanAnnounce(boolean value) {
        load();
        lanAnnounce = value;
        save();
    }

    /** 开房时是否要求加入者等待房主审核。 */
    public static synchronized boolean gateEnabled() {
        load();
        return gateEnabled;
    }

    public static synchronized void setGateEnabled(boolean value) {
        load();
        gateEnabled = value;
        save();
    }

    // ---- 读写 ----

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE_NAME);
    }

    private static Path legacyFile() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(LEGACY_FILE_NAME);
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.isRegularFile(path)) {
            migrateLegacy();
        }
        Map<String, Object> root = readMap(path);
        firstJoin = bool(root, "first-join", firstJoin);
        firstHost = bool(root, "first-host", firstHost);
        lanAnnounce = bool(root, "lan-announce", lanAnnounce);
        gateEnabled = bool(root, "gate-enabled", gateEnabled);
        Map<String, Object> room = map(root, "last-room");
        lastPort = intValue(room, "port", lastPort);
        gameMode = parseGameType(str(room, "game-mode", gameMode.getName()));
        allowCommands = bool(room, "allow-cheats", allowCommands);
        allowOfflinePlayers = bool(room, "allow-offline-players", allowOfflinePlayers);
        pvp = bool(room, "pvp", pvp);
        motd = str(room, "motd", motd);
    }

    private static void save() {
        Path path = file();
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("first-join", firstJoin);
        root.put("first-host", firstHost);
        root.put("lan-announce", lanAnnounce);
        root.put("gate-enabled", gateEnabled);

        Map<String, Object> room = new LinkedHashMap<>();
        room.put("port", lastPort);
        room.put("game-mode", gameMode.getName());
        room.put("allow-cheats", allowCommands);
        room.put("allow-offline-players", allowOfflinePlayers);
        room.put("pvp", pvp);
        room.put("motd", motd);
        root.put("last-room", room);

        String text = "# P2PC 客户端配置（可手动编辑）\n"
                + "# first-join / first-host 记录首次联机与首次开房是否已完成\n"
                + "# last-room 为下一次开房使用的默认参数\n"
                + Yaml.write(root);
        try {
            Files.createDirectories(path.getParent());
            Path tmp = path.resolveSibling(FILE_NAME + ".tmp");
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // 配置写不进去不影响游戏，下次启动再试。
        }
    }

    /** 从旧的 properties 读取一次，写进新 YAML；旧文件改名为 .bak 保留。 */
    private static void migrateLegacy() {
        Path legacy = legacyFile();
        if (!Files.isRegularFile(legacy)) {
            return;
        }
        Properties properties = new Properties();
        try (var in = Files.newBufferedReader(legacy, StandardCharsets.UTF_8)) {
            properties.load(in);
        } catch (IOException ignored) {
            return;
        }
        lastPort = parseInt(properties.getProperty("last-port"), lastPort);
        gameMode = parseGameType(properties.getProperty("game-mode", gameMode.getName()));
        allowCommands = Boolean.parseBoolean(properties.getProperty("allow-commands", String.valueOf(allowCommands)));
        allowOfflinePlayers = Boolean.parseBoolean(properties.getProperty("allow-offline-players", String.valueOf(allowOfflinePlayers)));
        pvp = Boolean.parseBoolean(properties.getProperty("pvp", String.valueOf(pvp)));
        motd = properties.getProperty("motd", motd);
        lanAnnounce = Boolean.parseBoolean(properties.getProperty("lan-announce", String.valueOf(lanAnnounce)));
        save();
        try {
            Files.move(legacy, legacy.resolveSibling(LEGACY_FILE_NAME + ".bak"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // 迁移失败可以下次再来。
        }
    }

    private static Map<String, Object> readMap(Path path) {
        if (!Files.isRegularFile(path)) {
            return Map.of();
        }
        try {
            return Yaml.parse(Files.readAllLines(path, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        if (value instanceof Map<?, ?> nested) {
            return (Map<String, Object>) nested;
        }
        return Map.of();
    }

    private static boolean bool(Map<String, Object> parent, String key, boolean fallback) {
        Object value = parent.get(key);
        return value instanceof Boolean flag ? flag : fallback;
    }

    private static int intValue(Map<String, Object> parent, String key, int fallback) {
        Object value = parent.get(key);
        return value instanceof Integer number ? number : fallback;
    }

    private static String str(Map<String, Object> parent, String key, String fallback) {
        Object value = parent.get(key);
        return value instanceof String text ? text : fallback;
    }

    private static int parseInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static GameType parseGameType(String raw) {
        return GameType.byName(raw, GameType.SURVIVAL);
    }
}
