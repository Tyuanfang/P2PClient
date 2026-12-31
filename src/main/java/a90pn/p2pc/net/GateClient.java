package a90pn.p2pc.net;

import a90pn.p2pc.client.Lang;
import a90pn.p2pc.client.ui.ApprovalWaitScreen;
import a90pn.p2pc.compat.ScreenSwap;
import net.minecraft.client.Minecraft;

/** 客户端侧：把房主的审核结果翻译成界面与连接动作。 */
public final class GateClient {
    private GateClient() {
    }

    /** 当前是否在等房主审核。 */
    private static boolean pending;
    /** 我们自己弹出的等待屏，避免依赖 Minecraft.screen（26.3 已移除该字段）。 */
    private static ApprovalWaitScreen waitScreen;

    public static boolean pending() {
        return pending;
    }

    /** 进入服务器时重置状态。 */
    public static void onJoinedServer() {
        pending = false;
    }

    /** 断开（无论是主动还是被踢）时清理。 */
    public static void onDisconnected() {
        pending = false;
        waitScreen = null;
    }

    /** 房主端：有新人进入待审核队列时，在右上角（HUD）挂一条提示。 */
    public static void notifyHostRequest(String name) {
        a90pn.p2pc.client.NetworkStatusHud.notify(Lang.s("p2pc.gate.pending", name));
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> a90pn.p2pc.compat.Toast.show(
                Lang.c("p2pc.host.label.gate"), Lang.c("p2pc.gate.toast", name)));
    }

    /** 收到房主端消息。 */
    public static void onHostMessage(String body) {
        if (GateProtocol.version(body) != GateProtocol.VERSION) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        String action = GateProtocol.action(body);
        if (GateProtocol.S2C_HELLO.equals(action)) {
            pending = true;
            if (waitScreen == null) {
                waitScreen = new ApprovalWaitScreen(null);
                ScreenSwap.to(client, waitScreen);
            }
            // 回一个握手，房主据此确认对端也是 P2PC。
            GateNet.sendToServer(GateProtocol.pack(GateProtocol.C2S_JOIN, String.valueOf(GateProtocol.VERSION)));
            return;
        }
        if (GateProtocol.S2C_ACCEPT.equals(action)) {
            pending = false;
            ApprovalWaitScreen screen = waitScreen;
            waitScreen = null;
            if (screen != null) {
                screen.onApproved();
            }
            return;
        }
        if (GateProtocol.S2C_DENY.equals(action)) {
            leaveServer(Lang.s("p2pc.gate.denied"));
            return;
        }
        if (GateProtocol.S2C_BUSY.equals(action)) {
            leaveServer(Lang.s("p2pc.gate.busy"));
        }
    }

    /** 主动取消排队：通知房主再退出。 */
    public static void cancel() {
        pending = false;
        GateNet.sendToServer(GateProtocol.pack(GateProtocol.C2S_CANCEL));
        Minecraft client = Minecraft.getInstance();
        leave(client, Lang.s("p2pc.gate.cancelled"));
    }

    /** 退出当前世界；1.21.11 起无参 disconnect 被换成带原因的 disconnectFromWorld。 */
    private static void leave(Minecraft client, String reason) {
        //? if <1.21 {
        /*client.clearLevel(new net.minecraft.client.gui.screens.TitleScreen());
        *///?} else if <1.21.11 {
        client.disconnect();
        //?} else {
        /*client.disconnectFromWorld(net.minecraft.network.chat.Component.literal(reason));
        *///?}
    }

    private static void leaveServer(String reason) {
        pending = false;
        Minecraft client = Minecraft.getInstance();
        ApprovalWaitScreen.showReason(reason);
        leave(client, reason);
    }
}
