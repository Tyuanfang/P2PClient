import React, { useLayoutEffect, useRef } from "react";
import { useCurrentFrame, useVideoConfig } from "remotion";
import { Raster } from "./scene/pixels";
import { SWIRL_PALETTE, swirlLevel } from "./scene/portal";

/**
 * The looping portal interior. 8 frames, every pixel recomputed from the swirl
 * energy field, quantised onto the 8-step purple ramp. Frame 0 is exactly the
 * state PortalBuild settles on, so the two sheets cut together seamlessly.
 */
const SWIRL_FRAMES = 8;

const renderSwirl = (ras: Raster, frame: number): void => {
  const f = ((frame % SWIRL_FRAMES) + SWIRL_FRAMES) % SWIRL_FRAMES;
  for (let y = 0; y < ras.h; y++) {
    for (let x = 0; x < ras.w; x++) {
      const c = SWIRL_PALETTE[swirlLevel(x, y, ras.w, ras.h, f)];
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
