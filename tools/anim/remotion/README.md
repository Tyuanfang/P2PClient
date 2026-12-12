# Remotion 传送门动画工程

用 Remotion 渲染 P2PC 联机界面的传送门过场，取代原来 `tools/anim/generate_sprites.py`
里手绘色块的版本。素材直接用 MC 原版 `obsidian.png`（16×16）逐像素取色。

## 产物

| 文件 | 尺寸 | 帧数 | 每帧 | 用途 |
| --- | --- | --- | --- | --- |
| `frames/portal_build/` | 64×80 | 20 | 60ms | 14 块黑曜石逐块落位 → 门内点亮 |
| `frames/portal_swirl/` | 32×48 | 8 | 80ms | 门内紫漩涡循环（首尾无缝） |

渲染出的帧由 `tools/stitch_remotion.py` 拼成横向 sprite sheet，写回
`src/main/resources/assets/p2pc/textures/anim/` 并同步 `manifest.json`。
Java 侧 `AnimSheet.PORTAL_BUILD` / `PORTAL_SWIRL` 的帧数和帧时长必须与之一致。

## 渲染

```bash
cd tools/anim/remotion
npm install --cache E:\aria-npm-cache --no-audit --no-fund   # 依赖装 E 盘，别落 C 盘

# 用系统自带 Edge 当渲染浏览器，省掉 Remotion 下载 Chrome Headless Shell
set EDGE=C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe
npx remotion render src/index.ts P2PCPortalBuild --sequence --image-format=png --output=frames/portal_build --browser-executable="%EDGE%"
npx remotion render src/index.ts P2PCPortalSwirl --sequence --image-format=png --output=frames/portal_swirl --browser-executable="%EDGE%"

cd ../../..
python tools/stitch_remotion.py     # 拼 sheet + 改 manifest
python tools/anim/verify_sprites.py # 校验尺寸 / alpha / 帧数
```

想边调边看：`npx remotion studio src/index.ts`。

## 结构

```
src/
  Root.tsx            两个 Composition 的画布尺寸 / 帧数
  PortalBuild.tsx     搭建动画的完整时间线（下落、压扁、扬尘、点亮、合拢闪光）
  PortalSwirl.tsx     漩涡循环（纯函数，每帧重算）
  scene/
    portal.ts         漩涡能量场 + 8 档紫色色板（循环无缝：两臂图案转半圈即复原）
    pixels.ts         Raster（无插值像素画布）、确定性噪声、黑曜石方块绘制
    obsidianPixels.ts 从原版 obsidian.png 提取的 16×16 颜色表
```

全部内容用 `Uint8ClampedArray` 逐像素合成后 `putImageData`，没有 `drawImage`
缩放，所以放大后仍是硬边像素。透明区域 alpha 恒为 0/255，满足
`verify_sprites.py` 的量化检查。

## 想改什么

- 方块更亮/更暗：`scene/pixels.ts` 里 `obsidianBlock` 的 `light` 系数。
- 下落更快/更慢：`PortalBuild.tsx` 的 `DROP_STEP`（每块间隔）、`FALL_MS`、`FALL_PX`。
- 门内点亮时机：`IGNITE_START` / `IGNITE_END`（毫秒），最后一帧必须停在
  swirl 第 0 帧，否则切换会跳。
- 漩涡观感：`scene/portal.ts` 的 `swirlEnergy`（旋臂频率、扭曲量、亮核半径）
  和 `SWIRL_PALETTE` 色板。
