feat(compat): 新增 Minecraft 1.20.1 的 Fabric/Forge/NeoForge 适配

1. settings.gradle.kts、versions/dependencies/1.20.1.properties 与 build.gradle.kts 加入 1.20.1 三加载器节点，处理 NeoForge 47 的 Loom 平台、依赖坐标、Mixin 仓库、pack.mcmeta、ASM 9.9.1 和 JAVA_18 兼容级别
2. 各源码按 Stonecutter 补齐 <1.21 分支，覆盖事件总线、旧式网络通道、HUD、退出世界与界面/贴图 compat；新增 ListGeometry、AbstractSelectionListMixin 并注册到 p2pc.mixins.json
3. gradle.properties 版本号升至 0.1.2_alpha
4. scripts/publish.ps1 新增 -log 参数，发布后清理 .log 文件
5. BaseScreen 补绘背景、GuiHudMixin 在 BaseScreen 上取消 HUD 渲染，并补齐 AbstractSelectionListAccessor/Mixin 的 <1.21 条件导入
6. ListGeometry 新增 find() 通过 SocialInteractionsScreenAccessor 获取玩家列表，GateHostPanel/SocialKickPanel/SocialScreenBadge 改为复用
7. Ports 新增 unpublishServer()，HostScreen 停房时撤回「对局域网开放」并刷新窗口标题；新增 IntegratedServerAccessor 并注册到 p2pc.mixins.json
8. CHANGELOG.md 同步为 1.20.1 适配记录

无相关 issue
