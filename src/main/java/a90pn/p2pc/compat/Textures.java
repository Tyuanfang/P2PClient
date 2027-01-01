package a90pn.p2pc.compat;

import net.minecraft.client.Minecraft;

/**
 * 跨版本贴图工具。
 *
 * <p>1.21.11 把 {@code ResourceLocation} 整体改名为 {@code Identifier}（工厂方法同名）；
 * 26.3 又把绘制入口换成 {@code GuiGraphicsExtractor}。贴图 id 统一以 {@code Object} 传递，
 * 版本相关类型名只出现在本文件里。
 */
public final class Textures {
    private Textures() {}

    /** 解析 {@code namespace:path} 形式的贴图 id。 */
    public static Object parse(String path) {
        //? if <1.21 {
        /*return new net.minecraft.resources.ResourceLocation(path);
        *///?} else if <1.21.11 {
        return net.minecraft.resources.ResourceLocation.parse(path);
        //?} else {
        /*return net.minecraft.resources.Identifier.parse(path);
        *///?}
    }

    /** 用命名空间 + 路径拼一个贴图 id。 */
    public static Object of(String namespace, String path) {
        //? if <1.21 {
        /*return new net.minecraft.resources.ResourceLocation(namespace, path);
        *///?} else if <1.21.11 {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, path);
        *///?}
    }

    /** 贴图是否真的存在于资源包中。 */
    public static boolean exists(Object texture) {
        //? if <1.21.11 {
        return Minecraft.getInstance()
                .getResourceManager()
                .getResource((net.minecraft.resources.ResourceLocation) texture)
                .isPresent();
        //?} else {
        /*return Minecraft.getInstance()
                .getResourceManager()
                .getResource((net.minecraft.resources.Identifier) texture)
                .isPresent();
        *///?}
    }

    /**
     * 指定源区域与总尺寸绘制贴图；{@code graphics} 可为 1.21.x 的 {@code GuiGraphics}
     * 或 26.3 的 {@code GuiGraphicsExtractor}，内部按版本强转。
     */
    public static void blit(
            Object graphics,
            Object texture,
            int x,
            int y,
            int width,
            int height,
            float u,
            float v,
            int uWidth,
            int vHeight,
            int textureWidth,
            int textureHeight) {
        //? if <1.21.11 {
        ((net.minecraft.client.gui.GuiGraphics) graphics)
                .blit(
                        (net.minecraft.resources.ResourceLocation) texture,
                        x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight);
        //?} else {
        /*//? if <26.3 {
        ((net.minecraft.client.gui.GuiGraphics) graphics)
                .blit(
                        net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                        (net.minecraft.resources.Identifier) texture,
                        x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight);
        //?} else {
        /^((net.minecraft.client.gui.GuiGraphicsExtractor) graphics)
                .blit(
                        net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                        (net.minecraft.resources.Identifier) texture,
                        x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight);
        ^///?}
        *///?}
    }

    /**
     * 带 ARGB 颜色（透明度）的贴图绘制。1.21.11 起原版界面用 {@code AbstractWidget#setAlpha}
     * 做渐显，绘制时把 {@code ARGB.white(alpha)} 的颜色传给 blit；自定义绘制要跟上这个透明度。
     * 更早的版本没有这种渐显，忽略 {@code color}。
     */
    public static void blit(
            Object graphics,
            Object texture,
            int x,
            int y,
            int width,
            int height,
            float u,
            float v,
            int uWidth,
            int vHeight,
            int textureWidth,
            int textureHeight,
            int color) {
        //? if <1.21.11 {
        blit(graphics, texture, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight);
        //?} else {
        /*//? if <26.3 {
        ((net.minecraft.client.gui.GuiGraphics) graphics)
                .blit(
                        net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                        (net.minecraft.resources.Identifier) texture,
                        x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight, color);
        //?} else {
        /^((net.minecraft.client.gui.GuiGraphicsExtractor) graphics)
                .blit(
                        net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                        (net.minecraft.resources.Identifier) texture,
                        x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight, color);
        ^///?}
        *///?}
    }
}
