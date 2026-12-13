package a90pn.p2pc.compat;

/**
 * 跨版本时间工具：{@code net.minecraft.Util} 在 1.21.11 移到了 {@code net.minecraft.util.Util}。
 */
public final class Time {
    private Time() {}

    /** 当前毫秒时间戳（等价于原版 {@code Util.getMillis()}）。 */
    public static long millis() {
        //? if <1.21.11 {
        return net.minecraft.Util.getMillis();
        //?} else {
        /*return net.minecraft.util.Util.getMillis();
        *///?}
    }
}
