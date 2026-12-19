"""把 Remotion 渲染出来的帧序列拼成 P2PC 的 sprite sheet，并同步 manifest。

工作流：
    cd tools/anim/remotion
    npx remotion render src/index.ts P2PCPortalBuild --sequence --image-format=png --output=frames/portal_build
    npx remotion render src/index.ts P2PCPortalSwirl --sequence --image-format=png --output=frames/portal_swirl
    python ../stitch_remotion.py

帧文件由 Remotion 命名为 element-XX.png，按名字排序即帧序。
"""

from __future__ import annotations

import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]  # p2pc-next
REMOTION = Path(__file__).resolve().parent / "anim" / "remotion"
ANIM = ROOT / "src" / "main" / "resources" / "assets" / "p2pc" / "textures" / "anim"

# (帧目录, 帧宽, 帧高, 输出文件名, 帧数, 每帧毫秒)
JOBS = [
    ("portal_build", 64, 80, "portal_build.png", 20, 60),
    ("portal_swirl", 32, 48, "portal_swirl.png", 32, 50),
]

CHANNELS = "RGBA"


def load_frames(folder: str, frame_w: int, frame_h: int, expected: int) -> list[Image.Image]:
    files = sorted((REMOTION / "frames" / folder).glob("*.png"))
    if len(files) != expected:
        raise SystemExit(f"{folder}: 需要 {expected} 帧，实际 {len(files)} 帧")
    frames = []
    for path in files:
        image = Image.open(path).convert(CHANNELS)
        if image.size != (frame_w, frame_h):
            raise SystemExit(f"{path.name}: 尺寸 {image.size} != {(frame_w, frame_h)}")
        frames.append(image)
    return frames


def stitch(frames: list[Image.Image], frame_w: int, frame_h: int) -> Image.Image:
    sheet = Image.new(CHANNELS, (frame_w * len(frames), frame_h), (0, 0, 0, 0))
    for index, frame in enumerate(frames):
        sheet.paste(frame, (index * frame_w, 0))
    return sheet


def main() -> None:
    MANIFEST = ANIM / "manifest.json"
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    by_file = {entry["file"]: entry for entry in manifest["sheets"]}

    for folder, frame_w, frame_h, out_name, frames_count, frame_ms in JOBS:
        frames = load_frames(folder, frame_w, frame_h, frames_count)
        sheet = stitch(frames, frame_w, frame_h)
        out = ANIM / out_name
        sheet.save(out)
        entry = by_file[out_name]
        entry["frames"] = frames_count
        entry["frameMs"] = frame_ms
        print(f"{out_name:18s} {sheet.size} frames={frames_count} frameMs={frame_ms} -> {out}")

    MANIFEST.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("manifest updated:", MANIFEST)


if __name__ == "__main__":
    main()
