package a90pn.p2pc.compat;

import net.minecraft.client.gui.components.EditBox;

/**
 * 输入框的输入约束。
 *
 * <p>26.3 移除了 {@code EditBox#setFilter}，只保留用于显示的 {@code addFormatter}，
 * 新版本改用 responder 过滤非数字字符。
 */
public final class Fields {
    private Fields() {}

    /** 只允许输入数字，且最多 {@code maxDigits} 位。 */
    public static void digitsOnly(EditBox box, int maxDigits) {
        //? if <26.3 {
        box.setFilter(value -> value.isEmpty() || value.matches("\\d{0," + maxDigits + "}"));
        //?} else {
        /*box.setResponder(value -> {
            String digits = value.replaceAll("[^0-9]", "");
            if (digits.length() > maxDigits) {
                digits = digits.substring(0, maxDigits);
            }
            if (!digits.equals(value)) {
                box.setValue(digits);
            }
        });
        *///?}
    }
}
