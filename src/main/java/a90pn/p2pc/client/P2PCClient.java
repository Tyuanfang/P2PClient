package a90pn.p2pc.client;

import a90pn.p2pc.P2PC;
import a90pn.p2pc.Sculk.SculkStatues;
import a90pn.p2pc.client.ui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

//? if fabric {
public class P2PCClient implements net.fabricmc.api.ClientModInitializer {
	@Override
	public void onInitializeClient() {
		P2PCClient.init();
	}
//?} else {
/*public final class P2PCClient {
	private P2PCClient() {}
*///?}

	/**
	 * 注册客户端钩子：Fabric 用 Fabric API 事件，Forge/NeoForge 用各自的 EVENT_BUS，
	 * 三个加载器共用同一组回调。
	 */
	public static void init() {
		startRelayPing();
		//? if fabric {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
				.register((handler, client) -> onDisconnect());
		// 加入验证：客户端接收器 + 进入/离开服务器时的状态复位。
		a90pn.p2pc.net.GateHooks.registerClient();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
				.register(client -> LanAnnouncer.tick());
		// 1.21.11 起旧的 HudRenderCallback 被 HudElementRegistry 取代。
		//? if <1.21.11 {
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT
				.register(NetworkStatusHud.INSTANCE);
		//?} else {
		/*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("p2pc", "network_status_icons"),
				NetworkStatusHud.INSTANCE);
		*///?}
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT
				.register((client, screen, scaledWidth, scaledHeight) -> onScreenInit(screen));
		//?} else {
		/*//? if neoforge {
		/^//? if <1.21 {
		/^// NeoForge 1.20.1（47.x）承袭 Forge 47 的旧事件总线与事件类型。
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
					if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
						LanAnnouncer.tick();
					}
				});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) -> onDisconnect());
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.client.event.ScreenEvent.Init.Post event) -> onScreenInit(event.getScreen()));
		a90pn.p2pc.net.GateHooks.registerClient();
		^///?} else if <26.3 {
		// NeoForge 21.x 还是老总线：按事件类型 addListener(Consumer)。
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) -> onDisconnect());
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> LanAnnouncer.tick());
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) -> NetworkStatusHud.INSTANCE
						.render(event.getGuiGraphics()));
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				(net.neoforged.neoforge.client.event.ScreenEvent.Init.Post event) -> onScreenInit(event.getScreen()));
		a90pn.p2pc.net.GateHooks.registerClient();
		//?} else {
		/^// NeoForge 26.x 的事件总线换了注册方式：addListener(Class, Consumer)。
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class,
				event -> onDisconnect());
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
				event -> LanAnnouncer.tick());
		// RenderGuiEvent.Post 在游戏总线上，不需要拿到 mod 总线的 IEventBus
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				net.neoforged.neoforge.client.event.RenderGuiEvent.Post.class,
				event -> NetworkStatusHud.INSTANCE.render(event.getGuiGraphics()));
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
				net.neoforged.neoforge.client.event.ScreenEvent.Init.Post.class,
				event -> onScreenInit(event.getScreen()));
		a90pn.p2pc.net.GateHooks.registerClient();
		^///?}
		^///?} else {
		//? if <1.21.11 {
		// Forge 1.21.1：老总线，事件按类型直接 addListener(Consumer)。HUD 覆盖层在 mod 总线上，见 initForgeModBus。
		//? if <1.21 {
		/^net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
					if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
						LanAnnouncer.tick();
					}
				});
		^///?} else {
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.event.TickEvent.ClientTickEvent.Post event) -> LanAnnouncer.tick());
		//?}
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) -> onDisconnect());
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
				(net.minecraftforge.client.event.ScreenEvent.Init.Post event) -> onScreenInit(event.getScreen()));
		a90pn.p2pc.net.GateHooks.registerClient();
		//?} else {
		/^// Forge 1.21.11 起总线是 7.x：每个事件类自己带静态 BUS 字段，直接 addListener(Consumer)。
		net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut.BUS
				.addListener(event -> onDisconnect());
		net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS
				.addListener(event -> LanAnnouncer.tick());
		net.minecraftforge.client.event.ScreenEvent.Init.Post.BUS
				.addListener(event -> onScreenInit(event.getScreen()));
		a90pn.p2pc.net.GateHooks.registerClient();
		// HUD：Forge 走「分层 GUI 覆盖层」，由 AddGuiOverlayLayersEvent 注册一层
		net.minecraftforge.client.event.AddGuiOverlayLayersEvent.BUS.addListener(event -> event.getLayeredDraw()
				.add(net.minecraft.resources.Identifier.fromNamespaceAndPath("p2pc", "network_status_icons"),
						(graphics, deltaTracker) -> NetworkStatusHud.INSTANCE.render(graphics)));
		^///?}
		//?}
		*///?}
	}

	//? if forge {
	/*//? if <1.21.11 {
	/^*
	 * Forge 1.21.1 专用：GUI 覆盖层的注册事件在 mod 总线上，只能通过 {@code @Mod} 构造器注入的
	 * {@code IEventBus} 拿到。之后版本换成了每个事件类自带的静态 BUS，就不需要这个入口了。
	 ^/
	public static void initForgeModBus(net.minecraftforge.eventbus.api.IEventBus modBus) {
		//? if >=1.21.1 {
		modBus.addListener((net.minecraftforge.client.event.AddGuiOverlayLayersEvent event) -> event.getLayeredDraw()
				.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("p2pc", "network_status_icons"),
						(graphics, deltaTracker) -> NetworkStatusHud.INSTANCE.render(graphics)));
		//?}
		// 1.21（51.x）还没有 GUI 覆盖层注册事件：AddGuiOverlayLayersEvent 是从 1.21.1 才加的，
		// 所以 1.21-forge 上这个方法是空实现，右上角不显示网络状态图标（其余功能不受影响）。
	}
	//?}
	*///?}

	/** 断开服务器或退出世界时关闭隧道，否则管理器会持续 watch 并刷连接状态日志。 */
	private static void onDisconnect() {
		LanAnnouncer.stop();
		a90pn.p2pc.Sculk.SculkManager manager = P2PC.manager();
		if (manager == null) {
			return;
		}
		// close() 内部 stop().get(2s)，主线程调用会卡住断开流程，改到后台线程。
		Thread cleanup = new Thread(() -> {
			try {
				manager.close();
			} catch (RuntimeException ignored) {
			// 断开时收尾失败无碍：下次连接会重建服务对象
			}
		}, "p2pc-disconnect-close");
		cleanup.setDaemon(true);
		cleanup.start();
	}

	/** 界面初始化完成后注入入口按钮。 */
	private static void onScreenInit(Screen screen) {
		startRelayPing();
		if (screen instanceof TitleScreen) {
			List<AbstractWidget> buttons = a90pn.p2pc.compat.Widgets.buttons(screen);
			// 窗口缩放/重新 init 时会再次触发，避免叠加出第二个按钮。
			if (buttons.stream().anyMatch(widget -> widget instanceof PearlButton)) {
				return;
			}
			// 与原版图标列同列：按钮列右边缘 +4px（对照「辅助功能设置」图标 317,192）。
			// 按文本找「多人游戏」按钮：NeoForge 会在主按钮前插入自己的小按钮（如 TW），
			// 不能假定 buttons.get(1) 一定是多人游戏。
			AbstractWidget anchor = null;
			String expectedMultiplayer = Component.translatable("menu.multiplayer").getString();
			for (AbstractWidget widget : buttons) {
				if (widget instanceof Button && widget.getMessage().getString().equals(expectedMultiplayer)) {
					anchor = widget;
					break;
				}
			}
			if (anchor == null && buttons.size() > 1) {
				anchor = buttons.get(1);
			}
			int x = anchor != null ? anchor.getX() + anchor.getWidth() + 4 : screen.width / 2 + 104;
			int y = anchor != null ? anchor.getY() : screen.height / 4 + 72;
			a90pn.p2pc.compat.Widgets.add(screen, new PearlButton(x, y, Component.empty(), Lang.c("p2pc.title.join"),
					button -> a90pn.p2pc.compat.ScreenSwap.to(Minecraft.getInstance(), new JoinUI(Component.empty(), screen))));
		} else if (screen instanceof PauseScreen && Minecraft.getInstance().getSingleplayerServer() != null) {
			replaceShareToLanButton(screen);
		}
	}

	/** 启动后台 relay 测速线程（只启一次）。客户端实例还没就绪时，第一次界面初始化会再试。 */
	private static void startRelayPing() {
		try {
			java.nio.file.Path config = Minecraft.getInstance().gameDirectory.toPath()
					.resolve("config").resolve(RelayPing.FILE_NAME);
			RelayPing.start(config);
		} catch (Throwable ignored) {
			// Minecraft.getInstance() 可能还是 null
		}
	}

	/**
	 * 用 P2PC 入口替换原版「对局域网开放」按钮，原位、原文字。
	 * 世界已开放时原版会换成「举报玩家」（isPublished 分支），两种文字都要匹配，并改显示「管理房间」。
	 * 26.3 起对局域网开放搬进了「世界选项」界面，暂停菜单里只剩「世界选项」按钮，该按钮同样作为入口替换。
	 */
	private static void replaceShareToLanButton(Screen screen) {
		List<AbstractWidget> buttons = a90pn.p2pc.compat.Widgets.buttons(screen);
		if (buttons.stream().anyMatch(widget -> widget instanceof LanShareButton)) {
			return;
		}

		Component shareLabel = Lang.c("p2pc.button.share_to_lan");
		// 必须用原版的翻译键核对：我们的 shareLabel 是「启用联机」，和原版「对局域网开放」文字不同，
		// 按自己的文案匹配会导致按钮被原版留下。
		String expectedShare = Component.translatable("menu.shareToLan").getString();
		String expectedReport = Component.translatable("menu.playerReporting").getString();
		// 26.3 起新增的「世界选项」按钮（对局域网开放从暂停菜单搬进了这个界面）；
		// 旧版本没有这个翻译键，getString() 返回键名本身，不会误匹配。
		String expectedWorld = Component.translatable("options.worldOptions.button").getString();
		// 26.3 的暂停菜单里同时有「举报玩家」图标和「世界选项」按钮：后者才是联机入口。
		// 先找「对局域网开放 / 世界选项」，两者都没有时才回退到「举报玩家」。
		AbstractWidget target = null;
		for (AbstractWidget widget : buttons) {
			if (!(widget instanceof Button)) {
				continue;
			}
			String text = widget.getMessage().getString();
			if (text.equals(expectedShare) || text.equals(expectedWorld)) {
				target = widget;
				break;
			}
		}
		if (target == null) {
			for (AbstractWidget widget : buttons) {
				if (widget instanceof Button && widget.getMessage().getString().equals(expectedReport)) {
					target = widget;
					break;
				}
			}
		}
		if (target != null) {
			AbstractWidget widget = target;
			// 隐藏原版按钮，避免点击穿透。
			widget.visible = false;
			widget.active = false;
			boolean hosting = isHosting();
			Component label = hosting ? Lang.c("p2pc.button.manage_room") : shareLabel;
			//? if <1.21.11 {
			a90pn.p2pc.compat.Widgets.add(screen, new LanShareButton(widget.getX(), widget.getY(), widget.getWidth(),
					widget.getHeight(), label, button -> openHostPanel(screen)));
			//?} else {
			/*// 1.21.11 起暂停菜单改成两列窄按钮（98 宽），文字塞不下：换成末影珍珠图标按钮。
			a90pn.p2pc.compat.Widgets.add(screen, new PearlButton(widget.getX(), widget.getY(), label, label,
					button -> openHostPanel(screen)));
			*///?}
			return;
		}

		// 其他自定义局域网模组可能改掉原版按钮文字，导致按文字找不到槽位；
		// 开房时在按钮列末尾补一个管理入口，保证能回去查看邀请码。
		boolean hosting = isHosting();
		if (!hosting || buttons.isEmpty()) {
			return;
		}
		AbstractWidget last = buttons.get(buttons.size() - 1);
		int y = last.getY() + last.getHeight() + 4;
		if (y + 20 > screen.height - 8) {
			return;
		}
		//? if <1.21.11 {
		a90pn.p2pc.compat.Widgets.add(screen, new LanShareButton(last.getX(), y, last.getWidth(), last.getHeight(),
				Lang.c("p2pc.button.manage_room"), button -> openHostPanel(screen)));
		//?} else {
		/*a90pn.p2pc.compat.Widgets.add(screen, new PearlButton(last.getX(), y, Lang.c("p2pc.button.manage_room"),
				Lang.c("p2pc.button.manage_room"), button -> openHostPanel(screen)));
		*///?}
	}

	private static void openHostPanel(Screen parent) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.getSingleplayerServer() == null) {
			return;
		}
		boolean hosting = isHosting();
		a90pn.p2pc.compat.ScreenSwap.to(minecraft,
				hosting ? HostScreen.reopen(parent) : new HostUI(Component.empty(), parent));
	}

	/** 当前是否在开房间；管理器未初始化时视为否。 */
	private static boolean isHosting() {
		a90pn.p2pc.Sculk.SculkManager manager = P2PC.manager();
		return manager != null && manager.getStatus() == SculkStatues.HOST;
	}
}
