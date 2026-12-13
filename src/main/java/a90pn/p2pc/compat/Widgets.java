package a90pn.p2pc.compat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * 取一个界面上已经加进去的控件列表，或者往里加控件。
 *
 * <p>Fabric 的 {@code Screens.getButtons(Screen)} 从 26.3 起不可用，Forge/NeoForge 也没有该 API；
 * 因此除「Fabric 且旧版本」外，统一走原版 {@code Screen#children()}（它返回的就是界面的子元素列表本身，
 * 直接 add 即可生效）。</p>
 */
public final class Widgets {
    private Widgets() {}

    /** 返回界面上的所有控件（保持添加顺序）。 */
    public static List<AbstractWidget> buttons(Screen screen) {
        //? if fabric {
        //? if <26.3 {
        return net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen);
        //?} else {
        /*return collect(screen);
        *///?}
        //?} else {
        /*return collect(screen);
        *///?}
    }

    /** 把一个控件加到界面上（绕开 {@code Screen#addRenderableWidget} 的 protected 访问）。 */
    public static void add(Screen screen, AbstractWidget widget) {
        //? if fabric {
        //? if <26.3 {
        net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(widget);
        //?} else {
        /*addToChildren(screen, widget);
        *///?}
        //?} else {
        /*addToChildren(screen, widget);
        *///?}
    }

    private static void addToChildren(Screen screen, AbstractWidget widget) {
        List<?> children = screen.children();
        @SuppressWarnings("unchecked")
        List<Object> raw = (List<Object>) children;
        raw.add(widget);
    }

    /** 从原版 children() 里收集控件。 */
    private static List<AbstractWidget> collect(Screen screen) {
        List<AbstractWidget> result = new ArrayList<>();
        for (Object child : screen.children()) {
            if (child instanceof AbstractWidget widget) {
                result.add(widget);
            }
        }
        return result;
    }
}
