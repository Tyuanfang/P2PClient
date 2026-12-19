import React, {useLayoutEffect, useRef} from "react";
import {useCurrentFrame, useVideoConfig} from "remotion";
import {Raster} from "./scene/pixels";
import {portalRgb, SWIRL_FRAMES} from "./scene/portal";

/**
 * 门内表面：原版 nether_portal.png 的 32 帧动画（16x16 平铺 2x3）。
 * 帧 0 就是 PortalBuild 点亮完停住的那一帧，两张表可以无缝切换。
 */
const renderSwirl = (ras: Raster, frame: number): void => {
  const f = ((frame % SWIRL_FRAMES) + SWIRL_FRAMES) % SWIRL_FRAMES;
  for (let y = 0; y < ras.h; y++) {
    for (let x = 0; x < ras.w; x++) {
      const c = portalRgb(f, x, y);
      ras.set(x, y, c[0], c[1], c[2]);
    }
  }
};

export const PortalSwirl: React.FC = () => {
  const frame = useCurrentFrame();
  const { width, height } = useVideoConfig();
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useLayoutEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    const ras = new Raster(width, height);
    renderSwirl(ras, frame);
    ctx.putImageData(new ImageData(ras.data, width, height), 0, 0);
  }, [frame, width, height]);

  return (
    <div style={{ width, height }}>
      <canvas
        ref={canvasRef}
        width={width}
        height={height}
        style={{ width: "100%", height: "100%", display: "block" }}
      />
    </div>
  );
};
