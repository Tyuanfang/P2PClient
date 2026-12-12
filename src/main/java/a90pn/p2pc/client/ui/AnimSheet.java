package a90pn.p2pc.client.ui;

import a90pn.p2pc.compat.Textures;
import a90pn.p2pc.compat.Time;
import net.minecraft.client.Minecraft;

/**
 * 横向 sprite sheet 播放器：把「N 帧并排」的 PNG 按时间切帧绘制到 GUI。
 * 帧水平等宽排列、无间隙，文件放在 {@code assets/p2pc/textures/anim/<file>.png}。
 * 贴图缺失时 {@link #available()} 返回 false，调用方应退回程序化绘制；GUI 贴图最近邻采样，放大后仍是清晰像素。
 */
public final class AnimSheet {
    /** 传送门逐块搭建：20 帧，每帧 4×5 个 16px 方块（tools/anim/remotion 渲染）。 */
    public static final AnimSheet PORTAL_BUILD = new AnimSheet(
            "p2pc:textures/anim/portal_build.png", 64, 80, 20, 60, false);
    /** 传送门内部紫漩涡：8 帧循环。 */
    public static final AnimSheet PORTAL_SWIRL = new AnimSheet(
            "p2pc:textures/anim/portal_swirl.png", 32, 48, 8, 80, true);
    /** TNT 点燃下坠：10 帧，放完停在最后一帧。 */
    public static final AnimSheet TNT_FUSE = new AnimSheet(
            "p2pc:textures/anim/tnt_fuse.png", 32, 32, 10, 60, false);
    /** TNT 爆炸：14 帧，放完停在最后一帧。 */
    public static final AnimSheet TNT_BLAST = new AnimSheet(
            "p2pc:textures/anim/tnt_blast.png", 128, 128, 14, 55, false);

    /** 右上角状态栏的加载转圈；源文件 loading.gif（64 帧 × 16×16，每帧 20ms）由 {@code tools/anim/convert_loading_gif.py} 转为横向 sprite sheet。 */
    public static final AnimSheet LOADING = new AnimSheet(
            "p2pc:textures/gui/loading_frames.png", 16, 16, 64, 20, true);

    /** 贴图 id；Object 用于跨版本兼容 ResourceLocation / Identifier 改名。 */
    private final Object texture;
    private final int frameWidth;
    private final int frameHeight;
    private final int frames;
    private final int frameMs;
    private final boolean loop;

    /** 资源存在性只查询一次并缓存，避免每帧访问资源管理器。 */
    private Boolean available;

    private long startedAt;
    private boolean started;

    private AnimSheet(String path, int frameWidth, int frameHeight, int frames, int frameMs, boolean loop) {
        this.texture = Textures.parse(path);
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.frames = frames;
        this.frameMs = frameMs;
        this.loop = loop;
    }

    /** 贴图是否在资源包中，决定走贴图动画还是程序化绘制。 */
    public boolean available() {
        if (available == null) {
            available = Textures.exists(texture);
        }
        return available;
    }

    /** 从头播放（等价于重置到第一帧）。 */
    public void restart() {
        this.started = true;
        this.startedAt = Time.millis();
    }

    /** 是否已播完；非循环动画到最后一帧后为 true，循环动画恒为 false。 */
    public boolean finished() {
        return !loop && started && elapsedFrame() >= frames;
    }

    public int currentFrame() {
        if (!started) {
            return 0;
        }
        int index = elapsedFrame();
        if (loop) {
            return index % frames;
        }
        return Math.min(index, frames - 1);
    }

    private int elapsedFrame() {
        if (!started) {
            return 0;
        }
        long elapsed = Math.max(0L, Time.millis() - startedAt);
        long index = elapsed / frameMs;
        return (int) Math.min(index, Integer.MAX_VALUE);
    }

    /** 直接画指定帧，不推进时间。 */
    public void drawFrame(Object guiGraphics, int x, int y, int width, int height, int frameIndex) {
        if (!available()) {
            return;
        }
        int index = Math.max(0, Math.min(frameIndex, frames - 1));
        // blit(贴图, 目标x, 目标y, 目标宽, 目标高, 源u, 源v, 源宽, 源高, 贴图总宽, 贴图总高)
        Textures.blit(
                guiGraphics,
                texture,
                x, y, width, height,
                (float) (index * frameWidth), 0.0F,
                frameWidth, frameHeight,
                frames * frameWidth, frameHeight);
    }

    public void draw(Object guiGraphics, int x, int y, int width, int height) {
        drawFrame(guiGraphics, x, y, width, height, currentFrame());
    }

    public int frameWidth() {
        return frameWidth;
    }

    public int frameHeight() {
        return frameHeight;
    }
}
