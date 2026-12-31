package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.client.ui.AnimSheet;
import a90pn.p2pc.compat.Gfx;
import a90pn.p2pc.compat.Textures;
import a90pn.p2pc.compat.Time;
import a90pn.p2pc.ffi.ConnectionSnapshot;
import a90pn.p2pc.ffi.TunnelPhase;
import a90pn.p2pc.ffi.TunnelState;
import a90pn.p2pc.ffi.TunnelStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;

/**
 * 右上角联机网络状态图标队列，仅在通过 P2PC 加入世界（{@link SculkStatues#JOIN}）时显示。
 * 多个状态按队列从右往左排列，每个图标带半透明底板。
 * 贴图：loading_frames.png（打洞中转圈）、alternate_node.png（直连切中继后短暂显示）、high_ping.png（RTT 超阈值）。
 */
//? if fabric {
//? if <1.21.11 {
public final class NetworkStatusHud implements net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback {
//?} else {
/*public final class NetworkStatusHud implements net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement {
*///?}
//?} else {
/*public final class NetworkStatusHud {
*///?}
    /** 共享实例：Fabric 回调需要对象，NeoForge 事件直接调它。 */
    public static final NetworkStatusHud INSTANCE = new NetworkStatusHud();

    private static final int ICON = 16;
    private static final int GAP = 2;
    private static final int MARGIN = 4;
    private static final long HIGH_PING_MS = 200L;
    private static final long ALTERNATE_HOLD_MS = 4000L;

    private static final Object HIGH_PING_ICON =
            Textures.parse("p2pc:textures/gui/high_ping.png");
    private static final Object ALTERNATE_NODE_ICON =
            Textures.parse("p2pc:textures/gui/alternate_node.png");

    /** 上一次最佳路径是否走中继，用于检测直连 → 中继切换。 */
    private boolean lastRelay;
    private boolean hasLastRelay;
    /** 「备用节点」图标的保留截止时间（毫秒时间戳）。 */
    private long alternateNodeUntil;
    /** 加载动画是否已 restart，避免每帧重置到第 0 帧。 */
    private boolean loadingStarted;

    /** 复用同一个队列，避免 HUD 每帧新建 List。 */
    private final List<Object> queue = new ArrayList<>(3);

    /** 临时提示（如「有人申请加入」）的文本与过期时间。 */
    private static volatile String noticeText;
    private static volatile long noticeUntil;
    private static final long NOTICE_MS = 5000L;

    /** 在右上角挂一条提示，5 秒后自动消失。 */
    public static void notify(String text) {
        noticeText = text;
        noticeUntil = Time.millis() + NOTICE_MS;
    }

    /** Fabric 的 HUD 回调，只画图标，不拦截输入。 */
    //? if fabric {
    //? if <1.21 {
    /*@Override
    public void onHudRender(net.minecraft.client.gui.GuiGraphics guiGraphics, float tickDelta) {
        this.render(guiGraphics);
    }
    *///?} else if <1.21.11 {
    @Override
    public void onHudRender(net.minecraft.client.gui.GuiGraphics guiGraphics,
            net.minecraft.client.DeltaTracker deltaTracker) {
        this.render(guiGraphics);
    }
    //?} else {
    /*//? if <26.3 {
    @Override
    public void render(net.minecraft.client.gui.GuiGraphics guiGraphics,
            net.minecraft.client.DeltaTracker deltaTracker) {
        this.render(guiGraphics);
    }
    //?} else {
    /^@Override
    public void extractRenderState(
            net.minecraft.client.gui.GuiGraphicsExtractor guiGraphics,
            net.minecraft.client.DeltaTracker deltaTracker) {
        this.render(guiGraphics);
    }
    ^///?}
    *///?}
    //?}

    /** 直接绘制到给定的绘制对象（旧版本是 GuiGraphics，26.3 起是 GuiGraphicsExtractor）。 */
    public void render(Object guiGraphics) {
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int y = MARGIN;
        if (renderNotice(guiGraphics, width)) {
            y += 18;
        }
        List<Object> queue = collectQueue();
        if (queue.isEmpty()) {
            return;
        }
        int x = width - MARGIN;
        for (int i = queue.size() - 1; i >= 0; i--) {
            Object texture = queue.get(i);
            x -= ICON;
            Gfx.fill(guiGraphics, x - 1, y - 1, x + ICON + 1, y + ICON + 1, 0x66000000);
            if (texture == null) {
                // null 表示加载中，走多帧动画
                AnimSheet.LOADING.draw(guiGraphics, x, y, ICON, ICON);
            } else {
                // 源图 64×64 缩放到 16×16；GUI 贴图最近邻采样，缩小后仍是清晰像素。
                Textures.blit(guiGraphics, texture, x, y, ICON, ICON, 0.0F, 0.0F, 64, 64, 64, 64);
            }
            x -= GAP;
        }
    }

    /** 画临时提示；返回是否还有提示占位，好把图标往下挪。 */
    private boolean renderNotice(Object guiGraphics, int width) {
        String text = noticeText;
        if (text == null) {
            return false;
        }
        if (Time.millis() > noticeUntil) {
            noticeText = null;
            return false;
        }
        Font font = Minecraft.getInstance().font;
        int textWidth = font.width(text);
        int left = width - MARGIN - textWidth - 8;
        Gfx.fill(guiGraphics, left, MARGIN, width - MARGIN, MARGIN + 14, 0xCC101018);
        Gfx.text(guiGraphics, font, text, left + 4, MARGIN + 3, 0xFFFFE08A);
        return true;
    }

    /** 按左→右顺序收集当前应显示的状态图标；未联机或非加入状态时清空状态并返回空列表。 */
    private List<Object> collectQueue() {
        queue.clear();
        P2PC mod = P2PC.getInstance();
        if (mod == null) {
            reset();
            return queue;
        }
        SculkManager manager = mod.getSculkManager();
        if (manager == null || manager.getStatus() != SculkStatues.JOIN) {
            reset();
            return queue;
        }
        TunnelStatus status = manager.getTunnelStatus();
        if (status == null) {
            return queue;
        }

        boolean loading = true;
        boolean relay = false;
        boolean highPing = false;

        TunnelState state = status.state();
        TunnelPhase phase = state == null ? null : state.phase();
        if (phase == TunnelPhase.ACTIVE || phase == TunnelPhase.STOPPING) {
            loading = false;
            ConnectionSnapshot best = null;
            List<ConnectionSnapshot> connections = status.connections();
            if (connections != null) {
                for (ConnectionSnapshot snapshot : connections) {
                    if (snapshot == null || !snapshot.alive()) {
                        continue;
                    }
                    if (best == null || snapshot.rttMs() < best.rttMs()) {
                        best = snapshot;
                    }
                }
            }
            if (best != null) {
                relay = best.isRelay();
                highPing = best.rttMs() >= HIGH_PING_MS;
            }
            // 直连切到中继时保留「备用节点」图标数秒。
            if (this.hasLastRelay && !this.lastRelay && relay) {
                this.alternateNodeUntil = Time.millis() + ALTERNATE_HOLD_MS;
            }
            this.lastRelay = relay;
            this.hasLastRelay = true;
        }

        if (loading) {
            if (!this.loadingStarted) {
                this.loadingStarted = true;
                AnimSheet.LOADING.restart();
            }
            // null 是加载中的占位，见 render
            queue.add(null);
        }
        if (Time.millis() < this.alternateNodeUntil) {
            queue.add(ALTERNATE_NODE_ICON);
        }
        if (highPing) {
            queue.add(HIGH_PING_ICON);
        }
        return queue;
    }

    /** 退出联机状态时清空残留标记，下次联机重新开始判断。 */
    private void reset() {
        this.lastRelay = false;
        this.hasLastRelay = false;
        this.alternateNodeUntil = 0L;
        this.loadingStarted = false;
    }
}
