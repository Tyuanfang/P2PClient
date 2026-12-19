package a90pn.p2pc.mixin;

import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 访问器：1.21 / 1.21.1 里 AbstractSelectionList 的 getRowTop / getRowBottom 是 protected，
 * 1.21.11 起才变 public。通过它统一调用，用于给玩家行定位踢人按钮。
 */
@Mixin(AbstractSelectionList.class)
public interface AbstractSelectionListAccessor {
    @Invoker("getRowTop")
    int p2pc$rowTop(int index);

    @Invoker("getRowBottom")
    int p2pc$rowBottom(int index);

    /** 原版列表底纹（protected）：1.21.x 是 renderListBackground，26.3 叫 extractListBackground。 */
    //? if <26.3 {
    @Invoker("renderListBackground")
    void p2pc$renderListBackground(net.minecraft.client.gui.GuiGraphics graphics);
    //?} else {
    /*@Invoker("extractListBackground")
    void p2pc$renderListBackground(net.minecraft.client.gui.GuiGraphicsExtractor graphics);
    *///?}
}
