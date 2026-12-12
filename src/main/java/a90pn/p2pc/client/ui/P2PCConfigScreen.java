package a90pn.p2pc.client.ui;
import a90pn.p2pc.client.Lang;

import a90pn.p2pc.client.HostSettings;
import a90pn.p2pc.compat.BaseScreen;
import a90pn.p2pc.compat.Cycles;
import a90pn.p2pc.compat.Gfx;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/**
 * 模组设置页：修改下次开房间的默认值和联机开关。
 * 改动即时写入 {@code config/p2pc-client.properties}，不影响正在进行的房间。
 */
public class P2PCConfigScreen extends BaseScreen {
    private static final int WIDGET_WIDTH = 220;
    private static final int ROW = 24;

    private final Screen parent;
    private int top;
    private EditBox portBox;
    private EditBox motdBox;

    public P2PCConfigScreen(Screen parent) {
        super(Lang.c("p2pc.settings.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = this.width / 2 - WIDGET_WIDTH / 2;
        this.top = this.height / 2 - 92;
        int y = this.top;

        this.portBox = new EditBox(this.font, x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.settings.port"));
        this.portBox.setValue(Integer.toString(HostSettings.lastPort()));
        this.portBox.setMaxLength(5);
        this.portBox.setResponder(value -> {
            if (value.isEmpty()) {
                return;
            }
            try {
                int port = Integer.parseInt(value);
                if (port >= 1024 && port <= 65535) {
                    HostSettings.setLastPort(port);
                }
            } catch (NumberFormatException ignored) {
                // 输入尚未成形，忽略
            }
        });
        y += ROW;
        this.addRenderableWidget(this.portBox);

        y += ROW;
        this.addRenderableWidget(Cycles.cycle(type -> Component.literal(displayName(type)),
                HostSettings.gameMode(),
                x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.host.label.gamemode"),
                (button, value) -> HostSettings.setGameMode(value),
                GameType.SURVIVAL, GameType.CREATIVE, GameType.ADVENTURE, GameType.SPECTATOR));

        y += ROW;
        this.addRenderableWidget(CycleButton.onOffBuilder(HostSettings.allowCommands())
                .create(x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.host.label.cheats"),
                        (button, value) -> HostSettings.setAllowCommands(value)));

        y += ROW;
        this.addRenderableWidget(CycleButton.onOffBuilder(HostSettings.allowOfflinePlayers())
                .create(x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.host.label.offline"),
                        (button, value) -> HostSettings.setAllowOfflinePlayers(value)));

        y += ROW;
        this.addRenderableWidget(CycleButton.onOffBuilder(HostSettings.pvp())
                .create(x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.host.label.pvp"),
                        (button, value) -> HostSettings.setPvp(value)));

        // 服务器描述同时用作局域网公告名
        y += ROW;
        this.motdBox = new EditBox(this.font, x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.host.label.motd"));
        this.motdBox.setValue(HostSettings.motd());
        this.motdBox.setMaxLength(64);
        this.motdBox.setResponder(HostSettings::setMotd);
        this.addRenderableWidget(this.motdBox);

        y += ROW;
        this.addRenderableWidget(CycleButton.onOffBuilder(HostSettings.lanAnnounce())
                .create(x, y, WIDGET_WIDTH, 20, Lang.c("p2pc.settings.announce"),
                        (button, value) -> HostSettings.setLanAnnounce(value)));

        y += ROW + 8;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(x, y, WIDGET_WIDTH, 20)
                .build());
    }

    @Override
    protected void drawContents(Object guiGraphics, int mouseX, int mouseY, float partialTick) {
        Gfx.centeredText(guiGraphics, this.font, this.title, this.width / 2, Math.max(8, this.top - 34),
                0xFFFFFF);
        int x = this.width / 2 - WIDGET_WIDTH / 2;
        Gfx.text(guiGraphics, this.font, Lang.s("p2pc.settings.port"), x, this.top - 10, 0xA0A0A0);
        Gfx.centeredText(guiGraphics, this.font,
                Lang.c("p2pc.settings.announce.tip"),
                this.width / 2, this.top + ROW * 6 + 2, 0x808080);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(this.minecraft, this.parent);
        }
    }

    private static String displayName(GameType type) {
        return switch (type) {
            case SURVIVAL -> Lang.s("gameMode.survival");
            case CREATIVE -> Lang.s("gameMode.creative");
            case ADVENTURE -> Lang.s("gameMode.adventure");
            case SPECTATOR -> Lang.s("gameMode.spectator");
        };
    }
}
