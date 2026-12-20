fix(all): 大规模缝补bug中

1. 标题界面 TNT/黑曜石改用方块贴图直接绘制，规避 26.3 物品组件未绑定崩溃
2. 1.21.11+ 暂停菜单「管理房间」改用末影珍珠图标按钮，适配两列窄按钮布局
3. 社交界面新增「审核」标签页，待审核玩家列表显示头像与允许/拒绝按钮，新增 IconButton 基类供 KickButton 复用
4. 传送门漩涡改用原版 nether_portal 贴图（32 帧/50ms），同步更新 Remotion 渲染素材与脚本
5. 适配 1.21.11/26.3：列表底纹、鼠标点击签名、isSingleplayerOwner 参数、Forge 网络协议及暂停菜单「世界选项」入口
6. 收到加入申请时新增 Toast 提示，补充审核页中英文案，新增 Skins/ScreenAccessor 等适配类
7. 新增社交界面踢出玩家入口和悬停提示
8. 新增踢出原因提示及中英文语言配置
9. 重构 GatePayload 为 record 并清理冗余空值判断
10. 调整 GateServer 移除逻辑并完善客户端空值保护
11. 修正 GateHooks/GateNet/NetworkStatusHud/P2PC/P2PCClient/Widgets 的 Stonecutter 条件注释分段，使 Fabric/NeoForge/Forge 各分支正确启用
12. build.gradle.kts 为 Forge 打包补充 MixinConfigs 清单属性与开发运行的 --mixin.config 参数，compatibilityLevel 改用 JAVA_21
13. stonecutter.gradle.kts 激活节点切换为 1.21-neoforge
14. 新增 tools/idea_mcp.py（IDEA MCP SSE 客户端脚本）
15. 修正 GateHooks/GateNet/NetworkStatusHud/P2PC/P2PCClient/Widgets 的 Stonecutter 条件注释分段，使 Fabric/NeoForge/Forge 各分支正确启用，并复位激活节点为 1.21.1-fabric
16. 房主界面按窗口宽度换行状态文字、重进时显示就绪状态，并为小窗口增加压缩布局
17. 暂停界面房间按钮文案跟随隧道状态；多人游戏按钮改为按文本定位，避免 NeoForge 插入按钮导致错位
18. SculkManager 忽略单次连接 accept 失败，不再向界面推送红字错误；
19. 按1.21.11节点重渲染条件注释分段，启用 Fabric/1.21.1 分支，P2PC 移除重复的 NeoForge 构造器
20. 新增 tools/idea_mcp_call.py，从 UTF-8 JSON 文件读取参数调用 IDEA MCP
21. 在 1.21 的 Forge/NeoForge 上强制使用 ASM 9.9.1，避免自带旧 ASM 无法读取 JDK 25/Java 22 类
    无相关 issue
