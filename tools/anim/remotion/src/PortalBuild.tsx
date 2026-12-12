import React, { useLayoutEffect, useRef } from "react";
import { useCurrentFrame, useVideoConfig } from "remotion";
import { Raster, clamp01 } from "./scene/pixels";
import { SWIRL_PALETTE, swirlLevel } from "./scene/portal";

/**
 * Portal build-up: 14 obsidian blocks drop into place (clockwise, starting at
 * the bottom-left corner), each landing with a squash and a dust burst, then the
 * frame ignites from the inside out and settles on swirl frame 0 so the Java
 * side can hand over to the looping portal_swirl sheet without a visual pop.
 */

const COLS = 4;
const ROWS = 5;
const CELL = 16;
const FRAME_MS = 60;

const FALL_MS = 130;
const FALL_PX = 40;
const DROP_LEAD = -60;
const DROP_STEP = 60;

/** Cell indices (row-major) in placement order. */
const BUILD_ORDER: ReadonlyArray<number> = [16, 17, 18, 19, 15, 11, 7, 3, 2, 1, 0, 4, 8, 12];

const INTERIOR = { x: 16, y: 16, w: 32, h: 48 } as const;

const IGNITE_START = 760;
const IGNITE_END = 1140;
const CLOSE_AT = 850;
const CLOSE_FLASH_MS = 120;

function drawDust(ras: Raster, x: number, y: number, strength: number): void {
  const spec: ReadonlyArray<readonly [number, number, number, number, number]> = [
    [1, -1, 0.9],
    [4, 0, 0.75],
    [11, 0, 0.85],
    [14, -1, 0.7],
  ];
  for (const [dx, dy, a] of spec) {
    ras.blend(x + dx, y + dy, 96, 88, 118, a * strength);
  }
}

function renderBuild(ras: Raster, frame: number): void {
  const t = frame * FRAME_MS;

  // --- blocks --------------------------------------------------------------
  for (let k = 0; k < BUILD_ORDER.length; k++) {
    const cell = BUILD_ORDER[k];
    const col = cell % COLS;
    const row = Math.floor(cell / COLS);
    const start = DROP_LEAD + k * DROP_STEP;
    if (t < start) continue;

    const land = start + FALL_MS;
    let offY = 0;
    let drawH = CELL;
    if (t < land) {
      const u = (t - start) / FALL_MS;
      offY = -Math.round(FALL_PX * (1 - u) * (1 - u));
    } else {
      const age = t - land;
      if (age < 55) drawH = 12;
      else if (age < 105) drawH = 14;
    }

    const x = col * CELL;
    const baseY = row * CELL;
    const y = baseY + offY + (CELL - drawH);
    ras.obsidianBlock(x, y, drawH, row, col);

    if (t >= land && t < land + 70) {
      drawDust(ras, x, baseY + CELL - 1, 1 - (t - land) / 70);
    }
  }

  // --- interior ignition ---------------------------------------------------
  const p = clamp01((t - IGNITE_START) / (IGNITE_END - IGNITE_START));
  if (p > 0) {
    const bright = 0.16 + 0.84 * p;
    for (let y = 0; y < INTERIOR.h; y++) {
      for (let x = 0; x < INTERIOR.w; x++) {
        const du = (x + 0.5 - INTERIOR.w / 2) / (INTERIOR.w / 2);
        const dv = (y + 0.5 - INTERIOR.h / 2) / (INTERIOR.h / 2);
        const rr = Math.hypot(du, dv) / 1.04;
        const cover = p * 1.45;
        if (rr > cover) continue;
        const lvl = swirlLevel(x, y, INTERIOR.w, INTERIOR.h, 0);
        const c = SWIRL_PALETTE[lvl];
        // leading edge of the ignition front glows a touch hotter; off on the
        // final frame so it matches swirl frame 0 exactly
        const edge = p < 0.999 && rr > cover - 0.18 ? 1.25 : 1.0;
        ras.set(
          INTERIOR.x + x,
          INTERIOR.y + y,
          c[0] * bright * edge,
          c[1] * bright * edge,
          c[2] * bright * edge,
        );
      }
    }
  }

  // --- bright pulse when the frame closes over -----------------------------
  const sinceClose = t - CLOSE_AT;
  if (sinceClose >= -30 && sinceClose < CLOSE_FLASH_MS) {
    const k = 1 - Math.abs(sinceClose) / CLOSE_FLASH_MS;
    if (k > 0) {
      const cx = INTERIOR.x + INTERIOR.w / 2;
      const cy = INTERIOR.y + INTERIOR.h / 2;
      for (let y = 0; y < INTERIOR.h; y++) {
        for (let x = 0; x < INTERIOR.w; x++) {
          const px = INTERIOR.x + x;
          const py = INTERIOR.y + y;
          // only flash pixels the ignition already made opaque, otherwise we
          // would leave semi-transparent junk on a transparent background
          if (ras.alphaAt(px, py) !== 255) continue;
          const d = Math.hypot(px + 0.5 - cx, py + 0.5 - cy);
          const a = 0.5 * k * clamp01(1 - d / 20);
          ras.blend(px, py, 226, 190, 255, a);
        }
      }
    }
  }
}

export const PortalBuild: React.FC = () => {
  const frame = useCurrentFrame();
  const { width, height } = useVideoConfig();
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useLayoutEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    const ras = new Raster(width, height);
    renderBuild(ras, frame);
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
