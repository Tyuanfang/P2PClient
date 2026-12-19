package a90pn.p2pc.client.ui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * 顶替原版「对局域网开放」按钮的占位按钮：只用来标记，行为由构造时传入。
 */
public class LanShareButton extends Button {
    public LanShareButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    /** 房间开/停后同一个暂停界面会被复用，文案跟着当前隧道状态走，避免停在「管理房间」。 */
    private Component currentLabel() {
        a90pn.p2pc.Sculk.SculkManager manager = a90pn.p2pc.P2PC.manager();
        boolean hosting = manager != null && manager.getStatus() == a90pn.p2pc.Sculk.SculkStatues.HOST;
        return hosting ? a90pn.p2pc.client.Lang.c("p2pc.button.manage_room") : a90pn.p2pc.client.Lang.c("p2pc.button.share_to_lan");
    }

    // 1.21.11 起 AbstractButton.renderWidget 为 final，子类只能实现 renderContents（26.3 改名 extractContents）；
    // 手绘原版按钮底图并居中文字，与其他原版按钮保持一致。
    //? if <1.21.11 {
    /*@Override
    protected void renderWidget(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 同一个暂停界面会被复用（开房→停房），文案要跟着当前隧道状态走。
        Component label = this.currentLabel();
        if (!label.equals(this.getMessage())) {
            this.setMessage(label);
        }
        super.renderWidget(guiGraphics, mouseX, mouseY, partialTick);
    }
    *///?} else {
    //? if <26.3 {
    @Override
    protected void renderContents(
            net.minecraft.client.gui.GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        this.renderDefaultSprite(guiGraphics);
        a90pn.p2pc.compat.Gfx.centeredText(
                guiGraphics,
                net.minecraft.client.Minecraft.getInstance().font,
                this.currentLabel(),
                this.getX() + this.getWidth() / 2,
                this.getY() + (this.getHeight() - 8) / 2,
                0xFFFFFF);
    }
    //?} else {
    /*@Override
    protected void extractContents(
            net.minecraft.client.gui.GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        this.extractDefaultSprite(guiGraphics);
        a90pn.p2pc.compat.Gfx.centeredText(
                guiGraphics,
                net.minecraft.client.Minecraft.getInstance().font,
                this.currentLabel(),
                this.getX() + this.getWidth() / 2,
                this.getY() + (this.getHeight() - 8) / 2,
                0xFFFFFF);
    }
    *///?}
    //?}
}
