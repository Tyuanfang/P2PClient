package a90pn.p2pc.client;

import a90pn.p2pc.client.ui.KickButton;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.compat.ListGeometry;
import a90pn.p2pc.mixin.AbstractSelectionListAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/**
 * 社交界面玩家列表里的「踢出玩家」按钮。
 *
 * <p>只在内置服务端存在时显示（即房主），每个非自己的在线玩家行放一个 20×20 叉叉按钮，
 * 位置在原版隐藏/举报按钮左侧。按钮挂在 {@link PlayerEntry#children()} 上负责点击，
 * 因为原版 PlayerEntry 不会渲染 children，这里每帧在行内手动绘制。</p>
 */
public final class SocialKickPanel {
    private static final int SIZE = 20;
    private static final int GAP = 4;

    private SocialKickPanel() {
    }

    /** 每帧由 {@code SocialInteractionsScreenMixin} 在界面绘制后调用。 */
    public static void draw(Object graphics, Screen screen, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            return;
        }
        SocialInteractionsPlayerList list = findList(screen);
        if (list == null) {
            return;
        }
        UUID self = minecraft.player.getUUID();
        List<PlayerEntry> entries = list.children();
        int listTop = ListGeometry.y(list);
        int listBottom = listTop + ListGeometry.height(list);

        boolean scissor = false;
        for (int index = 0; index < entries.size(); index++) {
            PlayerEntry entry = entries.get(index);
            if (entry == null) {
                continue;
            }
            UUID target = entry.getPlayerId();
            if (target.equals(self) || server.getPlayerList().getPlayer(target) == null) {
                continue;
            }
            int rowTop = ((AbstractSelectionListAccessor) list).p2pc$rowTop(index);
            int rowBottom = ((AbstractSelectionListAccessor) list).p2pc$rowBottom(index);

            // 原版按钮（隐藏/举报）在 PlayerEntry.render(Content) 里把 x/y 设到行内，
            // 不同版本 content 偏移不一样（1.21.11 多了 +2），直接拿它们的位置当锚点最稳。
            int anchorX = Integer.MAX_VALUE;
            int anchorY = Integer.MIN_VALUE;
            for (GuiEventListener child : entry.children()) {
                if (child instanceof KickButton) {
                    continue;
                }
                if (child instanceof AbstractWidget widget
                        && widget.getWidth() == SIZE
                        && widget.getHeight() == SIZE) {
                    anchorX = Math.min(anchorX, widget.getX());
                    anchorY = Math.max(anchorY, widget.getY());
                }
            }
            if (anchorX == Integer.MAX_VALUE) {
                continue;
            }
            int x = anchorX - SIZE - GAP;
            int y = anchorY;

            KickButton button = findButton(entry);
            if (button == null) {
                KickButton created = new KickButton(0, 0, Lang.c("p2pc.kick.tooltip"), Lang.c("p2pc.kick.tooltip"),
                        clicked -> kick(target));
                if (!addButton(entry, created)) {
                    continue;
                }
                button = created;
            }
            boolean visible = (rowBottom > listTop) && (rowTop < listBottom);
            button.visible = visible;
            button.active = visible;
            button.setX(x);
            button.setY(y);
            if (!visible) {
                continue;
            }
            if (!scissor) {
                Gfx.enableScissor(graphics, ListGeometry.x(list), listTop,
                        ListGeometry.x(list) + ListGeometry.width(list), listBottom);
                scissor = true;
            }
            button.draw(graphics, mouseX, mouseY);
        }
        if (scissor) {
            Gfx.disableScissor(graphics);
        }
    }

    private static SocialInteractionsPlayerList findList(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof SocialInteractionsPlayerList list) {
                return list;
            }
        }
        return null;
    }

    private static KickButton findButton(PlayerEntry entry) {
        for (GuiEventListener child : entry.children()) {
            if (child instanceof KickButton button) {
                return button;
            }
        }
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean addButton(PlayerEntry entry, KickButton button) {
        try {
            ((List) entry.children()).add(button);
            return true;
        } catch (UnsupportedOperationException error) {
            // 自己或被拉黑的行 children 是不可变列表，跳过。
            return false;
        }
    }

    private static void kick(UUID target) {
        Minecraft minecraft = Minecraft.getInstance();
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            return;
        }
        Component reason = Lang.c("p2pc.kick.reason");
        server.executeIfPossible(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(target);
            if (player != null) {
                player.connection.disconnect(reason);
            }
        });
    }
}
