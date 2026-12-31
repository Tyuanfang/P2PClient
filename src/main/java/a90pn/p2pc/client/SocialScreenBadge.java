package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.compat.ListGeometry;
import a90pn.p2pc.ffi.ConnectionSnapshot;
import a90pn.p2pc.ffi.TunnelStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * 社交界面里的 P2PC 连接列表项。
 * 不改原版玩家列表的数据结构，按列表几何位置在底部往上绘制行，数据取自 {@link ConnectionSnapshot}。
 * 目前仅展示；之后加允许/拒绝按钮时在此补命中检测。
 */
public final class SocialScreenBadge {

    /** 行高，与原版列表 itemHeight 对齐。 */
    private static final int ROW_HEIGHT = 20;
    private static final int PADDING_X = 6;
    private static final int TAG_GAP = 6;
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

        // 列表控件本身是整屏宽（背景贴图铺满整屏），真正的玩家列在中列，用 rowLeft/rowWidth。
        int left = playerList.getRowLeft();
        int width = playerList.getRowWidth();
        int bottom = ListGeometry.y(playerList) + ListGeometry.height(playerList);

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
        int maxRows = Math.max(1, Math.min(count, (ListGeometry.height(playerList) / ROW_HEIGHT) / 2));
        for (int index = 0; index < maxRows; index++) {
            ConnectionSnapshot snapshot = connections.get(index);
            int rowY = bottom - (index + 1) * ROW_HEIGHT;
            String name = "P2PC · " + shorten(snapshot.remoteId());
            String tag = snapshot.isRelay() ? Lang.s("p2pc.connection.relay") : Lang.s("p2pc.connection.direct");
            String rtt = snapshot.rttMs() + "ms";
            drawRow(graphics, minecraft, left, width, rowY, index % 2 == 0 ? ROW_BG : ROW_BG_ALT, name, tag, rtt);
        }
    }

    /** 画一行：左侧名字，右侧连接类型与延迟（都按文字宽度右对齐，不依赖固定偏移）。 */
    private static void drawRow(Object graphics, Minecraft minecraft, int left, int width, int y, int background,
                                String name, String tag, String rtt) {
        Gfx.fill(graphics, left, y, left + width, y + ROW_HEIGHT - 1, background);
        int right = left + width - PADDING_X;

        int rttWidth = rtt.isEmpty() ? 0 : minecraft.font.width(rtt);
        int rttX = right - rttWidth;
        int tagRight = rtt.isEmpty() ? right : rttX - TAG_GAP;
        int tagWidth = tag.isEmpty() ? 0 : minecraft.font.width(tag);
        int tagX = tagRight - tagWidth;

        // 名字太宽（窄窗口 / 大 GUI 缩放）时按宽度截断，避免压到右侧的连接类型和延迟。
        int nameMaxWidth = Math.max(0, (tag.isEmpty() ? rttX : tagX) - TAG_GAP - (left + PADDING_X));
        String shownName = name;
        if (minecraft.font.width(shownName) > nameMaxWidth) {
            shownName = minecraft.font.plainSubstrByWidth(name, Math.max(0, nameMaxWidth - minecraft.font.width("…")));
            if (!shownName.isEmpty()) {
                shownName = shownName + "…";
            }
        }

        Gfx.text(graphics, minecraft.font, Component.literal(shownName), left + PADDING_X, y + 6, 0xFFFFFFFF);
        if (!tag.isEmpty()) {
            Gfx.text(graphics, minecraft.font, Component.literal(tag), tagX, y + 6,
                    Lang.s("p2pc.connection.relay").equals(tag) ? 0xFFFFAA00 : 0xFF55FF55);
        }
        if (!rtt.isEmpty()) {
            Gfx.text(graphics, minecraft.font, Component.literal(rtt), rttX, y + 6, 0xFFAAAAAA);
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
