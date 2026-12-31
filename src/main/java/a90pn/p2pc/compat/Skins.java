package a90pn.p2pc.compat;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;

import java.util.function.Supplier;

/**
 * 跨版本玩家皮肤工具：取皮肤提供者并画面部头像。
 *
 * <p>1.21.11 起 PlayerSkin 挪到 net.minecraft.world.entity.player.PlayerSkin，SkinManager 的
 * lookupInsecure 换成 createLookup(profile, true)；26.3 又把 PlayerFaceRenderer 改名为
 * PlayerFaceExtractor。这里统一用 Object 传递，版本相关的类型名只留在本文件。</p>
 */
public final class Skins {
    private Skins() {}

    /** 取一个会缓存的皮肤提供者（同原版 PlayerEntry 的 skinGetter）。 */
    public static Object lookup(GameProfile profile) {
        //? if <1.21 {
        /*return Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(profile);
        *///?} else if <1.21.11 {
        return Minecraft.getInstance().getSkinManager().lookupInsecure(profile);
        //?} else {
        /*return Minecraft.getInstance().getSkinManager().createLookup(profile, true);
        *///?}
    }

    /** 从 {@link #lookup} 的结果取当前皮肤（可能要先等加载，原版也是这么用的）。 */
    public static Object skin(Object lookup) {
        if (lookup == null) {
            return null;
        }
        //? if <1.21 {
        /*return lookup;
        *///?} else {
        return ((Supplier<?>) lookup).get();
        //?}
    }

    /** 画一张 size×size 的玩家头像。 */
    public static void drawFace(Object graphics, Object skin, int x, int y, int size) {
        if (skin == null) {
            return;
        }
        //? if <1.21 {
        /*net.minecraft.client.gui.components.PlayerFaceRenderer.draw(
                (net.minecraft.client.gui.GuiGraphics) graphics,
                (net.minecraft.resources.ResourceLocation) skin,
                x, y, size);
        *///?} else if <1.21.11 {
        net.minecraft.client.gui.components.PlayerFaceRenderer.draw(
                (net.minecraft.client.gui.GuiGraphics) graphics,
                (net.minecraft.client.resources.PlayerSkin) skin,
                x, y, size);
        //?} else if <26.3 {
        /*net.minecraft.client.gui.components.PlayerFaceRenderer.draw(
                (net.minecraft.client.gui.GuiGraphics) graphics,
                (net.minecraft.world.entity.player.PlayerSkin) skin,
                x, y, size);
        *///?} else {
        /*net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(
                (net.minecraft.client.gui.GuiGraphicsExtractor) graphics,
                (net.minecraft.world.entity.player.PlayerSkin) skin,
                x, y, size);
        *///?}
    }
}
