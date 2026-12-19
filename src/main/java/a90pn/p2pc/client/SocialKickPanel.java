package a90pn.p2pc.client;

import a90pn.p2pc.client.ui.KickButton;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.mixin.AbstractSelectionListAccessor;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 社交界面玩家列表里的「踢出玩家」按钮。
 *
 * <p>只在内置服务端存在时显示（即房主），每个非自己的在线玩家行放一个 20×20 叉叉按钮，
 * 位置在原版隐藏/举报按钮左侧。按钮挂在 {@link PlayerEntry#children()} 上负责点击，
 * 因为原版 PlayerEntry 不会渲染 children，这里每帧在行内手动绘制。</p>
 */
public final class SocialKickPanel {
    private static final int SIZE = 20;
    /** 原版两个按钮在行右 −48 / −24，踢人按钮放在更左侧。 */
    private static final int RIGHT_OFFSET = 72;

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
        int listTop = list.getY();
        int listBottom = listTop + list.getHeight();
        int rowLeft = list.getRowLeft();
        int rowRight = rowLeft + list.getRowWidth();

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
            int rowHeight = rowBottom - rowTop;
            int x = rowRight - RIGHT_OFFSET;
            int y = rowTop + (rowHeight - SIZE) / 2;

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
                Gfx.enableScissor(graphics, list.getX(), listTop, list.getX() + list.getWidth(), listBottom);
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
