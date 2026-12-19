package a90pn.p2pc.client.ui;

import a90pn.p2pc.compat.Textures;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * 社交界面玩家行里的「踢出」按钮（20×20，三态叉叉贴图）。
 * 按钮挂在 PlayerEntry 的 children 上负责接收点击，绘制由 SocialKickPanel 手动画。
 */
public class KickButton extends Button {
    private static final int SIZE = 20;
    private static final Object TEXTURE_IDLE =
            Textures.of("p2pc", "textures/gui/no_button.png");
    private static final Object TEXTURE_HOVER =
            Textures.of("p2pc", "textures/gui/no_button_highlighted.png");
    private static final Object TEXTURE_DISABLED =
            Textures.of("p2pc", "textures/gui/no_button_disabled.png");

    public KickButton(int x, int y, Component message, Component tooltip, OnPress onPress) {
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

    /** 由 SocialKickPanel 手动绘制：按鼠标位置切换悬停态。 */
    public void draw(Object graphics, int mouseX, int mouseY) {
        boolean hovered = mouseX >= this.getX() && mouseX < this.getX() + SIZE
                && mouseY >= this.getY() && mouseY < this.getY() + SIZE;
        Object texture;
        if (!this.active) {
            texture = TEXTURE_DISABLED;
        } else if (hovered) {
            texture = TEXTURE_HOVER;
        } else {
            texture = TEXTURE_IDLE;
        }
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
    }

    private void drawIcon(Object graphics) {
        Object texture;
        if (!this.active) {
            texture = TEXTURE_DISABLED;
        } else if (this.isHoveredOrFocused()) {
            texture = TEXTURE_HOVER;
        } else {
            texture = TEXTURE_IDLE;
        }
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
    }
}
