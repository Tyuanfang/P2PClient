package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.net.GateServer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 社交界面里的「加入验证」审批条：在玩家列表上方显示当前待审核的人，并提供允许/拒绝按钮。
 *
 * <p>只有房主（正在托管房间）且队列非空时出现；点击直接作用于内置服务端的 {@link GateServer}。</p>
 */
public final class GateHostPanel {
    private static final Component ALLOW = Lang.c("p2pc.gate.allow");
    private static final Component DENY = Lang.c("p2pc.gate.deny");

    /** 社交界面上的两个按钮；界面重建时替换。 */
    private static Button allowButton;
    private static Button denyButton;

    private GateHostPanel() {
    }

    /** 在社交界面的 init 末尾挂上两个按钮（默认隐藏，队列非空时才显示）。 */
    public static void attach(Screen screen) {
        allowButton = Button.builder(ALLOW, button -> decide(true))
                .bounds(0, 0, 60, 20)
                .build();
        denyButton = Button.builder(DENY, button -> decide(false))
                .bounds(0, 0, 60, 20)
                .build();
        allowButton.visible = false;
        denyButton.visible = false;
        a90pn.p2pc.compat.Widgets.add(screen, allowButton);
        a90pn.p2pc.compat.Widgets.add(screen, denyButton);
    }

    /** 每帧调用：更新按钮可见性与位置，并画一行提示。 */
    public static void draw(Object graphics, Screen screen) {
        if (allowButton == null || denyButton == null) {
            return;
        }
        List<ServerPlayer> pending = pendingPlayers();
        boolean visible = isHosting() && !pending.isEmpty();
        allowButton.visible = visible;
        denyButton.visible = visible;
        if (!visible) {
            return;
        }

        int[] box = listBox(screen);
        int x = box[0];
        int width = box[2];
        int y = box[1] - 26;
        allowButton.setX(x + width - 126);
        allowButton.setY(y);
        denyButton.setX(x + width - 62);
        denyButton.setY(y);

        String name = pending.get(0).getName().getString();
        Component label = pending.size() > 1
                ? Lang.c("p2pc.gate.pending", name).copy().append(Component.literal(" +" + (pending.size() - 1)))
                : Lang.c("p2pc.gate.pending", name);
        Gfx.fill(graphics, x, y - 2, x + width, y + 22, 0xC0100010);
        Gfx.fill(graphics, x, y - 3, x + width, y - 2, 0x60FFFFFF);
        Gfx.text(graphics, Minecraft.getInstance().font, label, x + 6, y + 6, 0xFFFFFF);
    }

    /** 社交界面关闭时清掉引用，避免指向已销毁的按钮。 */
    public static void detach() {
        allowButton = null;
        denyButton = null;
    }

    private static boolean isHosting() {
        return P2PC.manager() != null && P2PC.manager().getStatus() == SculkStatues.HOST;
    }

    private static List<ServerPlayer> pendingPlayers() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? List.of() : GateServer.pendingPlayers(server);
    }

    private static void decide(boolean allow) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return;
        }
        List<ServerPlayer> pending = GateServer.pendingPlayers(server);
        if (pending.isEmpty()) {
            return;
        }
        ServerPlayer first = pending.get(0);
        if (allow) {
            GateServer.approve(first);
        } else {
            GateServer.deny(first);
        }
    }

    /** 取社交界面里玩家列表的位置（找不到时退回屏幕中央的合理区域）。 */
    private static int[] listBox(Screen screen) {
        for (var child : screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> list) {
                return new int[] {list.getX(), list.getY(), list.getWidth(), list.getHeight()};
            }
        }
        int width = 220;
        return new int[] {screen.width / 2 - width / 2, screen.height / 2, width, 0};
    }
}
