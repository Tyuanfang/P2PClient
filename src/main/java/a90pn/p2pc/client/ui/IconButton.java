package a90pn.p2pc.client.ui;

import a90pn.p2pc.compat.Textures;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * 20×20 的三态图标按钮：自己负责接收点击，绘制可以交给面板手动调用 {@link #draw}。
 *
 * <p>用在挂在 PlayerEntry.children 上（原版不会遍历 children 渲染），
 * 或者只加进 Screen.children 而不进 renderables 的手动绘制控件。</p>
 */
public class IconButton extends Button {
    private static final int SIZE = 20;

    private final Object textureIdle;
    private final Object textureHover;
    private final Object textureDisabled;

    public IconButton(
            int x,
            int y,
            Component message,
            Component tooltip,
            OnPress onPress,
            Object textureIdle,
            Object textureHover,
            Object textureDisabled) {
        super(x, y, SIZE, SIZE, message, onPress, DEFAULT_NARRATION);
        this.textureIdle = textureIdle;
        this.textureHover = textureHover;
        this.textureDisabled = textureDisabled;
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

    /** 由面板手动绘制：按鼠标位置切换悬停态。 */
    public void draw(Object graphics, int mouseX, int mouseY) {
        boolean hovered = mouseX >= this.getX() && mouseX < this.getX() + SIZE
                && mouseY >= this.getY() && mouseY < this.getY() + SIZE;
        Object texture;
        if (!this.active) {
            texture = this.textureDisabled;
        } else if (hovered) {
            texture = this.textureHover;
        } else {
            texture = this.textureIdle;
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
            texture = this.textureDisabled;
        } else if (this.isHoveredOrFocused()) {
            texture = this.textureHover;
        } else {
            texture = this.textureIdle;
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
