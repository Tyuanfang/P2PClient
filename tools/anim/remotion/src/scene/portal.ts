import {PORTAL_FRAME_COUNT, portalRgb} from "./portalPixels";

/**
 * 原版下界传送门的样子：`nether_portal.png` 的 32 帧循环动画（每帧 50ms），
 * 16x16 的纹理在 32x48 的门内区域上平铺 2x3，没有漩涡。
 */
export const SWIRL_FRAMES = PORTAL_FRAME_COUNT;

export { portalRgb };
