package a90pn.p2pc.client.ui;

import a90pn.p2pc.compat.Textures;
import net.minecraft.network.chat.Component;

/**
 * 社交界面玩家行里的「踢出」按钮（20×20，三态叉叉贴图）。
 * 按钮挂在 PlayerEntry 的 children 上负责接收点击，绘制由 SocialKickPanel 手动画。
 */
public class KickButton extends IconButton {
    private static final Object TEXTURE_IDLE =
            Textures.of("p2pc", "textures/gui/kick_button.png");
    private static final Object TEXTURE_HOVER =
            Textures.of("p2pc", "textures/gui/kick_button_highlighted.png");
    private static final Object TEXTURE_DISABLED =
            Textures.of("p2pc", "textures/gui/kick_button_disabled.png");

    public KickButton(int x, int y, Component message, Component tooltip, OnPress onPress) {
        super(x, y, message, tooltip, onPress, TEXTURE_IDLE, TEXTURE_HOVER, TEXTURE_DISABLED);
    }
}
