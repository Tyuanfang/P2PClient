package a90pn.p2pc;

import a90pn.p2pc.Sculk.SculkManager;
import a90pn.p2pc.compat.Textures;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

//? if fabric {
public class P2PC implements net.fabricmc.api.ModInitializer {
	@Override
	public void onInitialize() {
		P2PC.bootstrap();
	}
//?} else {
/*//? if neoforge {
/^//? if <1.21 {
/^@net.minecraftforge.fml.common.Mod("p2pc")
public class P2PC {
	public P2PC() {
		P2PC.bootstrap();
		if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
			a90pn.p2pc.client.P2PCClient.init();
		}
	}
^///?} else {
@net.neoforged.fml.common.Mod("p2pc")
public class P2PC {
	public P2PC(net.neoforged.bus.api.IEventBus modBus) {
		P2PC.bootstrap();
		//? if <26.3 {
		modBus.addListener(a90pn.p2pc.net.GateNet::registerNeoForge);
		//?} else {
		/^modBus.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class,
				a90pn.p2pc.net.GateNet::registerNeoForge);
		^///?}
		// 客户端钩子（界面注入、HUD、tick）只在客户端加载器里注册。
		//? if <1.21.11 {
		if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
		//?} else {
		/^if (net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT) {
		^///?}
			a90pn.p2pc.client.P2PCClient.init();
		}
	}
//?}
^///?} else {
@net.minecraftforge.fml.common.Mod("p2pc")
public class P2PC {
	// 1.21.1–1.21.10 的 Forge 可以从构造器拿到 mod 总线；1.21（51.x）与 1.21.11+ 只认无参构造器。
	//? if >=1.21.1 && <1.21.11 {
	public P2PC(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
		P2PC.bootstrap();
		if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
			a90pn.p2pc.client.P2PCClient.init();
			a90pn.p2pc.client.P2PCClient.initForgeModBus(context.getModEventBus());
		}
	}
	//?} else {
	/^public P2PC() {
		P2PC.bootstrap();
		if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
			a90pn.p2pc.client.P2PCClient.init();
		}
	}
	^///?}
//?}
*///?}
	public static final String MOD_ID = "p2pc";
	public SculkManager sculkManager;
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static P2PC instance;

	{
		// 各加载器都会实例化本类（Fabric 入口 / Forge、NeoForge 的 @Mod），实例化时挂上单例供后续阶段取用。
		instance = this;
	}

	/** 通用初始化：与加载器无关的部分。 */
	static void bootstrap() {
		LOGGER.info("Initializing P2PC");
		if (instance == null) {
			return;
		}
		instance.sculkManager = new SculkManager();
		// 加入验证的网络通道与服务端钩子：两端都要注册，注册函数内部按加载器分叉。
		a90pn.p2pc.net.GateNet.registerPayloads();
		a90pn.p2pc.net.GateHooks.registerServer();
		a90pn.p2pc.net.GateHooks.registerServerReceivers();
	}

	/** 生成 {@code p2pc:<path>} 资源 id；返回 Object 以兼容 ResourceLocation / Identifier 改名。 */
	public static Object id(String path) {
		return Textures.of(MOD_ID, path);
	}

	public SculkManager getSculkManager() {
		return sculkManager;
	}

	/**
	 * 当前隧道管理器；未初始化时返回 {@code null}。
	 * 事件线程、HUD 和界面可能在早期调用，统一经本入口取用以避免空指针。
	 */
	public static SculkManager manager() {
		P2PC mod = instance;
		return mod == null ? null : mod.sculkManager;
	}

	public static P2PC getInstance() {
		return instance;
	}
}
