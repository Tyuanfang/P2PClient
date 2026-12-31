package a90pn.p2pc.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/**
 * 跨版本的右上角系统提示（Toast）。
 *
 * <p>1.21.1 用 {@code Minecraft#getToasts()}，1.21.11 改为 {@code getToastManager()}，
 * 26.3 起改走 {@code Minecraft.gui.toastManager()}。</p>
 */
public final class Toast {
    /** 自己的提示 id：同一个 id 的提示会互相合并更新，不会刷屏。 */
    //? if <1.21 {
    /*private static final SystemToast.SystemToastIds P2PC_NOTICE = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
    *///?} else {
    private static final SystemToast.SystemToastId P2PC_NOTICE = new SystemToast.SystemToastId(5000L);
    //?}

    private Toast() {
    }

    public static void show(Component title, Component message) {
        Minecraft minecraft = Minecraft.getInstance();
        //? if <1.21.11 {
        SystemToast.add(minecraft.getToasts(), P2PC_NOTICE, title, message);
        //?} else {
        /*//? if <26.3 {
        SystemToast.add(minecraft.getToastManager(), P2PC_NOTICE, title, message);
        //?} else {
        /^SystemToast.add(minecraft.gui.toastManager(), P2PC_NOTICE, title, message);
        ^///?}
        *///?}
    }
}
