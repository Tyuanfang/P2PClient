# P2PCraft（P2PC）Wiki

> **P2PCraft**（简称 **P2PC**，源码仓库名为 **P2PClient**）是一个面向《我的世界》Java 版的联机模组。它通过 sculk 与 iroh/QUIC 建立加密隧道，让房主无需公网 IP、端口转发或额外内网穿透软件，即可用邀请码邀请好友进入自己的单人世界。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

本文依据 MC 百科、CurseForge、P2PClient 源码仓库及 sculk、iroh 官方资料综合整理。模组仍在更新，实际支持版本、文件依赖和界面文案请以对应下载页为准。

## 模组信息

| 项目        | 信息                                                       |
| --------- | -------------------------------------------------------- |
| MC 百科收录名  | P2PCraft                                                 |
| 常用简称      | P2PC                                                     |
| 源码仓库名     | P2PClient                                                |
| 支持平台      | Minecraft Java 版                                         |
| 游戏版本      | 1.21、1.21.1、1.21.11、26.3                                 |
| 模组加载器     | Fabric、Forge、NeoForge，共 12 个版本—加载器组合                     |
| 运行环境      | MC 百科标注为“客户端可选、服务端可选”；实际邀请码联机要求所有参与玩家安装模组                |
| 底层技术      | sculk、iroh/QUIC                                          |
| 原生库       | Windows x86_64、Linux x86_64/aarch64、macOS x86_64/aarch64 |
| 开发团队      | A90PN（所有者、程序）、ZhgnNo（美术、界面素材）                            |
| 源码        | 已在 GitHub 公开                                             |
| MC 百科收录时间 | 2026 年 12 月 10 日                                         |
| 客户端配置文件   | `config/p2pc-client.properties`                          |

[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

## 概述

> “苦恼于内网穿透的实名认证和麻烦操作？苦恼于 PCL2 因为‘共产化联机’曾遭到打压？或许 P2P 是未来的出路。”——模组作者语[1](https://www.mcmod.cn/class/33826.html)

传统局域网联机通常要求玩家处于同一网络；把世界直接开放到互联网，又可能涉及公网 IP、路由器端口映射和防火墙配置。P2PC 将这些网络步骤封装在模组内部：房主创建房间并分享邀请码，好友粘贴邀请码后，由客户端自动完成隧道建立和世界连接。[2](https://github.com/Tyuanfang/P2PClient)

这里的“无需服务器”应理解为**无需玩家自行购买或配置公网服务器**，并不意味着整个连接过程完全不使用任何服务器。iroh 的 Relay 可协助双方发现地址、协调 NAT 穿透，并在无法直连时转发加密流量。[4](https://www.iroh.computer/docs/protocols/net/holepunching)[6](https://www.iroh.computer/docs/reference/glossary)

## 核心特性

### 零网络配置

- 不需要公网 IP。
- 不需要在路由器上设置端口转发。
- 不需要另行安装 Hamachi、Sakura Frp 等组网或内网穿透工具。
- 自动尝试 NAT 穿透；直连不可用时，可通过 Relay 继续传输加密流量。[2](https://www.iroh.computer/docs/protocols/net/holepunching)[6](https://www.iroh.computer/docs/reference/glossary)

### 邀请码联机

房主创建房间后可复制邀请码。加入者校验邀请码、建立隧道，并自动连接本地端点进入房主世界，无需手动填写房主的公网 IP。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

### 加密传输

P2PC 使用基于 iroh/QUIC 的隧道。iroh 连接采用端到端加密，QUIC 使用 TLS 1.3 进行加密和身份验证；即使流量经过 Relay，中继也只能转发密文，不能读取其中的游戏内容。[2](https://www.iroh.computer/docs/reference/glossary)

### 房间管理

原版的“对局域网开放”界面会替换为 P2PC 房间设置页，可配置游戏模式、作弊、端口、离线玩家、PvP 和 MOTD。创建后可查看邀请码与在线人数，并执行复制邀请码或停止房间等操作。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

### 状态反馈

- 右上角 HUD 显示加载、高延迟、备用节点或中继等状态。
- 原版社交界面追加 P2PC 连接信息，包括直连/中继状态和实时 RTT。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

### 开箱即用与自动清理

模组 JAR 内置五个操作系统与架构组合的原生库，运行时自动选择；离开世界或服务器时会自动关闭隧道，客户端设置则持久化保存。[2](https://github.com/Tyuanfang/P2PClient)

## 技术原理

### 整体架构

P2PClient 的公开源码给出了以下分层结构：[3](https://github.com/Tyuanfang/P2PClient)

```text
Java 模组层
├─ a90pn.p2pc.client.*       界面、事件与配置
├─ a90pn.p2pc.Sculk.*        sculk 调用门面：Host、Join、状态与事件流
└─ a90pn.p2pc.ffi.*          UniFFI 生成的 Panama FFM 绑定
原生层
├─ sculk_ffi（Rust cdylib）  UniFFI 导出层
└─ sculk core（Rust）        隧道、打洞、中继与邀请码
底层网络
└─ iroh / QUIC               加密连接、NAT 穿透与 Relay
```

原生库位于 JAR 的 `natives/<platform>/` 中，运行时解包并加载，因此普通玩家不需要单独安装 Rust 或 sculk CLI。[3](https://github.com/Tyuanfang/P2PClient)

### 连接建立流程

1. **创建房间**：房主在单人世界中创建 P2PC 房间，模组生成邀请码。
2. **解析邀请码**：加入者提交邀请码，客户端校验并准备隧道连接。
3. **协调与打洞**：iroh 借助 Relay 等机制交换连接信息，双方尝试通过同时向外发送 UDP 数据包建立直接路径。
4. **直连优先**：NAT 与防火墙条件允许时，游戏流量直接在双方设备之间传输，通常可获得更低延迟和更少的中转依赖。
5. **中继兜底**：若严格 NAT、运营商网络或防火墙策略使直连失败，连接可继续通过 Relay 转发。
6. **进入世界**：隧道建立后，客户端自动连接本地端点；失败时显示专门错误页，可返回并重试。[1](https://github.com/Tyuanfang/P2PClient)[5](https://www.iroh.computer/docs/reference/glossary)

### 直连与中继的区别

| 对比项   | P2P 直连            | Relay 中继            |
| ----- | ----------------- | ------------------- |
| 数据路径  | 两台玩家设备之间直接传输      | 经 Relay 转发加密数据      |
| 延迟    | 通常更低，但仍取决于双方网络    | 通常受双方到中继节点的距离与质量影响  |
| 建立条件  | NAT、防火墙和运营商策略允许打洞 | 双方能够连接可用的 Relay     |
| 内容可见性 | 端到端加密             | Relay 不能解密游戏内容      |
| 状态识别  | 社交界面显示“直连”        | HUD/社交界面显示备用节点或“中继” |

中继不能读取游戏内容，不等于完全无法观察任何连接元数据。iroh 文档指出，中继在转发期间可能接触端点标识、IP 地址、连接配对和流量大小等完成转发所需的信息。[6](https://www.iroh.computer/docs/reference/glossary)

## 安装与兼容性

### 环境要求

| 项目        | 要求                                                       |
| --------- | -------------------------------------------------------- |
| 游戏版本      | 1.21、1.21.1、1.21.11、26.3                                 |
| 模组加载器     | Fabric、Forge、NeoForge；必须下载与游戏版本和加载器匹配的文件                 |
| Java      | 1.21.x 需 Java 22 或更新版本；26.x 需 Java 25                    |
| Fabric 前置 | Fabric 版本需要安装 Fabric API                                 |
| 安装范围      | 房主与所有加入者都必须安装 P2PC                                       |
| 原生平台      | Windows x86_64；Linux x86_64、aarch64；macOS x86_64、aarch64 |

[2](https://github.com/Tyuanfang/P2PClient)

### 安装步骤

1. 从官方下载页选择与**游戏版本、加载器**完全对应的 P2PC 文件。
2. 安装相应版本的 Minecraft、模组加载器和 Java；Fabric 玩家还需安装 Fabric API。
3. 将模组 JAR 放入游戏的 `mods` 文件夹。
4. 启动游戏，确认模组已加载。
5. 让房主和所有加入者完成相同检查；排查兼容性问题时，优先统一模组版本。

> 不要把 Fabric、Forge、NeoForge 文件混用，也不要仅凭“游戏版本相同”就假定不同加载器的 JAR 可以互换。

## 使用指南

### 房主：创建房间

1. 进入要联机的单人世界。
2. 按 `Esc` 打开暂停菜单，选择原“对局域网开放”位置上的 **P2PC 房间设置**。
3. 配置房间参数。
4. 点击创建，进入房间管理页。
5. 查看邀请码与当前在线人数，点击“复制邀请码”并发给好友；需要结束联机时点击“停止房间”。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

| 房间选项   | 作用与说明                           |
| ------ | ------------------------------- |
| 游戏模式   | 设置加入者使用的游戏模式                    |
| 允许作弊   | 控制是否启用作弊命令                      |
| 端口     | 设置本地游戏服务端使用的端口；不等于要求配置公网端口映射    |
| 允许离线玩家 | 允许离线模式账号加入；开启前应确认加入者身份，避免陌生账号进入 |
| PvP    | 控制玩家之间是否可以互相攻击                  |
| MOTD   | 设置服务器列表中显示的房间描述                 |

邀请码应只发给信任的玩家，不建议发布在公开群聊、论坛或直播间中。

### 加入者：加入房间

1. 启动与房间兼容的游戏和模组环境，进入“多人游戏”。
2. 选择“添加服务器”或“直接连接”。
3. 将房主提供的邀请码粘贴到服务器地址栏并加入；具体入口以当前版本界面提示为准。
4. 客户端校验邀请码并播放下界传送门风格的过渡动画，随后建立隧道、自动连接本地端点。
5. 若连接失败，错误页会提供返回主界面并重试的入口。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

### 结束联机

房主停止房间或离开世界、玩家离开服务器后，相关隧道会自动关闭，不需要手动清理后台进程。[2](https://github.com/Tyuanfang/P2PClient)

## 界面与状态解读

### 右上角 HUD

| 状态        | 含义                        |
| --------- | ------------------------- |
| 加载中       | 正在建立隧道，或正在与 Relay、对端协商连接  |
| 高延迟       | 当前 RTT 超过模组设定阈值，提示网络质量较差  |
| 备用节点 / 中继 | 当前流量正在经 Relay 转发，而非使用直接路径 |

官方资料未给出“高延迟”的固定 RTT 数值，因此不宜自行填写确定阈值。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

**已知限制：** Forge 1.21 缺少相应的 GUI 覆盖层注册入口，因此右上角连接状态图标不显示；房间创建、邀请码加入和隧道建立等其他功能不受影响。[2](https://github.com/Tyuanfang/P2PClient)

### 社交界面

原版社交界面会追加一行 P2PC 信息，显示当前是“直连”还是“中继”，以及实时 **RTT（Round-Trip Time，往返延迟）**。RTT 越小通常代表响应越快，但实际游戏体验还会受到抖动、丢包、带宽和房主设备性能影响。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

## 配置文件与 Relay

P2PC 的客户端设置保存在：

```text
config/p2pc-client.properties
```

该文件用于持久化客户端设置，避免每次启动后重新配置。[2](https://github.com/Tyuanfang/P2PClient)

sculk 默认使用 iroh 提供的公共 Relay，因此开箱即用，但公共节点的可用性、延迟和带宽不受 sculk 或 P2PC 作者控制。sculk 项目支持自行部署专用 Relay，并在 sculk CLI 或上层应用中配置其 URL。[4](https://github.com/KercyDing/sculk)

> **注意：** “sculk 支持上层应用配置 Relay”不等于所有 P2PC 版本都已提供相应输入框或配置键。是否需要修改 `p2pc-client.properties`、应填写什么字段，应以当前 P2PC 版本的说明为准，不要凭推测添加配置项。

## 与传统联机方式的区别

| 对比项       | P2PC         | 直接开放公网端口       | 独立内网穿透/组网工具           |
| --------- | ------------ | -------------- | --------------------- |
| 玩家自备公网 IP | 不需要          | 通常需要，或需其他公网入口  | 通常不需要                 |
| 路由器端口转发   | 不需要          | 通常需要           | 通常不需要                 |
| 额外联机软件    | 不需要          | 不需要            | 通常需要                  |
| 游戏内邀请码    | 支持           | 不支持，通常使用 IP/域名 | 取决于工具，通常还需填写 IP 或虚拟地址 |
| 数据路径      | 自动尝试直连，必要时中继 | 玩家直接连接房主公网地址   | 取决于工具，可能中继或虚拟组网       |
| 主要配置负担    | 安装匹配的模组      | 公网入口、端口和防火墙    | 工具安装、节点/隧道和虚拟网络配置     |

## 已知限制与注意事项

- **直连并非必然成功。** 对称型 NAT、严格防火墙、企业或校园网策略、运营商网络等都可能导致连接只能走 Relay。[5](https://www.iroh.computer/docs/reference/glossary)
- **公共 Relay 没有稳定性承诺。** 某些地区或复杂网络下可能出现连接缓慢、不稳定或无法连接。[4](https://github.com/KercyDing/sculk)
- **房主仍决定世界可用性。** 房主设备性能、上行带宽和网络质量会直接影响加入者体验；房主退出世界后，房间无法继续运行。
- **所有参与者都要安装模组。** MC 百科的“客户端可选、服务端可选”是条目的运行环境分类，不应据此理解为好友无需安装。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)
- **Forge 1.21 缺少 HUD 图标。** 这是已知显示限制，不代表隧道功能失效。[2](https://github.com/Tyuanfang/P2PClient)
- **离线模式需要谨慎。** 开启“允许离线玩家”会降低身份验证门槛，只应向可信玩家开放。
- **平台架构有限。** 官方列出的原生库仅覆盖五种平台组合，其他系统或架构不能据此认定可直接运行。[2](https://github.com/Tyuanfang/P2PClient)

## 常见问题与故障排查

### 加入时一直“加载中”或连接失败，怎么办？

按以下顺序检查：

1. 确认房主与加入者都安装了 P2PC，并尽量统一模组版本。
2. 确认游戏版本、加载器与 JAR 文件匹配，Java 版本满足要求。
3. Fabric 环境确认已安装兼容的 Fabric API。
4. 检查系统防火墙和安全软件是否允许 Java 进行网络通信，不要以长期关闭防火墙作为常规解决方案。
5. 确认当前网络没有阻断必要的出站连接。iroh 的 Relay 通常使用出站 TCP 443，直连还需要出站 UDP；过严的网络策略可能使打洞或 Relay 均不可用。[6](https://www.iroh.computer/docs/reference/glossary)
6. 稍后重试，以排除公共 Relay 暂时不可用的情况。
7. 若仍失败，收集日志并向项目提交 Issue。

### 社交界面显示“中继”，而且延迟很高，怎么办？

这说明当前没有使用直接路径。中继延迟取决于双方到 Relay 的网络路径，而不只取决于房主与好友之间的地理距离。可以尝试更换网络、避开拥塞时段，并检查是否有限制 UDP 的防火墙或网络策略。自建 Relay 可改善入口地域和可控性，但 P2PC 当前版本如何配置必须以项目说明为准。[4](https://www.iroh.computer/docs/protocols/net/holepunching)[6](https://www.iroh.computer/docs/reference/glossary)

### 离线（非正版）账号可以加入吗？

房间设置页提供“允许离线玩家”开关，房主可按需开启。开启后应注意身份识别和邀请码管理，避免不受信任的玩家进入。[1](https://www.curseforge.com/minecraft/mc-mods/p2pc)[3](https://github.com/Tyuanfang/P2PClient)

### 房间设置里的“端口”还需要在路由器上映射吗？

不需要。该端口用于本地游戏服务；P2PC 的目标正是免去公网端口映射和手动网络配置。[2](https://github.com/Tyuanfang/P2PClient)

### Forge 1.21 没有右上角图标，是否表示连接失败？

不是。这是该版本的已知 GUI 限制。可通过社交界面中的 P2PC 连接信息判断直连/中继状态和 RTT。[2](https://github.com/Tyuanfang/P2PClient)

### 停止房间或退出世界后，需要手动关闭隧道吗？

不需要。离开世界或服务器时隧道会自动关闭。[2](https://github.com/Tyuanfang/P2PClient)

### Relay 能看到聊天、指令或其他游戏内容吗？

iroh 使用端到端加密，Relay 转发的是密文，不能解密游戏内容；但中继仍可能接触转发所需的端点、地址、连接配对和流量大小等元数据。[6](https://www.iroh.computer/docs/reference/glossary)

### 如何反馈问题？

优先通过 P2PClient 的 GitHub Issues 反馈，并附上：

- 游戏版本、加载器及其版本；
- P2PC 版本；
- 操作系统和架构；
- 房主与加入者的网络情况，以及界面显示“直连”还是“中继”；
- 复现步骤、错误页面内容及相关日志。

常见日志路径为 `.minecraft/logs/latest.log`；使用版本隔离的启动器时，也可能位于对应版本目录下的 `logs/latest.log`。提交公开 Issue 前，应先移除邀请码、账号令牌和其他隐私信息。

## 下载与相关链接

- [MC 百科：P2PCraft](https://www.mcmod.cn/class/33826.html)
- [CurseForge：P2PC](https://www.curseforge.com/minecraft/mc-mods/p2pc)
- [GitHub：P2PClient 源码](https://github.com/Tyuanfang/P2PClient)
- [GitHub：问题反馈](https://github.com/Tyuanfang/P2PClient/issues)
- [GitHub：sculk 隧道库](https://github.com/KercyDing/sculk)
- [iroh 官方文档：NAT Traversal](https://www.iroh.computer/docs/protocols/net/holepunching)
- [iroh 官方文档：FAQ](https://www.iroh.computer/docs/reference/glossary)

下载时应优先使用项目列出的官方页面，不要从不明转载站获取被重新打包的 JAR。

##编写者：Echostar468
##开发者：A90PN
		ZhgnNo（界面素材）
