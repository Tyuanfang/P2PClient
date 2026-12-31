package a90pn.p2pc.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;

//? if <1.21 {
/*import a90pn.p2pc.compat.BaseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

//? if forge && <1.21.1 {

/*import a90pn.p2pc.client.NetworkStatusHud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21 {
import net.minecraft.client.DeltaTracker;
//?}
*///?}
//? if neoforge && <1.21 {
/*// NeoForge 1.20.1（47.x）与 Forge 47 共用 Gui.render 签名。
import a90pn.p2pc.client.NetworkStatusHud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Forge 1.21 没有 GUI 覆盖层注册入口（{@code AddGuiOverlayLayersEvent} 从 1.21.1 才有），
 * 以及 Forge / NeoForge 1.20.1 还没有这套事件：改为在 {@link Gui} 渲染末尾补画一次右上角状态图标。
 *
 * <p>注入体只在低于 1.21.1 的 Forge 系节点生成；其它组合保留空 Mixin，
 * 这样 {@code p2pc.mixins.json} 可以在所有节点写同一个类名。</p>
 */
@Mixin(Gui.class)
public class GuiHudMixin {
//? if <1.21 {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void p2pc$hideHudOnOwnScreens(GuiGraphics graphics, float partialTick, CallbackInfo callback) {
        if (Minecraft.getInstance().screen instanceof BaseScreen) {
            callback.cancel();
        }
    }
*///?}
//? if forge && <1.21.1 {

/*//? if <1.21 {
    /^@Inject(method = "render", at = @At("TAIL"))
    private void p2pc$drawStatusIcons(GuiGraphics graphics, float partialTick, CallbackInfo callback) {
        NetworkStatusHud.INSTANCE.render(graphics);
    }
^///?} else {
    @Inject(method = "render", at = @At("TAIL"))
    private void p2pc$drawStatusIcons(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo callback) {
        NetworkStatusHud.INSTANCE.render(graphics);
    }
    //?}
*///?}
//? if neoforge && <1.21 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void p2pc$drawStatusIcons(GuiGraphics graphics, float partialTick, CallbackInfo callback) {
        NetworkStatusHud.INSTANCE.render(graphics);
    }
*///?}
}
