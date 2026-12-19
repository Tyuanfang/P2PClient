package a90pn.p2pc.client.ui;

import a90pn.p2pc.client.Lang;
import a90pn.p2pc.compat.BaseScreen;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.compat.ScreenSwap;
import a90pn.p2pc.compat.Time;
import a90pn.p2pc.net.GateClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 加入验证：等待房主审核时的独立屏幕，可以取消（取消即断开连接）。 */
public final class ApprovalWaitScreen extends BaseScreen {
    private static final Component TITLE = Lang.c("p2pc.gate.waiting");
    private static final Component HINT = Lang.c("p2pc.gate.waiting_hint");

    /** 被拒绝/队列满时临时显示的原因。 */
    private static volatile String reason = "";

    private final Screen parent;
    private final long startedAt = Time.millis();
    private Component statusText = HINT;

    public ApprovalWaitScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    /** 记录一条原因，供被踢出前短暂显示。 */
    public static void showReason(String text) {
        reason = text == null ? "" : text;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(Lang.c("gui.cancel"), button -> GateClient.cancel())
                .bounds(this.width / 2 - 100, this.height / 2 + 34, 200, 20)
                .build());
        if (!reason.isEmpty()) {
            this.statusText = Component.literal(reason);
        }
    }

    /** 房主点了允许：回到游戏画面。 */
    public void onApproved() {
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            ScreenSwap.to(minecraft, null);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!reason.isEmpty() && !this.statusText.getString().equals(reason)) {
            this.statusText = Component.literal(reason);
        }
    }

    @Override
    protected void drawContents(Object guiGraphics, int mouseX, int mouseY, float partialTick) {
        long elapsed = Time.millis() - this.startedAt;
        String dots = ".".repeat((int) ((elapsed / 400L) % 4));
        Gfx.centeredText(guiGraphics, this.font, TITLE, this.width / 2, this.height / 2 - 34, 0xFFFFFF);
        Gfx.centeredText(guiGraphics, this.font, Component.literal(dots), this.width / 2, this.height / 2 - 18, 0x9A9A9A);
        Gfx.centeredText(guiGraphics, this.font, this.statusText, this.width / 2, this.height / 2 + 4, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        // Esc 等同于取消排队。
        GateClient.cancel();
    }
}
