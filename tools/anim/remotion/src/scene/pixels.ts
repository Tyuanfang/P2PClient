import { OBSIDIAN_RGB } from "./obsidianPixels";

const WIDTH = 16;

/** Deterministic 0..1 hash for pixel noise. */
export function hash2(x: number, y: number, seed: number): number {
  let h = (x * 374761393 + y * 668265263 + seed * 1013904223) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  h = h ^ (h >>> 16);
  return (h >>> 0) / 4294967296;
}

export const clamp01 = (v: number): number => (v < 0 ? 0 : v > 1 ? 1 : v);

export const smoothstep = (a: number, b: number, v: number): number => {
  const t = clamp01((v - a) / (b - a));
  return t * t * (3 - 2 * t);
};

/** A tiny RGBA raster with no smoothing, no blending surprises. */
export class Raster {
  readonly w: number;
  readonly h: number;
  readonly data: Uint8ClampedArray;

  constructor(w: number, h: number) {
    this.w = w;
    this.h = h;
    this.data = new Uint8ClampedArray(w * h * 4);
  }

  clear(): void {
    this.data.fill(0);
  }

  /** Opaque pixel. */
  set(x: number, y: number, r: number, g: number, b: number): void {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return;
    const i = (y * this.w + x) * 4;
    this.data[i] = r;
    this.data[i + 1] = g;
    this.data[i + 2] = b;
    this.data[i + 3] = 255;
  }

  /** Alpha at (x, y), 0 outside the raster. */
  alphaAt(x: number, y: number): number {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return 0;
    return this.data[(y * this.w + x) * 4 + 3];
  }

  /** Source-over blend of a solid colour. */
  blend(x: number, y: number, r: number, g: number, b: number, a: number): void {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h || a <= 0) return;
    const i = (y * this.w + x) * 4;
    const dstA = this.data[i + 3] / 255;
    const outA = a + dstA * (1 - a);
    if (outA <= 0) return;
    this.data[i] = (r * a + this.data[i] * dstA * (1 - a)) / outA;
    this.data[i + 1] = (g * a + this.data[i + 1] * dstA * (1 - a)) / outA;
    this.data[i + 2] = (b * a + this.data[i + 2] * dstA * (1 - a)) / outA;
    this.data[i + 3] = outA * 255;
  }

  /**
   * Draw the obsidian block texture into (x,y,w,h).
   * `drawH` may be shorter than 16 to fake the landing squash.
   * `row`/`col` are the grid cell; they drive per-block texture rotation and a
   * little light variance so a wall of identical tiles does not read as a decal.
   */
  obsidianBlock(x: number, y: number, drawH: number, row: number, col: number): void {
    const rot = Math.floor(hash2(col, row, 3) * 4);
    const flip = hash2(col, row, 9) > 0.5;
    const light = (1.26 - 0.04 * row) * (0.93 + 0.14 * hash2(col, row, 5));
    for (let ty = 0; ty < drawH; ty++) {
      const syBase = Math.min(15, Math.floor((ty * 16) / drawH));
      for (let tx = 0; tx < WIDTH; tx++) {
        let sx = flip ? 15 - tx : tx;
        let sy = syBase;
        for (let i = 0; i < rot; i++) {
          const tmp = sx;
          sx = 15 - sy;
          sy = tmp;
        }
        const i3 = (sy * 16 + sx) * 3;
        // bevel in screen space: lit top/left, shaded bottom/right
        let f = light;
        if (ty === 0) f *= 1.18;
        else if (ty === drawH - 1) f *= 0.74;
        if (tx === 0) f *= 1.08;
        else if (tx === WIDTH - 1) f *= 0.84;
        this.set(
          x + tx,
          y + ty,
          OBSIDIAN_RGB[i3] * f,
          OBSIDIAN_RGB[i3 + 1] * f,
          OBSIDIAN_RGB[i3 + 2] * f,
        );
      }
    }
  }

  /** Small landing dust puffs under a block whose bottom edge is at (x, y). */
  dust(x: number, y: number, strength: number): void {
    const spec: ReadonlyArray<readonly [number, number, number, number, number]> = [
      [1, -1, 96, 88, 118],
      [4, 0, 74, 66, 96],
      [11, 0, 88, 80, 110],
      [14, -1, 70, 62, 92],
    ];
    for (const [dx, dy, r, g, b] of spec) {
      this.blend(x + dx, y + dy, r, g, b, 0.85 * strength);
    }
  }
}
