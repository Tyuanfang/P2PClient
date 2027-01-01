<h1 align="center">P2PClient  </h1>  
<div align="center">
  <img alt="illustration_16_9"
       src="https://github.com/user-attachments/assets/69166577-9a14-4515-9918-17053677121a"
       width="500"/>
</div>

Minecraft 联机模组：通过 P2P 隧道（sculk + iroh/QUIC）连接玩家，不依赖公网 IP 或内网穿透服务。房主创建房间并分享邀请码，好友输入邀请码后由客户端自动建立隧道并进入房间。

## 功能

- **房主**：暂停菜单的「对局域网开放」替换为 P2PC 房间设置页（游戏模式、允许作弊、端口、允许离线玩家、PvP、MOTD）。创建后进入房间页，显示邀请码、在线人数，可复制邀请码或停止房间。
- **加入**：校验邀请码后播放下界传送门过场；隧道建立成功自动连接本地端点进入世界，失败则显示错误页并可返回主界面。
- **状态**：右上角显示加载、高延迟、备用节点图标；原版社交界面追加 P2PC 连接列表行（直连/中继、RTT）。
- **Relay 选路**：`config/p2pc-relays.txt` 列出候选中继（首次启动自动生成：自建中继 + iroh 公共中继各一个地址一行）。客户端启动后后台线程持续 ping，开房时用延迟最低的那个；文件不存在时会自动创建。
- **平台**：支持 Windows x86_64、Linux x86_64、Linux aarch64、macOS x86_64、macOS aarch64。
- **更多**：网络优化、玩家加入审核等。

## 架构

```
Java 模组层   a90pn.p2pc.client.*       界面、事件、配置
              a90pn.p2pc.Sculk.SculkClient   sculk 调用门面（Host/Join/状态/事件流）
              a90pn.p2pc.ffi.*         UniFFI 生成的 Panama FFM 绑定
              a90pn.p2pc.net.*         玩家加入审核相关。
              a90pn.p2pc.compat.*      跨版本渲染相关
原生层        sculk_ffi（Rust, cdylib）   UniFFI 导出层
              sculk core（Rust, iroh/QUIC）  隧道、打洞、中继、邀请码
```

## 开发者

1. A90PN
2. ZhgnNo（界面素材）

## 致谢

- [sculk](https://github.com/KercyDing/sculk)：Rust 侧 P2P 隧道核心
- [iroh](https://github.com/n0-computer/iroh)：QUIC、打洞与中继
- [UniFFI](https://mozilla.github.io/uniffi-rs/)、[uniffi-bindgen-java](https://github.com/IronCoreLabs/uniffi-bindgen-java)：Rust ↔ Java 绑定
