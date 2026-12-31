package a90pn.p2pc.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问器：社交界面的三个原版标签按钮（全部 / 已隐藏 / 已屏蔽）。
 * 审核标签页需要把这一行分成四列，并把原版标签挪到前三列。
 */
@Mixin(SocialInteractionsScreen.class)
public interface SocialInteractionsScreenAccessor {
    @Accessor("allButton")
    Button p2pc$allButton();

    @Accessor("hiddenButton")
    Button p2pc$hiddenButton();

    @Accessor("blockedButton")
    Button p2pc$blockedButton();

    /** 原版「已屏蔽」页底部的「使用 Microsoft 账户管理」按钮。 */
    @Accessor("blockingHintButton")
    Button p2pc$blockingHintButton();

    /** 玩家列表本身（1.20.1 它不在 Screen.children() 里，只能从字段取）。 */
    @Accessor("socialInteractionsPlayerList")
    SocialInteractionsPlayerList p2pc$playerList();
}
