package a90pn.p2pc.mixin;

import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21 {
/*import a90pn.p2pc.client.GateHostPanel;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/**
 * 1.20.1 的 AbstractSelectionList 没有 visible 开关（1.21 才加入），审核页打开时
 * 只能在这里跳过社交玩家列表的绘制与点击；带条件编译，旧版本不会生成任何注入器。
 */
@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListMixin {
    //? if <1.21 {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void p2pc$hideDuringReview(
            net.minecraft.client.gui.GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo callback) {
        if ((Object) this instanceof SocialInteractionsPlayerList && GateHostPanel.isReviewOpen()) {
            callback.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void p2pc$blockClicksDuringReview(
            double mouseX,
            double mouseY,
            int button,
            CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof SocialInteractionsPlayerList && GateHostPanel.isReviewOpen()) {
            callback.setReturnValue(true);
        }
    }
    *///?}
}
