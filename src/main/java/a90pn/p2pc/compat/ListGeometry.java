package a90pn.p2pc.compat;

import a90pn.p2pc.mixin.SocialInteractionsScreenAccessor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
//? if <1.21 {
/*import a90pn.p2pc.mixin.AbstractSelectionListAccessor;
*///?}

/**
 * 社交界面玩家列表的几何信息。
 * 1.20.1 的列表没有 getX / getY / getWidth / getHeight，只能通过访问器读原版字段；
 * 1.21 起这些 getter 由 AbstractSelectionList 公开。
 */
public final class ListGeometry {
    private ListGeometry() {
    }

    /**
     * 找社交界面的玩家列表。1.20.1 的列表由 Screen.render 直接绘制，不在 Screen.children()
     * 里（1.21 起才 addRenderableWidget 进去），所以统一走 SocialInteractionsScreen 的字段访问器。
     */
    public static SocialInteractionsPlayerList find(Screen screen) {
        if (screen instanceof SocialInteractionsScreenAccessor accessor) {
            return accessor.p2pc$playerList();
        }
        return null;
    }

    public static int x(SocialInteractionsPlayerList list) {
        //? if <1.21 {
        /*return ((AbstractSelectionListAccessor) list).p2pc$listX();
        *///?} else {
        return list.getX();
        //?}
    }

    public static int y(SocialInteractionsPlayerList list) {
        //? if <1.21 {
        /*return ((AbstractSelectionListAccessor) list).p2pc$listY();
        *///?} else {
        return list.getY();
        //?}
    }

    public static int width(SocialInteractionsPlayerList list) {
        //? if <1.21 {
        /*return ((AbstractSelectionListAccessor) list).p2pc$listWidth();
        *///?} else {
        return list.getWidth();
        //?}
    }

    public static int height(SocialInteractionsPlayerList list) {
        //? if <1.21 {
        /*return ((AbstractSelectionListAccessor) list).p2pc$listHeight();
        *///?} else {
        return list.getHeight();
        //?}
    }
}
