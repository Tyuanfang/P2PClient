package a90pn.p2pc.client.ui;

import a90pn.p2pc.compat.Textures;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * 标题界面的「加入世界」按钮：用 20×20 贴图绘制，按状态切换三态。
 * 贴图含外框和末影珍珠图标，尺寸固定以保持像素清晰并与原版按钮行对齐。
 */
public class PearlButton extends Button {
    private static final int SIZE = 20;
    private static final Object TEXTURE_IDLE =
            Textures.of("p2pc", "textures/gui/p2pc_button.png");
    private static final Object TEXTURE_HOVER =
            Textures.of("p2pc", "textures/gui/p2pc_button_highlighted.png");
    private static final Object TEXTURE_DISABLED =
            Textures.of("p2pc", "textures/gui/p2pc_button_disabled.png");

    public PearlButton(int x, int y, Component message, Component tooltip, OnPress onPress) {
        super(x, y, SIZE, SIZE, message, onPress, DEFAULT_NARRATION);
        this.setTooltip(Tooltip.create(tooltip));
    }

    //? if <1.21.11 {
    @Override
    protected void renderWidget(
            net.minecraft.client.gui.GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        this.drawIcon(guiGraphics);
    }
    //?} else {
    /*//? if <26.3 {
    @Override
    protected void renderContents(
            net.minecraft.client.gui.GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        this.drawIcon(guiGraphics);
    }
    //?} else {
    /^@Override
    protected void extractContents(
            net.minecraft.client.gui.GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        this.drawIcon(guiGraphics);
    }
    ^///?}
    *///?}

    private void drawIcon(Object graphics) {
        Object texture;
        if (!this.active) {
            texture = TEXTURE_DISABLED;
        } else if (this.isHoveredOrFocused()) {
            texture = TEXTURE_HOVER;
        } else {
            texture = TEXTURE_IDLE;
        }
        //? if <1.21.11 {
        Textures.blit(
                graphics,
                texture,
                this.getX(),
                this.getY(),
                SIZE,
                SIZE,
                0.0F,
                0.0F,
                SIZE,
                SIZE,
                SIZE,
                SIZE);
        //?} else {
        /*Textures.blit(
                graphics,
                texture,
                this.getX(),
                this.getY(),
                SIZE,
                SIZE,
                0.0F,
                0.0F,
                SIZE,
                SIZE,
                SIZE,
                SIZE,
                net.minecraft.util.ARGB.white(this.getAlpha()));
        *///?}
    }
}
