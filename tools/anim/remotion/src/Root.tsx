import { Composition } from "remotion";
import { PortalBuild } from "./PortalBuild";
import { PortalSwirl } from "./PortalSwirl";

/**
 * 两个 Composition 对应 P2PC 传送门过场的两张 sprite sheet：
 * - P2PCPortalBuild：64x80，20 帧，每帧 60ms（Java 侧 AnimSheet.PORTAL_BUILD）
 * - P2PCPortalSwirl：32x48，8 帧循环，每帧 80ms（Java 侧 AnimSheet.PORTAL_SWIRL）
 *
 * 渲染时只导出 still 帧序列，fps 仅用于 Studio 里预览播放的速度。
 */
export const RemotionRoot = () => (
  <>
    <Composition
      id="P2PCPortalBuild"
      component={PortalBuild}
      durationInFrames={20}
      fps={20}
      width={64}
      height={80}
    />
    <Composition
      id="P2PCPortalSwirl"
      component={PortalSwirl}
      durationInFrames={8}
      fps={12}
      width={32}
      height={48}
    />
  </>
);
