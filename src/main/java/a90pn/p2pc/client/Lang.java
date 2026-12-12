package a90pn.p2pc.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 语言表入口。所有面向玩家的文案都从 {@code assets/p2pc/lang/*.json} 取，
 * 这里只是把「取翻译」的调用收窄成两个方法，方便统一替换。
 */
public final class Lang {
    private Lang() {
    }

    /** 需要传参的组件文案。 */
    public static MutableComponent c(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /** 需要拼进字符串（状态行、日志以外的地方）的文案。 */
    public static String s(String key, Object... args) {
        return I18n.get(key, args);
    }
}
