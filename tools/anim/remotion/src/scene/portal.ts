import { hash2, smoothstep } from "./pixels";

/**
 * Eight-step purple ramp for the portal interior.
 * Deliberately quantised: this is pixel art, not a gradient.
 */
export const SWIRL_PALETTE: ReadonlyArray<readonly [number, number, number]> = [
  [11, 3, 24],
  [24, 7, 44],
  [41, 13, 78],
  [68, 23, 126],
  [101, 35, 188],
  [143, 63, 244],
  [193, 126, 255],
  [240, 214, 255],
];

export const SWIRL_LEVELS = SWIRL_PALETTE.length;

/**
 * Energy field of the portal swirl at (x, y) on a w x h canvas.
 * `frame` is the loop frame index (0..FRAMES-1).
 *
 * The loop is seamless: the pattern is two-armed, so a half turn per loop maps
 * the spiral back onto itself (cos(theta*2 + pi) === cos(theta*2)).
 */
export function swirlEnergy(x: number, y: number, w: number, h: number, frame: number): number {
  const cx = (w - 1) / 2;
  const cy = (h - 1) / 2;
  const u = (x - cx) / (w / 2);
  const v = (y - cy) / (h / 2);
  const r = Math.hypot(u, v) / 1.42;

  const angle = Math.atan2(v, u);
  const spin = (Math.PI * frame) / 8;
  if (r > 1.30) return 0.1;

  // two spiral arms curling outwards around a bright core
  const theta = angle * 2 + spin - 3.0 * r;
  const band = 0.5 + 0.5 * Math.cos(theta);
  const arms = Math.pow(band, 2.6);
  const rim = smoothstep(0.55, 1.0, r);
  const core = Math.pow(Math.max(0, 1 - r / 0.30), 2.0);

  let e = 0.07 + 0.60 * arms * (1 - 0.5 * rim) + 0.46 * core;
  // slow drift so the surface reads as flowing rather than painted
  e += 0.07 * Math.sin(v * 3.2 - spin * 2 + r * 5) * (1 - rim);
  // fixed grain + a gentle sparkle that stays inside the loop
  const grain = hash2(x, y, 17);
  if (grain > 0.94) e += 0.16;
  else if (grain > 0.86) e += 0.06;
  e -= rim * 0.22;

  return e;
}

export function swirlLevel(x: number, y: number, w: number, h: number, frame: number): number {
  const e = swirlEnergy(x, y, w, h, frame);
  const lvl = Math.round(e * (SWIRL_LEVELS - 1));
  return lvl < 0 ? 0 : lvl > SWIRL_LEVELS - 1 ? SWIRL_LEVELS - 1 : lvl;
}
