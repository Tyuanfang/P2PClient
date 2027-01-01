package a90pn.p2pc.client.ui;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkClient;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.client.HostSettings;
import a90pn.p2pc.client.Lang;
import a90pn.p2pc.client.RelayPing;
import a90pn.p2pc.compat.BaseScreen;
import a90pn.p2pc.compat.Cycles;
import a90pn.p2pc.compat.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/**
 * 创建房间页：原版「对局域网开放」的替代品，保留游戏模式、允许作弊和端口，另加允许离线玩家、PvP 与 MOTD。
 * 创建后把隧道挂到同一个端口。
 */
public class HostUI extends BaseScreen {
    private static final int COLUMN = 150;
    private static final int GAP = 8;
    private static final int MIN_PORT = 1024;
    private static final int MAX_PORT = 65535;
    // 纵向布局（相对 top）：标题 0，行1 标签 18/控件 29，行2 标签 54/控件 65，
    // 分组标题 94，行3 标签 108/控件 119，行4 145，创建 176，返回 200，提示 226。
    private static final int CONTENT_HEIGHT = 235;
    private static final int LABEL_ROW1_Y = 18;
    private static final int ROW1_Y = 29;
    private static final int LABEL_ROW2_Y = 54;
    private static final int ROW2_Y = 65;
    private static final int SECTION_Y = 94;
    private static final int LABEL_ROW3_Y = 108;
    private static final int ROW3_Y = 119;
    private static final int ROW4_Y = 145;
    private static final int CREATE_Y = 176;
    private static final int BACK_Y = 200;
    private static final int HINT_Y = 226;
    /** 小窗口下的压缩布局总高（GUI 高 < 280 时启用）。 */
    private static final int COMPACT_CONTENT_HEIGHT = 200;

    private final Screen parent;

    private EditBox portBox;
    private EditBox motdBox;
    private GameType gameMode = GameType.SURVIVAL;
    private boolean allowCheats;
    private boolean offline;
    private boolean pvp = true;
    private boolean gate;
    private String errorText = "";
    private long errorUntil;

    private int leftX;
    private int rightX;
    private int top;
    private int labelRow1Y;
    private int row1Y;
    private int labelRow2Y;
    private int row2Y;
    private int sectionY;
    private int labelRow3Y;
    private int row3Y;
    private int row4Y;
    private int createY;
    private int backY;
    private int hintY;

    public HostUI(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.gameMode = HostSettings.gameMode();
        this.allowCheats = HostSettings.allowCommands();
        this.offline = HostSettings.allowOfflinePlayers();
        this.pvp = HostSettings.pvp();
        this.gate = HostSettings.gateEnabled();

        int total = COLUMN * 2 + GAP;
        this.leftX = this.width / 2 - total / 2;
        this.rightX = this.leftX + COLUMN + GAP;
        boolean compact = this.height < 280;
        int contentHeight = compact ? COMPACT_CONTENT_HEIGHT : CONTENT_HEIGHT;
        this.top = Math.max(4, (this.height - contentHeight) / 2);
        if (compact) {
            // 小窗口（858×540 窗口时 GUI 高约 270）：压缩行距，底部提示才不会被窗口裁掉。
            this.labelRow1Y = this.top + 12;
            this.row1Y = this.top + 22;
            this.labelRow2Y = this.top + 44;
            this.row2Y = this.top + 54;
            this.sectionY = this.top + 78;
            this.labelRow3Y = this.top + 88;
            this.row3Y = this.top + 98;
            this.row4Y = this.top + 120;
            this.createY = this.top + 146;
            this.backY = this.top + 168;
            this.hintY = this.top + 192;
        } else {
            this.labelRow1Y = this.top + LABEL_ROW1_Y;
            this.row1Y = this.top + ROW1_Y;
            this.labelRow2Y = this.top + LABEL_ROW2_Y;
            this.row2Y = this.top + ROW2_Y;
            this.sectionY = this.top + SECTION_Y;
            this.labelRow3Y = this.top + LABEL_ROW3_Y;
            this.row3Y = this.top + ROW3_Y;
            this.row4Y = this.top + ROW4_Y;
            this.createY = this.top + CREATE_Y;
            this.backY = this.top + BACK_Y;
            this.hintY = this.top + HINT_Y;
        }

        this.addRenderableWidget(Cycles.cycle(this::gameModeName, this.gameMode,
                this.leftX, this.row1Y, COLUMN, 20, Lang.c("p2pc.host.label.gamemode"),
                (button, value) -> this.gameMode = value,
                GameType.SURVIVAL, GameType.CREATIVE, GameType.ADVENTURE, GameType.SPECTATOR));

        this.addRenderableWidget(CycleButton.onOffBuilder(this.allowCheats)
                .create(this.rightX, this.row1Y, COLUMN, 20, Lang.c("p2pc.host.label.cheats"),
                        (button, value) -> this.allowCheats = value));

        this.portBox = new EditBox(this.font, this.leftX, this.row2Y, COLUMN, 20, Lang.c("p2pc.host.label.port"));
        this.portBox.setMaxLength(5);
        this.portBox.setValue(Integer.toString(HostSettings.lastPort()));
        a90pn.p2pc.compat.Fields.digitsOnly(this.portBox, 5);
        this.addRenderableWidget(this.portBox);

        this.motdBox = new EditBox(this.font, this.rightX, this.row2Y, COLUMN, 20,
                Lang.c("p2pc.host.label.motd"));
        this.motdBox.setMaxLength(64);
        this.motdBox.setValue(HostSettings.motd());
        this.motdBox.setHint(Lang.c("p2pc.host.motd_hint").withStyle(net.minecraft.ChatFormatting.GRAY));
        this.addRenderableWidget(this.motdBox);

        this.addRenderableWidget(CycleButton.onOffBuilder(this.offline)
                .withTooltip(value -> net.minecraft.client.gui.components.Tooltip.create(value
                        ? Lang.c("p2pc.host.offline_on")
                        : Lang.c("p2pc.host.offline_off")))
                .create(this.leftX, this.row3Y, COLUMN, 20, Lang.c("p2pc.host.label.offline"),
                        (button, value) -> this.offline = value));

        this.addRenderableWidget(CycleButton.onOffBuilder(this.pvp)
                .create(this.rightX, this.row3Y, COLUMN, 20, Lang.c("p2pc.host.label.pvp"),
                        (button, value) -> this.pvp = value));

        this.addRenderableWidget(CycleButton.onOffBuilder(this.gate)
                .withTooltip(value -> net.minecraft.client.gui.components.Tooltip.create(value
                        ? Lang.c("p2pc.host.gate_on")
                        : Lang.c("p2pc.host.gate_off")))
                .create(this.leftX, this.row4Y, COLUMN, 20, Lang.c("p2pc.host.label.gate"),
                        (button, value) -> this.gate = value));

        this.addRenderableWidget(Button.builder(Lang.c("p2pc.host.create"), button -> this.startRoom())
                .bounds(this.width / 2 - 110, this.createY, 220, 20)
                .build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> this.onClose())
                .bounds(this.width / 2 - 110, this.backY, 220, 20)
                .build());
    }

    private Component gameModeName(GameType type) {
        return switch (type) {
            case SURVIVAL -> Lang.c("gameMode.survival");
            case CREATIVE -> Lang.c("gameMode.creative");
            case ADVENTURE -> Lang.c("gameMode.adventure");
            case SPECTATOR -> Lang.c("gameMode.spectator");
        };
    }

    private void showError(String message) {
        this.errorText = message;
        this.errorUntil = System.currentTimeMillis() + 2400L;
    }

    private void startRoom() {
        Minecraft minecraft = this.minecraft;
        if (minecraft == null) {
            return;
        }

        SculkManager manager = P2PC.manager();
        SculkStatues current = manager == null ? SculkStatues.NULL : manager.getStatus();
        if (manager == null) {
            showError(Lang.s("p2pc.host.error.not_ready"));
            return;
        }
        if (current == SculkStatues.JOIN) {
            showError(Lang.s("p2pc.host.error.joining"));
            return;
        }
        if (current == SculkStatues.HOST) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, HostScreen.reopen(this.parent));
            return;
        }

        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            showError(Lang.s("p2pc.host.error.no_singleplayer"));
            return;
        }

        String text = this.portBox.getValue().trim();
        if (text.isEmpty()) {
            showError(Lang.s("p2pc.host.error.port_empty"));
            return;
        }
        int port;
        try {
            port = Integer.parseInt(text);
        } catch (NumberFormatException error) {
            showError(Lang.s("p2pc.host.error.port_not_number"));
            return;
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            showError(Lang.s("p2pc.host.error.port_range", MIN_PORT, MAX_PORT));
            return;
        }

        int actualPort = port;
        if (!server.isPublished()) {
            boolean published = a90pn.p2pc.compat.Ports.publishServer(server, this.gameMode, this.allowCheats, port);
            if (!published) {
                showError(Lang.s("p2pc.host.error.publish_failed", port));
                return;
            }
        } else {
            // 已经开放过局域网：沿用原端口，游戏模式和作弊设置以首次开放为准。
            actualPort = server.getPort();
            this.portBox.setValue(Integer.toString(actualPort));
        }

        String motd = this.motdBox.getValue().trim();
        if (motd.isEmpty()) {
            motd = Lang.s("p2pc.default.motd");
        }

        // 同步正版验证 / PvP / MOTD 到集成服务器；先记下原正版验证设置供停止房间时恢复。
        boolean previousOnlineMode = server.usesAuthentication();
        server.setUsesAuthentication(!this.offline);
        // 1.21.11 起原版移除了 setPvpAllowed，该开关在新版本不生效
        //? if <1.21.11 {
        server.setPvpAllowed(this.pvp);
        //?}
        server.setMotd(motd);

        HostSettings.setLastPort(actualPort);
        HostSettings.setGameMode(this.gameMode);
        HostSettings.setAllowCommands(this.allowCheats);
        HostSettings.setAllowOfflinePlayers(this.offline);
        HostSettings.setPvp(this.pvp);
        HostSettings.setGateEnabled(this.gate);
        HostSettings.setMotd(motd);

        // 用后台测速选出的最低延迟 relay；还没测出结果时为 null（sculk 用 iroh 默认）。
        String relayUrl = RelayPing.bestUrl();
        P2PC.LOGGER.info("[p2pc] 开房使用 relay: {}", relayUrl == null ? "(iroh 默认)" : relayUrl);
        manager.host(
                SculkClient.hostOptions(actualPort, relayUrl, null, null, null, SculkClient.hostConfig(100L, null)),
                (status, kind, message, reason) -> HostScreen.pushEvent(kind, message, reason));
        HostSettings.markFirstHost();

        a90pn.p2pc.compat.ScreenSwap.to(minecraft, new HostScreen(this.parent, actualPort, previousOnlineMode));
    }

    @Override
    protected void drawContents(Object guiGraphics, int mouseX, int mouseY, float partialTick) {
        int titleY = this.top;
        Gfx.centeredText(guiGraphics, this.font, Lang.c("p2pc.host.create"), this.width / 2, titleY,
                0xFFFFFF);

        // 原版「对局域网开放」布局：标签在上、控件在下，两列对称。
        int label = 0xA0A0A0;
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.gamemode"), this.leftX, this.labelRow1Y, label);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.cheats"), this.rightX, this.labelRow1Y, label);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.port"), this.leftX, this.labelRow2Y, label);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.motd"), this.rightX, this.labelRow2Y, label);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.others"), this.leftX, this.sectionY, 0xFFFFFF);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.offline"), this.leftX, this.labelRow3Y, label);
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.host.label.pvp"), this.rightX, this.labelRow3Y, label);

        boolean isError = System.currentTimeMillis() < this.errorUntil;
        String hint = isError ? this.errorText : Lang.s("p2pc.host.create_hint");
        Gfx.centeredText(guiGraphics, this.font, Component.literal(hint),
                this.width / 2, this.hintY, isError ? 0xFF5555 : 0x808080);
    }

    @Override
    public void onClose() {
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, this.parent);
        }
    }
}
