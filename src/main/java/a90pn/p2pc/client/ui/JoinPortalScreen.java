package a90pn.p2pc.client.ui;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.MassageKind;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.client.HostSettings;
import a90pn.p2pc.client.Lang;
import a90pn.p2pc.client.UiText;
import a90pn.p2pc.compat.*;
import a90pn.p2pc.ffi.JoinConfig;
import a90pn.p2pc.ffi.JoinOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;


public class JoinPortalScreen extends BaseScreen {
    public static final int LOCAL_PORT = 25565;

    private static final int COLS = 4;
    private static final int ROWS = 5;
    private static final int[] FRAME = {16, 17, 18, 19, 15, 11, 7, 3, 2, 1, 0, 4, 8, 12};
    private static final long BLOCK_START_MS = 380L;
    private static final long BLOCK_STEP_MS = 150L;
    private static final long IGNITE_MS = 220L;
    private static final long TIMEOUT_MS = 45_000L;
    private static final long ENTER_DELAY_MS = 700L;

    // 26.3 的物品组件要等进世界（数据包重载）后才绑定，标题界面里 new ItemStack(Items.OBSIDIAN)
    // 会在类初始化时抛 "Components not bound yet"；这里直接画方块贴图，不依赖物品组件。
    private static final Object OBSIDIAN_TEXTURE = Textures.of("minecraft", "textures/block/obsidian.png");

    private final String inviteCode;
    private final Screen parent;
    private final long openedAt = Time.millis();

    /** 本次加入用的管理器；startJoin 中赋值，收尾时可能为 null。 */
    private SculkManager manager;

    private boolean started;
    private boolean connected;
    private boolean failed;
    private boolean entered;
    private boolean igniteSoundPlayed;
    /** 贴图动画是否已开始（sprite sheet 模式下只 restart 一次）。 */
    private boolean spriteBuildStarted;
    private boolean spriteSwirlStarted;
    private long connectedAt;
    private String statusText = Lang.s("p2pc.portal.status.connecting");

    public JoinPortalScreen(String inviteCode, Screen parent) {
        super(Component.empty());
        this.inviteCode = inviteCode;
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(Lang.c("gui.cancel"), button -> this.onClose())
                .bounds(this.width / 2 - 60, this.height - 30, 120, 20)
                .build());
        if (!this.started) {
            this.started = true;
            this.startJoin();
        }
    }

    private void startJoin() {
        SculkManager manager = P2PC.manager();
        if (manager == null) {
            this.abortWithError(Lang.s("p2pc.host.error.not_ready"));
            return;
        }
        this.manager = manager;
        SculkStatues state = manager.getStatus();
        // 正在开房间时不能加入：直接报错，不改动房间。
        if (state == SculkStatues.HOST) {
            this.abortWithError(Lang.s("p2pc.portal.fail.hosting"));
            return;
        }
        // 先复位上一次的加入/错误状态，否则 join 直接返回，只能等超时。
        if (state == SculkStatues.JOIN || state == SculkStatues.ERROR) {
            try {
                manager.close();
            } catch (Throwable ignored) {
                // 复位失败仍继续尝试
            }
        }
        manager.join(
                new JoinOptions(this.inviteCode, (short) LOCAL_PORT, new JoinConfig(100L, 5000L, 1000L)),
                (status, kind, message, reason) -> Minecraft.getInstance()
                        .execute(() -> this.onClientEvent(kind, message, reason)));
    }

    /** 直接跳错误页，不关闭隧道（用于「正在开房间」这类不该动房间的情况）。 */
    private void abortWithError(String message) {
        if (this.failed) {
            return;
        }
        this.failed = true;
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, new JoinErrorScreen(this.parent, message));
        }
    }

    private void onClientEvent(MassageKind kind, String message, String reason) {
        if (this.failed || this.entered) {
            return;
        }
        if (kind == MassageKind.ERROR) {
            this.fail(UiText.detail(message, reason));
            return;
        }
        if (!this.connected && kind == MassageKind.INFO && Lang.s("p2pc.status.connected").equals(message)) {
            this.connected = true;
            this.connectedAt = Time.millis();
            HostSettings.markFirstJoin();
            this.statusText = Lang.s("p2pc.portal.status.ready");
            this.playLocalSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F);
            return;
        }
        if (kind == MassageKind.WARNING && Lang.s("p2pc.status.disconnected").equals(message)) {
            this.fail(Lang.s("p2pc.portal.fail.disconnected"));
            return;
        }
        if (reason != null && !reason.isBlank()) {
            this.statusText = message + "（" + UiText.error(reason) + "）";
        } else if (message != null && !message.isBlank()) {
            this.statusText = message;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.failed || this.entered) {
            return;
        }
        long now = Time.millis();
        if (this.connected) {
            if (now - this.connectedAt >= ENTER_DELAY_MS) {
                this.entered = true;
                this.enterWorld();
            }
            return;
        }
        if (now - this.openedAt >= TIMEOUT_MS) {
            this.fail(Lang.s("p2pc.portal.fail.timeout"));
        }
    }

    private void enterWorld() {
        Minecraft minecraft = this.minecraft;
        if (minecraft == null) {
            return;
        }
        String address = "127.0.0.1:" + LOCAL_PORT;
        // TransferState 必须传 null：非 null 会被原版当作「转移连接」，服务器会回「不接受转移」。
        // parent 用标题界面，断开时不要退回这个过场页。
        //? if <1.21 {
        /*ConnectScreen.startConnecting(
                this.parent,
                minecraft,
                ServerAddress.parseString(address),
                new ServerData(Lang.s("p2pc.world.name"), address, false),
                false);
        *///?} else {
        // TransferState 必须传 null：非 null 会被原版当作「转移连接」，服务器会回「不接受转移」。
        // parent 用标题界面，断开时不要退回这个过场页。
        ConnectScreen.startConnecting(
                this.parent,
                minecraft,
                ServerAddress.parseString(address),
                new ServerData(Lang.s("p2pc.world.name"), address, ServerData.Type.OTHER),
                false,
                null);
        //?}
    }

    private void fail(String message) {
        if (this.failed) {
            return;
        }
        this.failed = true;
        closeTunnelAsync();
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, new JoinErrorScreen(this.parent, message));
        }
    }

    /** 收隧道最多阻塞两秒，放后台线程，避免卡住客户端主线程。 */
    private void closeTunnelAsync() {
        SculkManager current = this.manager;
        if (current == null) {
            return;
        }
        Thread cleanup = new Thread(() -> {
            try {
                current.close();
            } catch (RuntimeException ignored) {
                // 收尾失败不挡界面
            }
        }, "p2pc-join-close");
        cleanup.setDaemon(true);
        cleanup.start();
    }

    @Override
    public void onClose() {
        if (!this.entered && !this.failed) {
            closeTunnelAsync();
        }
        Minecraft minecraft = this.minecraft;
        if (minecraft != null) {
            a90pn.p2pc.compat.ScreenSwap.to(minecraft, this.parent);
        }
    }

    @Override
    protected void drawContents(Object guiGraphics, int mouseX, int mouseY, float partialTick) {
        long now = Time.millis();
        long elapsed = now - this.openedAt;

        float block = Math.min(46.0F, Math.max(20.0F, (this.height - 190.0F) / ROWS));
        float originX = this.width / 2.0F - COLS * block / 2.0F;
        float originY = this.height / 2.0F - ROWS * block / 2.0F + 4.0F;

        Gfx.centeredText(guiGraphics, this.font, Lang.c("p2pc.portal.title"), this.width / 2, 20, 0xFFFFFF);

        float lastBlockAt = BLOCK_START_MS + (FRAME.length - 1) * BLOCK_STEP_MS;
        boolean ignited = elapsed >= lastBlockAt + IGNITE_MS * 0.35F;

        // 有美术资源时走 sprite sheet；缺失则退回程序化绘制。
        if (AnimSheet.PORTAL_BUILD.available()) {
            this.drawPortalSprite(guiGraphics, block, originX, originY);
        } else {
            this.drawPortal(guiGraphics, elapsed, block, originX, originY, ignited);
            if (ignited) {
                this.drawInterior(guiGraphics, elapsed, block, originX, originY);
            }
            if (ignited && !this.igniteSoundPlayed) {
                this.igniteSoundPlayed = true;
                this.playLocalSound(SoundEvents.PORTAL_TRIGGER, 0.7F);
            }
        }
        this.drawStatus(guiGraphics, elapsed, block, originX, originY);
    }

    private void drawPortal(Object guiGraphics, long elapsed, float block, float originX, float originY,
                            boolean ignited) {
        float lastBlockAt = BLOCK_START_MS + (FRAME.length - 1) * BLOCK_STEP_MS;

        for (int i = 0; i < FRAME.length; i++) {
            long t = elapsed - (BLOCK_START_MS + i * BLOCK_STEP_MS);
            if (t < 0) {
                continue;
            }
            int cell = FRAME[i];
            // FRAME 存格子编号（0..COLS*ROWS-1，行优先）：列 = cell % COLS，行 = cell / COLS（整数除法）。
            int column = cell % COLS;
            int row = cell / COLS;
            float x = originX + column * block;
            float y = originY + row * block;

            float appear = Math.min(1.0F, t / 150.0F);
            float drop = (1.0F - easeOutBack(appear)) * block * 0.9F;
            float scale = block / 16.0F * (0.75F + 0.25F * appear);
            float pop = 1.0F + 0.10F * (float) Math.sin(appear * Math.PI);

            Render.push(guiGraphics);
            Render.translate(guiGraphics, x + block / 2.0F, y + block / 2.0F - drop);
            Render.scale(guiGraphics, scale * pop, scale * pop);
            Render.translate(guiGraphics, -8.0F, -8.0F);
            Textures.blit(guiGraphics, OBSIDIAN_TEXTURE, 0, 0, 16, 16, 0.0F, 0.0F, 16, 16, 16, 16);
            Render.pop(guiGraphics);

            // 落地灰尘
            if (t < 360L) {
                float dust = 1.0F - t / 360.0F;
                int alpha = (int) (150 * dust * dust);
                int color = (alpha << 24) | 0x8A8A8A;
                for (int d = 0; d < 4; d++) {
                    float dx = x + block / 2.0F + (d - 1.5F) * block * 0.22F;
                    float dy = y + block - 2 + (d % 2) * 2;
                    Gfx.fill(guiGraphics, (int) dx, (int) dy, (int) dx + 2, (int) dy + 2, color);
                }
            }
        }

        // 点燃闪光
        float sinceIgnite = elapsed - lastBlockAt;
        if (sinceIgnite >= 0 && sinceIgnite < IGNITE_MS * 2) {
            float k = sinceIgnite / (IGNITE_MS * 2);
            int alpha = (int) (200 * (1.0F - k));
            int color = (alpha << 24) | 0xF3E7FF;
            float cx = originX + COLS * block / 2.0F;
            float cy = originY + ROWS * block / 2.0F;
            float radius = block * (1.0F + k * 3.0F);
            int left = Math.max(0, (int) (cx - radius));
            int right = Math.min(this.width, (int) (cx + radius));
            int top = Math.max(0, (int) (cy - radius));
            int bottom = Math.min(this.height - 44, (int) (cy + radius));
            if (right > left && bottom > top) {
                Gfx.fill(guiGraphics, left, top, right, bottom, color);
            }
        }
        if (ignited) {
            // 门框呼吸光
            float pulse = 0.5F + 0.5F * (float) Math.sin(elapsed * 0.004);
            int alpha = (int) (40 + 60 * pulse);
            int color = (alpha << 24) | 0xB06BFF;
            Gfx.hLine(guiGraphics, (int) originX, (int) (originX + COLS * block - 1), (int) (originY - 1), color);
            Gfx.hLine(guiGraphics, (int) originX, (int) (originX + COLS * block - 1),
                    (int) (originY + ROWS * block), color);
            Gfx.vLine(guiGraphics, (int) (originX - 1), (int) originY, (int) (originY + ROWS * block), color);
            Gfx.vLine(guiGraphics, (int) (originX + COLS * block), (int) originY,
                    (int) (originY + ROWS * block), color);
        }
    }

    /** 贴图版传送门：先播 {@link AnimSheet#PORTAL_BUILD}（20 帧逐块搭建），完成后换成 {@link AnimSheet#PORTAL_SWIRL} 循环（原版传送门贴图动画）。 */
    private void drawPortalSprite(Object guiGraphics, float block, float originX, float originY) {
        if (!this.spriteBuildStarted) {
            this.spriteBuildStarted = true;
            AnimSheet.PORTAL_BUILD.restart();
        }
        AnimSheet.PORTAL_BUILD.draw(guiGraphics,
                Math.round(originX), Math.round(originY),
                Math.round(COLS * block), Math.round(ROWS * block));

        if (AnimSheet.PORTAL_BUILD.finished()) {
            if (!this.spriteSwirlStarted) {
                this.spriteSwirlStarted = true;
                AnimSheet.PORTAL_SWIRL.restart();
                this.playLocalSound(SoundEvents.PORTAL_TRIGGER, 0.7F);
            }
            AnimSheet.PORTAL_SWIRL.draw(guiGraphics,
                    Math.round(originX + block), Math.round(originY + block),
                    Math.round(2 * block), Math.round(3 * block));
        }
        this.drawConnectFlash(guiGraphics, block, originX, originY);
    }

    /** 连接成功瞬间的白闪 + 扩散环（贴图动画与程序化绘制两条路径共用）。 */
    private void drawConnectFlash(Object guiGraphics, float block, float originX, float originY) {
        if (!this.connected) {
            return;
        }
        long since = Time.millis() - this.connectedAt;
        if (since >= 500L) {
            return;
        }
        float ix = originX + block;
        float iy = originY + block;
        float iw = 2 * block;
        float ih = 3 * block;
        float k = since / 500.0F;
        int alpha = (int) (170 * (1.0F - k));
        Gfx.fill(guiGraphics, (int) ix, (int) iy, (int) (ix + iw), (int) (iy + ih), (alpha << 24) | 0xFFFFFF);
        float radius = block * (0.5F + k * 2.6F);
        int ring = (int) (140 * (1.0F - k));
        drawRing(guiGraphics, ix + iw / 2.0F, iy + ih / 2.0F, radius, (ring << 24) | 0xA877FF);
    }

    private void drawInterior(Object guiGraphics, long elapsed, float block, float originX, float originY) {
        float ix = originX + block;
        float iy = originY + block;
        float iw = 2 * block;
        float ih = 3 * block;
        float cx = ix + iw / 2.0F;
        float cy = iy + ih / 2.0F;

        float pulse = 0.5F + 0.5F * (float) Math.sin(elapsed * 0.0035);
        int top = withAlpha(0x1E0A33, 0.85F);
        int bottom = withAlpha(0x6F24C9, 0.75F + 0.20F * pulse);
        Gfx.fillGradient(guiGraphics, (int) ix, (int) iy, (int) (ix + iw), (int) (iy + ih), top, bottom);

        // 旋涡手臂
        int arms = 9;
        for (int arm = 0; arm < arms; arm++) {
            float base = elapsed * (this.connected ? 0.0034F : 0.0016F) + arm * (Mth.TWO_PI / arms);
            for (int step = 0; step < 8; step++) {
                float ratio = (step + 1) / 8.0F;
                float radius = ratio * ih * 0.5F;
                float angle = base + ratio * 2.2F;
                float px = cx + Mth.cos(angle) * radius * 0.45F;
                float py = cy + Mth.sin(angle) * radius * 0.85F;
                int alpha = (int) (40 + 150 * ratio);
                int color = (alpha << 24) | 0xE9D6FF;
                int size = ratio > 0.6F ? 3 : 2;
                Gfx.fill(guiGraphics, (int) px, (int) py, (int) px + size, (int) py + size, color);
            }
        }

        // 上升的紫色粒子
        for (int i = 0; i < 18; i++) {
            float offset = ((i * 37) % 100) / 100.0F;
            float speed = 0.0010F + ((i * 13) % 9) * 0.00006F;
            float progress = (elapsed * speed + offset) % 1.0F;
            float px = ix + 3 + ((i * 53) % Math.max(1, (int) iw - 6));
            float py = iy + ih - progress * (ih - 4);
            int alpha = (int) (180 * (1.0F - progress));
            int color = (alpha << 24) | 0xD9A7FF;
            Gfx.fill(guiGraphics, (int) px, (int) py, (int) px + 1, (int) py + 1, color);
        }

        // 连接成功的白闪 + 扩散环（与贴图路径共用）
        this.drawConnectFlash(guiGraphics, block, originX, originY);
    }

    private void drawStatus(Object guiGraphics, long elapsed, float block, float originX, float originY) {
        int textY = (int) (originY + ROWS * block + 14);
        int dots = (int) ((elapsed / 350) % 4);
        String waiting = this.connected ? Lang.s("p2pc.portal.status.connected") : Lang.s("p2pc.portal.status.waiting") + ".".repeat(dots);
        Gfx.centeredText(guiGraphics, this.font, Component.literal(waiting), this.width / 2, textY, 0xFFFFFF);
        if (!this.connected) {
            long seconds = Math.max(0L, (elapsed) / 1000L);
            Gfx.centeredText(guiGraphics, this.font, Lang.c("p2pc.portal.waiting_seconds", seconds),
                    this.width / 2, textY + 13, 0xA0A0A0);
        }
        if (this.statusText != null && !this.statusText.isEmpty() && this.height - 70 > textY + 26) {
            Gfx.centeredText(guiGraphics, this.font, Component.literal(this.statusText),
                    this.width / 2, textY + 26, 0x7F7FC0);
        }
    }

    private void drawRing(Object guiGraphics, float cx, float cy, float radius, int color) {
        int points = 64;
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2 / points;
            int px = (int) (cx + Math.cos(angle) * radius);
            int py = (int) (cy + Math.sin(angle) * radius);
            Gfx.fill(guiGraphics, px, py, px + 2, py + 2, color);
        }
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float p = t - 1.0F;
        return 1.0F + c3 * p * p * p + c1 * p * p;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private void playLocalSound(net.minecraft.sounds.SoundEvent sound, float pitch) {
        Minecraft minecraft = this.minecraft;
        if (minecraft == null) {
            return;
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }
}
