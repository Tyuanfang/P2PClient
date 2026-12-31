package a90pn.p2pc.compat;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 跨版本界面基类。
 *
 * <p>26.3 把 {@code Screen.render(GuiGraphics, int, int, float)} 换成了
 * {@code extractRenderState(GuiGraphicsExtractor, int, int, float)}，子类只实现
 * {@link #drawContents(Object, int, int, float)} 即可；绘制对象按 {@code Object} 传递，配合
 * {@link Gfx} / {@link Textures} / {@link Render} 使用。
 */
public abstract class BaseScreen extends Screen {
    protected BaseScreen(Component title) {
        super(title);
    }

    //? if <26.3 {
    @Override
    public void render(
            net.minecraft.client.gui.GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        //? if <1.21 {
        /*// 1.20.1 的 Screen.render 不会自己铺背景，这里补上原版那层压暗渐变。
        this.renderBackground(graphics);
        *///?}
        super.render(graphics, mouseX, mouseY, partialTick);
        this.drawContents(graphics, mouseX, mouseY, partialTick);
    }
    //?} else {
    /*@Override
    public void extractRenderState(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.drawContents(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    /** 在原版背景与控件之后绘制本界面的内容。 */
    protected abstract void drawContents(Object graphics, int mouseX, int mouseY, float partialTick);

    //? if <1.21.11 {
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        this.releaseButtonFocus();
        return handled;
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        this.releaseButtonFocus();
        return handled;
    }
    *///?}

    /**
     * 原版点过按钮后会把按钮设为键盘焦点，鼠标移开后按钮仍按「悬停或聚焦」高亮。
     * 点完立即释放按钮焦点（输入框等控件不受影响），按钮就只随鼠标悬停高亮。
     */
    private void releaseButtonFocus() {
        if (this.getFocused() instanceof net.minecraft.client.gui.components.AbstractButton) {
            this.setFocused(null);
        }
    }
}
