package a90pn.p2pc.mixin;

import a90pn.p2pc.client.GateHostPanel;
import a90pn.p2pc.client.SocialKickPanel;
import a90pn.p2pc.client.SocialScreenBadge;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 社交界面注入：界面绘制结束后追加 P2PC 列表行。
 * 26.3 起绘制入口由 {@code render} 改为 {@code extractRenderState}；方法名统一用官方名
 * （Fabric 由 Loom 重映射，Forge 1.20.2+ 与 NeoForge 运行时均为官方名）。
 */
@Mixin(SocialInteractionsScreen.class)
public abstract class SocialInteractionsScreenMixin {
    /** GLFW_KEY_P = 80（不直接引 LWJGL，26.3 编译类路径里没有 glfw）。 */
    private static final int P2PC_KEY_P = 80;

    //? if <26.3 {
    @Inject(method = "render", at = @At("TAIL"))
    private void p2pc$drawRows(
            net.minecraft.client.gui.GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo callback) {
        net.minecraft.client.gui.screens.Screen screen =
                (net.minecraft.client.gui.screens.Screen) (Object) this;
        GateHostPanel.draw(graphics, screen, mouseX, mouseY);
        if (!GateHostPanel.isReviewOpen()) {
            SocialScreenBadge.draw(graphics, screen);
            SocialKickPanel.draw(graphics, screen, mouseX, mouseY);
        }
    }
    //?} else {
    /*@Inject(method = "extractRenderState", at = @At("TAIL"))
    private void p2pc$drawRows(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo callback) {
        net.minecraft.client.gui.screens.Screen screen =
                (net.minecraft.client.gui.screens.Screen) (Object) this;
        GateHostPanel.draw(graphics, screen, mouseX, mouseY);
        if (!GateHostPanel.isReviewOpen()) {
            SocialScreenBadge.draw(graphics, screen);
            SocialKickPanel.draw(graphics, screen, mouseX, mouseY);
        }
    }
    *///?}

    // 审核页打开时列表是隐藏的，但原版 render 仍会画「没有隐藏/屏蔽任何玩家」的空列表提示，
    // 和我们的「暂无待审核的玩家」叠在一起，这里在审核页打开时跳过原版的空提示文字。
    //? if <26.3 {
    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void p2pc$hideEmptyText(
            net.minecraft.client.gui.GuiGraphics graphics,
            net.minecraft.client.gui.Font font,
            net.minecraft.network.chat.Component text,
            int x, int y, int color) {
        if (!GateHostPanel.isReviewOpen()) {
            graphics.drawCenteredString(font, text, x, y, color);
        }
    }
    //?} else {
    /*@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void p2pc$hideEmptyText(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.client.gui.Font font,
            net.minecraft.network.chat.Component text,
            int x, int y, int color) {
        if (!GateHostPanel.isReviewOpen()) {
            graphics.centeredText(font, text, x, y, color);
        }
    }
    *///?}

    /** 有待审核玩家时按 P 直接切到审核页（搜索框聚焦时让给输入）。 */
    //? if <1.21.11 {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void p2pc$reviewHotkey(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> callback) {
        if (keyCode == P2PC_KEY_P
                && GateHostPanel.tryOpenReview((net.minecraft.client.gui.screens.Screen) (Object) this)) {
            callback.setReturnValue(true);
        }
    }
    //?} else {
    /*@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void p2pc$reviewHotkey(net.minecraft.client.input.KeyEvent keyEvent, CallbackInfoReturnable<Boolean> callback) {
        if (keyEvent.key() == P2PC_KEY_P
                && GateHostPanel.tryOpenReview((net.minecraft.client.gui.screens.Screen) (Object) this)) {
            callback.setReturnValue(true);
        }
    }
    *///?}

    /** 界面初始化完成后挂上审批按钮（默认隐藏，队列非空时才显示）。 */
    @Inject(method = "init", at = @At("TAIL"))
    private void p2pc$attachGate(CallbackInfo callback) {
        GateHostPanel.attach((net.minecraft.client.gui.screens.Screen) (Object) this);
    }

    /**
     * 窗口大小变化、或从子界面（如原版「使用 Microsoft 账户管理」的确认链接屏）返回时，
     * Screen 只调 repositionElements() 不重新 init()，原版会把三个标签重新排成三列；
     * 在它之后重新排回四列、同步审核标签的位置。
     */
    //? if >=1.21 {
    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void p2pc$relayout(CallbackInfo callback) {
        GateHostPanel.relayout((net.minecraft.client.gui.screens.Screen) (Object) this);
    }
    //?}
}
