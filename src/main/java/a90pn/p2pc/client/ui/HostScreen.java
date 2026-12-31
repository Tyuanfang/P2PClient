package a90pn.p2pc.client.ui;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.MassageKind;
import a90pn.p2pc.Sculk.SculkClient;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.client.Lang;
import a90pn.p2pc.client.UiText;
import a90pn.p2pc.compat.BaseScreen;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.ffi.ConnectionSnapshot;
import a90pn.p2pc.ffi.TunnelStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 房间运行页：显示邀请码、在线人数，停止后恢复原来的正版验证设置。
 */
public class HostScreen extends BaseScreen {
    private static final int WIDGET_WIDTH = 220;

    private static final Component TITLE = Lang.c("p2pc.host.title");
    private static final Component PUBLISH_WARNING = Lang.c("p2pc.host.warn_share");
    private static final Component COPY_TIP = Lang.c("p2pc.host.copy_tip");
    private static final Component HELP = Lang.c("p2pc.help.line", UiText.QQ_GROUP);

    private static volatile HostScreen active;
    /**
     * 记下开放局域网前的正版验证设置：Minecraft 没有查询原值的 API，
     * 房间页关闭再打开（暂停菜单 →「管理房间」）时沿用此值。
     */
    private static volatile Boolean rememberedOnlineMode;

    private final Screen parent;
    private final int port;
    private final boolean previousOnlineMode;

    private EditBox inviteBox;
    /** 邀请码到位前保持禁用，避免用户复制到空内容。 */
    private Button copyButton;
    private Button backButton;
    private Button stopButton;
    private Component statusText = Lang.c("p2pc.host.creating");
    private int statusColor = 0xA0A0A0;
    private Component playersText = Lang.c("p2pc.host.players", 0);
    private int players;
    private boolean stopped;
    private Component portText = Lang.c("p2pc.host.port", 0);

    /** 纵向布局：从邀请码框到帮助行依次排开，避免文字压到按钮上。 */
    private static final int CONTENT_HEIGHT = 175;
    private static final int STATUS_LINE_HEIGHT = 10;
    private static final int MAX_STATUS_LINES = 3;
    private int top;
    private int inviteY;
    private int copyY;
    private int warnY;
    private int statusY;
    private int playersY;
    private int backY;
    private int stopY;
    private int tipY;
    private int helpY;

    public HostScreen(Screen parent, int port, boolean previousOnlineMode) {
        super(Lang.c("p2pc.host.screen_title"));
        this.parent = parent;
        this.port = port;
        this.previousOnlineMode = previousOnlineMode;
        rememberedOnlineMode = previousOnlineMode;
    }

    public static HostScreen reopen(Screen parent) {
        Minecraft minecraft = Minecraft.getInstance();
        IntegratedServer server = minecraft.getSingleplayerServer();
        int port = server != null ? server.getPort() : 0;
        Boolean remembered = rememberedOnlineMode;
        return new HostScreen(parent, port, remembered == null || remembered);
    }

    /** HostUI 注册的回调转发入口；事件在隧道线程上。 */
    public static void pushEvent(MassageKind kind, String message, String reason) {
        Minecraft.getInstance().execute(() -> {
            HostScreen screen = active;
            if (screen != null) {
                screen.onEvent(kind, message, reason);
            }
        });
    }

    private void onEvent(MassageKind kind, String message, String reason) {
        String detail = UiText.detail(message, reason);
        switch (kind) {
            case ERROR -> {
                this.statusText = Component.literal(detail);
                this.statusColor = 0xFF5555;
            }
            case WARNING -> {
                this.statusText = Component.literal(detail);
                this.statusColor = 0xFFAA55;
            }
            case INFO -> {
                this.statusText = Component.literal(detail);
                this.statusColor = 0xA0A0A0;
            }
        }
    }

    @Override
    protected void init() {
        active = this;

        int x = this.width / 2 - WIDGET_WIDTH / 2;
        this.top = Math.max(20, (this.height - CONTENT_HEIGHT) / 2 + 14);
        this.inviteY = this.top;
        this.copyY = this.top + 24;
        this.warnY = this.top + 50;
        this.statusY = this.top + 64;
        this.playersY = this.top + 76;
        this.backY = this.top + 96;
        this.stopY = this.top + 120;
        this.tipY = this.top + 148;
        this.helpY = this.top + 162;
        this.portText = Lang.c("p2pc.host.port", this.port);

        this.inviteBox = new EditBox(this.font, x, this.inviteY, WIDGET_WIDTH, 20, Lang.c("p2pc.host.invite"));
        this.inviteBox.setMaxLength(256);
        this.inviteBox.setEditable(false);
        this.inviteBox.setHint(Lang.c("p2pc.host.invite_hint").withStyle(ChatFormatting.GRAY));
        this.addRenderableWidget(this.inviteBox);

        this.copyButton = Button.builder(Lang.c("p2pc.host.copy"), _ -> this.copyInvite())
                .bounds(x, this.copyY, WIDGET_WIDTH, 20)
                .build();
        this.copyButton.active = false;
        this.addRenderableWidget(this.copyButton);
        this.backButton = Button.builder(CommonComponents.GUI_BACK, _ -> this.onClose())
                .bounds(x, this.backY, WIDGET_WIDTH, 20)
                .build();
        this.addRenderableWidget(this.backButton);
        this.stopButton = Button.builder(Lang.c("p2pc.host.stop"), _ -> this.stopRoom())
                .bounds(x, this.stopY, WIDGET_WIDTH, 20)
                .build();
        this.addRenderableWidget(this.stopButton);

        SculkManager manager = manager();
        if (manager != null) {
            TunnelStatus status = manager.getTunnelStatus();
            if (status != null) {
                String uri = SculkClient.shareUri(status);
                if (uri != null && !uri.isEmpty()) {
                    this.inviteBox.setValue(uri);
                    this.copyButton.active = true;
                    // 重进界面时房间早已就绪：直接显示就绪状态，不要停在默认的「正在创建隧道…」。
                    this.statusText = Lang.c("p2pc.host.ready");
                    this.statusColor = 0x55FF55;
                }
            }
        }
    }

    /** 取管理器；未初始化时返回 null，界面照常显示但不刷新。 */
    private static SculkManager manager() {
        P2PC mod = P2PC.getInstance();
        return mod == null ? null : mod.getSculkManager();
    }

    private void copyInvite() {
        Minecraft minecraft = this.minecraft;
        if (minecraft == null || this.inviteBox == null) {
            return;
        }
        if (this.copyButton != null && !this.copyButton.active) {
            return;
        }
        String uri = this.inviteBox.getValue();
        if (!uri.isEmpty()) {
            minecraft.keyboardHandler.setClipboard(uri);
            this.statusText = Lang.c("p2pc.host.copied");
            this.statusColor = 0x55FF55;
        }
    }

    private void stopRoom() {
        if (this.stopped) {
            return;
        }
        this.stopped = true;

        // 收隧道最多阻塞两秒（stop().get(2s)），不能卡在客户端主线程上。
        Thread cleanup = new Thread(() -> {
            SculkManager manager = manager();
            if (manager != null) {
                manager.close();
            }
        }, "p2pc-host-stop");
        cleanup.setDaemon(true);
        cleanup.start();

        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            IntegratedServer server = minecraft.getSingleplayerServer();
            if (server != null) {
                // 恢复开放前的正版验证设置。
                server.setUsesAuthentication(this.previousOnlineMode);
                // 停止 P2PC 房间时一并关掉原版的「对局域网开放」，窗口标题才会回到单人世界。
                a90pn.p2pc.compat.Ports.unpublishServer(server);
            }
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, this.parent);
            minecraft.updateTitle();
        }
    }

    @Override
    public void tick() {
        super.tick();
        SculkManager manager = manager();
        if (manager == null || this.stopped) {
            return;
        }
        TunnelStatus status = manager.getTunnelStatus();
        if (status == null) {
            return;
        }
        String uri = SculkClient.shareUri(status);
        if (uri != null && !uri.isEmpty() && this.inviteBox != null && !uri.equals(this.inviteBox.getValue())) {
            this.inviteBox.setValue(uri);
            if (this.copyButton != null) {
                this.copyButton.active = true;
            }
            if (this.statusText.getString().equals(Lang.s("p2pc.host.creating"))) {
                this.statusText = Lang.c("p2pc.host.ready");
                this.statusColor = 0x55FF55;
            }
        }
        int alive = 0;
        List<ConnectionSnapshot> connections = status.connections();
        if (connections != null) {
            for (ConnectionSnapshot snapshot : connections) {
                if (snapshot != null && snapshot.alive()) {
                    alive++;
                }
            }
        }
        if (alive != this.players) {
            this.players = alive;
            this.playersText = Lang.c("p2pc.host.players", alive);
        }
    }

    @Override
    protected void drawContents(Object guiGraphics, int mouseX, int mouseY, float partialTick) {
        int titleY = Math.max(8, this.top - 42);
        Gfx.centeredText(guiGraphics, this.font, TITLE, this.width / 2, titleY, 0xFFFFFF);
        Gfx.centeredText(guiGraphics, this.font, this.portText, this.width / 2, this.top - 14, 0x9C9C9C);
        Gfx.centeredText(guiGraphics, this.font, PUBLISH_WARNING, this.width / 2, this.warnY, 0xFF5555);

        // 隧道错误详情可能很长：按窗口宽度换行（最多 3 行，超出加省略号），
        // 并把状态区以下的文字和按钮整体下移，避免横向溢出被裁切或压到别的控件。
        int maxTextWidth = Math.max(120, this.width - 40);
        List<String> statusLines = new ArrayList<>();
        String remaining = this.statusText.getString();
        while (!remaining.isEmpty() && statusLines.size() < MAX_STATUS_LINES) {
            String chunk = this.font.plainSubstrByWidth(remaining, maxTextWidth);
            if (chunk.isEmpty()) {
                chunk = remaining.substring(0, 1);
            }
            int used = chunk.length();
            if (statusLines.size() == MAX_STATUS_LINES - 1 && used < remaining.length()) {
                chunk = this.font.plainSubstrByWidth(remaining,
                        Math.max(0, maxTextWidth - this.font.width("…"))) + "…";
            }
            statusLines.add(chunk);
            remaining = remaining.substring(used);
        }
        int lineCount = Math.max(1, statusLines.size());
        for (int i = 0; i < statusLines.size(); i++) {
            Gfx.centeredText(guiGraphics, this.font, statusLines.get(i), this.width / 2,
                    this.statusY + i * STATUS_LINE_HEIGHT, this.statusColor);
        }
        this.playersY = this.statusY + lineCount * STATUS_LINE_HEIGHT + 2;
        this.backY = this.playersY + 20;
        this.stopY = this.backY + 24;
        this.tipY = this.stopY + 28;
        this.helpY = this.tipY + 14;
        if (this.backButton != null) {
            this.backButton.setY(this.backY);
        }
        if (this.stopButton != null) {
            this.stopButton.setY(this.stopY);
        }

        Gfx.centeredText(guiGraphics, this.font, this.playersText, this.width / 2, this.playersY, 0x9C9C9C);
        Gfx.centeredText(guiGraphics, this.font, COPY_TIP, this.width / 2, this.tipY, 0x707070);
        Gfx.centeredText(guiGraphics, this.font, HELP, this.width / 2, this.helpY, 0x707070);
    }

    @Override
    public void onClose() {
        active = null;
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, this.parent);
        }
    }
}
