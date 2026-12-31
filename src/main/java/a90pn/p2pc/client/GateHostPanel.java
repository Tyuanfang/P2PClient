package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.client.ui.IconButton;
import a90pn.p2pc.compat.*;
import a90pn.p2pc.mixin.AbstractSelectionListAccessor;
import a90pn.p2pc.mixin.SocialInteractionsScreenAccessor;
import a90pn.p2pc.net.GateServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 社交界面里的「加入验证」审核页。
 *
 * <p>房主且开启了加入验证时，在「全部 / 已隐藏 / 已屏蔽」那一行末尾多出一个「审核」标签，
 * 点开后玩家列表区域换成待审核玩家的列表，每条带允许/拒绝按钮。</p>
 */
public final class GateHostPanel {
    private static final int TAB_GAP = 1;
    private static final int ROW_HEIGHT = 36;
    private static final int BUTTON_SIZE = 20;
    //? if <1.21.11 {
    private static final int CONTENT_INSET = 0;
    //?} else {
    /*private static final int CONTENT_INSET = 2;
    *///?}

    private static final Object YES_IDLE =
            Textures.of("p2pc", "textures/gui/yes_button.png");
    private static final Object YES_HOVER =
            Textures.of("p2pc", "textures/gui/yes_button_highlighted.png");
    private static final Object YES_DISABLED =
            Textures.of("p2pc", "textures/gui/yes_button_disabled.png");
    private static final Object NO_IDLE =
            Textures.of("p2pc", "textures/gui/no_button.png");
    private static final Object NO_HOVER =
            Textures.of("p2pc", "textures/gui/no_button_highlighted.png");
    private static final Object NO_DISABLED =
            Textures.of("p2pc", "textures/gui/no_button_disabled.png");
    /** 每一行待审核玩家对应的允许/拒绝按钮（最多 MAX_PENDING 行）。 */
    private static final List<IconButton> allowButtons = new ArrayList<>();
    private static final List<IconButton> denyButtons = new ArrayList<>();
    /** draw 里当前每一行对应的玩家，点击时用来确认是哪个人。 */
    private static final ServerPlayer[] rowPlayers = new ServerPlayer[GateServer.MAX_PENDING];
    /** 每一行玩家的皮肤提供者（换人时重新取）。 */
    private static final Object[] rowSkins = new Object[GateServer.MAX_PENDING];
    private static Screen attached;
    private static Button allTab;
    private static Button hiddenTab;
    private static Button blockedTab;
    private static Button reviewTab;
    /** 原版「已屏蔽」页的「使用 Microsoft 账户管理」按钮（审核页打开时藏起来）。 */
    private static Button blockingHintButton;
    private static boolean reviewOpen;

    private GateHostPanel() {
    }

    /** 在社交界面的 init 末尾挂上「审核」标签与列表里的按钮。 */
    public static void attach(Screen screen) {
        attached = screen;
        reviewOpen = false;
        allTab = null;
        hiddenTab = null;
        blockedTab = null;
        reviewTab = null;
        blockingHintButton = null;
        allowButtons.clear();
        denyButtons.clear();
        for (int i = 0; i < rowPlayers.length; i++) {
            rowPlayers[i] = null;
            rowSkins[i] = null;
        }

        if (!isHosting() || !HostSettings.gateEnabled()) {
            return;
        }
        SocialInteractionsPlayerList list = findList(screen);
        if (list == null || !(screen instanceof SocialInteractionsScreenAccessor accessor)) {
            return;
        }
        Button all = accessor.p2pc$allButton();
        Button hidden = accessor.p2pc$hiddenButton();
        Button blocked = accessor.p2pc$blockedButton();
        if (all == null || hidden == null || blocked == null) {
            return;
        }
        allTab = all;
        hiddenTab = hidden;
        blockedTab = blocked;

        blockingHintButton = accessor.p2pc$blockingHintButton();

        // 原版三个标签铺满整行；现在把整行分成四列。
        int rowLeft = list.getRowLeft();
        int rowWidth = list.getRowWidth();
        int tabWidth = Math.max(1, (rowWidth - TAB_GAP * 3) / 4);
        int y = all.getY();
        int height = Math.max(20, all.getHeight());
        reviewTab = Button.builder(Lang.c("p2pc.gate.tab"), button -> openReview())
                .bounds(rowLeft + (tabWidth + TAB_GAP) * 3, y, tabWidth, height)
                .build();
        reviewTab.setTooltip(Tooltip.create(Lang.c("p2pc.gate.tab_tip")));
        Widgets.add(screen, reviewTab);
        layoutTabs(list);

        for (int slot = 0; slot < GateServer.MAX_PENDING; slot++) {
            int index = slot;
            IconButton allow = new IconButton(
                    0,
                    0,
                    Lang.c("p2pc.gate.allow"),
                    Lang.c("p2pc.gate.allow"),
                    button -> decide(index, true),
                    YES_IDLE,
                    YES_HOVER,
                    YES_DISABLED);
            IconButton deny = new IconButton(
                    0,
                    0,
                    Lang.c("p2pc.gate.deny"),
                    Lang.c("p2pc.gate.deny"),
                    button -> decide(index, false),
                    NO_IDLE,
                    NO_HOVER,
                    NO_DISABLED);
            allow.visible = false;
            allow.active = false;
            deny.visible = false;
            deny.active = false;
            addChild(screen, allow);
            addChild(screen, deny);
            allowButtons.add(allow);
            denyButtons.add(deny);
        }
    }

    /** 审核页是否打开（打开时其它自绘内容不画）。 */
    public static boolean isReviewOpen() {
        return reviewOpen;
    }

    /** 审核页热键（P）：有待审核玩家、当前没开审核页时，直接切到审核页。 */
    public static boolean tryOpenReview(Screen screen) {
        if (screen != attached || reviewTab == null || reviewOpen) {
            return false;
        }
        if (screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox) {
            // 正在搜索框里打字，别抢 P。
            return false;
        }
        if (!isHosting() || !HostSettings.gateEnabled() || pendingPlayers().isEmpty()) {
            return false;
        }
        openReview();
        return true;
    }

    /**
     * 窗口大小变化、或从子界面（如原版「使用 Microsoft 账户管理」的确认链接屏）返回时，
     * Screen 只会调 repositionElements() 而不会重新 init()；原版会把三个标签重新排成三列，
     * 所以要在它之后把标签再排回四列并同步宽度。
     */
    public static void relayout(Screen screen) {
        if (screen != attached || reviewTab == null || !isHosting() || !HostSettings.gateEnabled()) {
            return;
        }
        SocialInteractionsPlayerList list = findList(screen);
        if (list == null) {
            return;
        }
        layoutTabs(list);
    }

    private static void layoutTabs(SocialInteractionsPlayerList list) {
        if (allTab == null || hiddenTab == null || blockedTab == null || reviewTab == null) {
            return;
        }
        int rowLeft = list.getRowLeft();
        int rowWidth = list.getRowWidth();
        int tabWidth = Math.max(1, (rowWidth - TAB_GAP * 3) / 4);
        int y = allTab.getY();
        int height = Math.max(20, allTab.getHeight());
        Button[] tabs = {allTab, hiddenTab, blockedTab, reviewTab};
        int x = rowLeft;
        for (Button tab : tabs) {
            tab.setX(x);
            tab.setY(y);
            tab.setWidth(tabWidth);
            //? if >=1.21 {
            tab.setHeight(height);
            //?}
            x += tabWidth + TAB_GAP;
        }
    }

    /** 每帧在界面绘制结束后调用。 */
    public static void draw(Object graphics, Screen screen, int mouseX, int mouseY) {
        if (screen != attached) {
            return;
        }
        if (!isHosting() || !HostSettings.gateEnabled() || reviewTab == null) {
            reviewOpen = false;
            return;
        }
        SocialInteractionsPlayerList list = findList(screen);
        if (list == null) {
            return;
        }
        if (!reviewOpen) {
            //? if >=1.21 {
            list.visible = true;
            //?}
            hideActions();
            return;
        }
        // 原版标签被点过（消息恢复了下划线）就关掉审核页，回到原版页面。
        if (isUnderlined(allTab) || isUnderlined(hiddenTab) || isUnderlined(blockedTab)) {
            closeReview();
            //? if >=1.21 {
            list.visible = true;
            //?}
            hideActions();
            return;
        }

        //? if >=1.21 {
        list.visible = false;
        //?}
        // 原版每帧都会把「使用 Microsoft 账户管理」按钮按 page==BLOCKED 重新设成 visible，
        // 先点「已屏蔽」再进审核页时它会留在审核页里；这里在审核页打开期间每帧把它藏起来。
        // 点它会进原版确认链接屏，返回时只走 repositionElements，容易把标签排版弄乱。
        if (blockingHintButton != null) {
            blockingHintButton.visible = false;
        }
        int left = list.getRowLeft();
        int right = left + list.getRowWidth();
        int top = ListGeometry.y(list);
        int bottom = top + ListGeometry.height(list);

        // 原版列表底纹（不是平涂）。
        Gfx.enableScissor(graphics, ListGeometry.x(list), top,
                ListGeometry.x(list) + ListGeometry.width(list), bottom);
        //? if <26.3 {
        ((AbstractSelectionListAccessor) list)
                .p2pc$renderListBackground((net.minecraft.client.gui.GuiGraphics) graphics);
        //?} else {
        /*((AbstractSelectionListAccessor) list)
                .p2pc$renderListBackground((net.minecraft.client.gui.GuiGraphicsExtractor) graphics);
        *///?}
        Gfx.disableScissor(graphics);

        List<ServerPlayer> pending = pendingPlayers();
        int count = Math.min(pending.size(), GateServer.MAX_PENDING);
        Font font = Minecraft.getInstance().font;
        if (count == 0) {
            hideActions();
            Gfx.centeredText(graphics, font,
                    Lang.c("p2pc.gate.empty").copy().withStyle(ChatFormatting.GRAY),
                    (left + right) / 2, (top + bottom) / 2 - 4, 0xFFFFFFFF);
            return;
        }

        // 与原版玩家列表一致：行高 36，每行一个 24×24 头像 + 名字，按钮靠右。
        int y = top + 4;
        for (int i = 0; i < count; i++) {
            ServerPlayer player = pending.get(i);
            if (!player.equals(rowPlayers[i])) {
                rowPlayers[i] = player;
                rowSkins[i] = Skins.lookup(player.getGameProfile());
            }
            drawRow(graphics, font, player, rowSkins[i], i, left, y, list.getRowWidth(), mouseX, mouseY);
            y += ROW_HEIGHT;
        }
        for (int i = count; i < allowButtons.size(); i++) {
            rowPlayers[i] = null;
            rowSkins[i] = null;
            hide(allowButtons.get(i));
            hide(denyButtons.get(i));
        }
    }

    /**
     * 画一行待审核玩家，布局照原版 PlayerEntry：24×24 头像、名字在头像右侧 4px，
     * 按钮靠右（距内容区右边缘 4px）。1.21.11 起原版内容区四周再缩 2px。
     */
    private static void drawRow(
            Object graphics,
            Font font,
            ServerPlayer player,
            Object skinLookup,
            int slot,
            int left,
            int rowTop,
            int rowWidth,
            int mouseX,
            int mouseY) {
        int contentX = left + CONTENT_INSET;
        int contentY = rowTop + CONTENT_INSET;
        int contentWidth = rowWidth - CONTENT_INSET * 2;
        int contentHeight = ROW_HEIGHT - CONTENT_INSET * 2;

        Gfx.fill(
                graphics,
                contentX, contentY,
                contentX + contentWidth, contentY + contentHeight,
                0xFF4A4A4A);
        Skins.drawFace(
                graphics, Skins.skin(skinLookup),
                contentX + 4, contentY + (contentHeight - 24) / 2, 24);
        Gfx.text(
                graphics, font, player.getName(),
                contentX + 32, contentY + (contentHeight - 9) / 2, 0xFFFFFFFF);

        IconButton allow = allowButtons.get(slot);
        IconButton deny = denyButtons.get(slot);
        int buttonY = contentY + (contentHeight - BUTTON_SIZE) / 2;
        int denyX = contentX + contentWidth - 4 - BUTTON_SIZE;
        int allowX = denyX - 4 - BUTTON_SIZE;
        allow.setX(allowX);
        allow.setY(buttonY);
        allow.visible = true;
        allow.active = true;
        deny.setX(denyX);
        deny.setY(buttonY);
        deny.visible = true;
        deny.active = true;
        allow.draw(graphics, mouseX, mouseY);
        deny.draw(graphics, mouseX, mouseY);
    }

    private static void openReview() {
        if (reviewTab == null || attached == null) {
            return;
        }
        if (allTab == null || hiddenTab == null || blockedTab == null) {
            return;
        }
        reviewOpen = true;
        reviewTab.setMessage(Lang.c("p2pc.gate.tab").copy().withStyle(ChatFormatting.UNDERLINE));
        // 原版标签去掉选中下划线（点它们时原版 showPage 会自己恢复）。
        allTab.setMessage(Component.translatable("gui.socialInteractions.tab_all"));
        hiddenTab.setMessage(Component.translatable("gui.socialInteractions.tab_hidden"));
        blockedTab.setMessage(Component.translatable("gui.socialInteractions.tab_blocked"));
    }

    private static void closeReview() {
        reviewOpen = false;
        if (reviewTab != null) {
            reviewTab.setMessage(Lang.c("p2pc.gate.tab"));
        }
    }

    private static boolean isUnderlined(Button tab) {
        return tab != null && tab.getMessage().getStyle().isUnderlined();
    }

    private static void decide(int slot, boolean allow) {
        if (slot < 0 || slot >= GateServer.MAX_PENDING) {
            return;
        }
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return;
        }
        List<ServerPlayer> pending = GateServer.pendingPlayers(server);
        if (slot >= pending.size()) {
            return;
        }
        ServerPlayer player = pending.get(slot);
        // GateServer 要求所有方法都在服务端主线程调用；按钮回调是客户端渲染线程。
        server.execute(() -> {
            if (allow) {
                GateServer.approve(player);
            } else {
                GateServer.deny(player);
            }
        });
    }

    private static void hideActions() {
        for (int i = 0; i < allowButtons.size(); i++) {
            hide(allowButtons.get(i));
            hide(denyButtons.get(i));
        }
    }

    private static void hide(AbstractWidget widget) {
        widget.visible = false;
        widget.active = false;
    }

    private static boolean isHosting() {
        return P2PC.manager() != null && P2PC.manager().getStatus() == SculkStatues.HOST;
    }

    private static List<ServerPlayer> pendingPlayers() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? List.of() : GateServer.pendingPlayers(server);
    }

    private static SocialInteractionsPlayerList findList(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof SocialInteractionsPlayerList list) {
                return list;
            }
        }
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addChild(Screen screen, GuiEventListener widget) {
        try {
            ((List) screen.children()).add(widget);
        } catch (UnsupportedOperationException ignored) {
            // 列表不可变时放弃挂控件（正常界面不会走到这里）。
        }
    }
}
