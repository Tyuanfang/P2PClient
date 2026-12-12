package a90pn.p2pc.mixin;

import a90pn.p2pc.client.NetworkStatusHud;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;

//? if forge && <1.21.1 {
/*import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Forge 1.21 没有 GUI 覆盖层注册入口（{@code AddGuiOverlayLayersEvent} 从 1.21.1 才有），
 * 这里改为在 {@link Gui} 渲染末尾补画一次右上角状态图标。
 *
 * <p>注入体只在 {@code forge} 且低于 1.21.1 的节点生成；其它组合保留空 Mixin，
 * 这样 {@code p2pc.mixins.json} 可以在所有节点写同一个类名。</p>
 */
@Mixin(Gui.class)
public class GuiHudMixin {
//? if forge && <1.21.1 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void p2pc$drawStatusIcons(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo callback) {
        NetworkStatusHud.INSTANCE.render(graphics);
    }
*///?}
}
