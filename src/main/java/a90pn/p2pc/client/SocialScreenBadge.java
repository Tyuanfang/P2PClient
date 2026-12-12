package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.ffi.ConnectionSnapshot;
import a90pn.p2pc.ffi.TunnelStatus;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.network.chat.Component;

/**
 * 社交界面里的 P2PC 连接列表项。
 * 不改原版玩家列表的数据结构，按列表几何位置在底部往上绘制行，数据取自 {@link ConnectionSnapshot}。
 * 目前仅展示；之后加允许/拒绝按钮时在此补命中检测。
 */
public final class SocialScreenBadge {

    /** 行高，与原版列表 itemHeight 对齐。 */
    private static final int ROW_HEIGHT = 20;
    private static final int PADDING_X = 6;
    private static final int ROW_BG = 0xC0100010;
    private static final int ROW_BG_ALT = 0xC02A1A3A;

    private SocialScreenBadge() {
    }

    /** 每帧由 {@code SocialInteractionsScreenMixin} 在界面绘制后调用；graphics 随版本为 GuiGraphics 或 26.3 的 GuiGraphicsExtractor。 */
    public static void draw(Object graphics, Screen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.font == null) {
            return;
        }

        // 借用原版玩家列表的位置和宽度，不依赖私有字段，跨版本可用。
        List<? extends GuiEventListener> children = screen.children();
        if (children == null || children.isEmpty()) {
            return;
        }
        SocialInteractionsPlayerList playerList = null;
        for (GuiEventListener child : children) {
            if (child instanceof SocialInteractionsPlayerList list) {
                playerList = list;
                break;
            }
        }
        if (playerList == null) {
            return;
        }

        int left = playerList.getX();
        int width = playerList.getWidth();
        int bottom = playerList.getY() + playerList.getHeight();

        SculkManager manager = P2PC.manager();
        TunnelStatus status = manager == null ? null : manager.getTunnelStatus();
        List<ConnectionSnapshot> connections = status == null ? null : status.connections();
        int count = connections == null ? 0 : connections.size();

        if (count == 0) {
            drawRow(graphics, minecraft, left, width, bottom - ROW_HEIGHT, ROW_BG,
                    Lang.s("p2pc.social.empty"), "", "");
            return;
        }

        // 最多画到列表高度的一半，避免盖住原版内容。
        int maxRows = Math.max(1, Math.min(count, (playerList.getHeight() / ROW_HEIGHT) / 2));
        for (int index = 0; index < maxRows; index++) {
            ConnectionSnapshot snapshot = connections.get(index);
            int rowY = bottom - (index + 1) * ROW_HEIGHT;
            String name = "P2PC · " + shorten(snapshot.remoteId());
            String tag = snapshot.isRelay() ? Lang.s("p2pc.connection.relay") : Lang.s("p2pc.connection.direct");
            String rtt = snapshot.rttMs() + "ms";
            drawRow(graphics, minecraft, left, width, rowY, index % 2 == 0 ? ROW_BG : ROW_BG_ALT, name, tag, rtt);
        }
    }

    /** 画一行：左侧名字，右侧连接类型与延迟。 */
    private static void drawRow(Object graphics, Minecraft minecraft, int left, int width, int y, int background,
                                String name, String tag, String rtt) {
        Gfx.fill(graphics, left, y, left + width, y + ROW_HEIGHT - 1, background);
        Gfx.text(graphics, minecraft.font, Component.literal(name), left + PADDING_X, y + 6, 0xFFFFFFFF);
        if (!tag.isEmpty()) {
            Gfx.text(graphics, minecraft.font, Component.literal(tag),
                    left + width - 72, y + 6, Lang.s("p2pc.connection.relay").equals(tag) ? 0xFFFFAA00 : 0xFF55FF55);
        }
        if (!rtt.isEmpty()) {
            Gfx.text(graphics, minecraft.font, Component.literal(rtt), left + width - 40, y + 6, 0xFFAAAAAA);
        }
    }

    /** 对端 ID 是完整公钥，列表只显示前 8 位。 */
    private static String shorten(String remoteId) {
        if (remoteId == null) {
            return Lang.s("p2pc.unknown");
        }
        return remoteId.length() <= 8 ? remoteId : remoteId.substring(0, 8);
    }
}
