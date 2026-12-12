#!/usr/bin/env python3
"""Cuts the white background off the item pictures: android/app/src/main/assets/artikel/*.webp get an alpha channel.

    python3 scripts/artikel-freistellen.py [name ...]

Only white that connects to the edge goes (flood fill), so white parts of a product (milk, eggs, flour) stay.
Pictures that already have transparency are skipped, so run it after every `artikel-bilder.py`.
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ASSETS = Path(__file__).resolve().parent.parent / "android/app/src/main/assets/artikel"
SENTINEL = (255, 0, 255)
THRESH = 22


def cut(path: Path) -> bool:
    src = Image.open(path)
    if src.mode == "RGBA" and src.getchannel("A").getextrema()[0] < 250:
        return False
    im = src.convert("RGB")
    w, h = im.size
    work = im.copy()
    for p in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1), (w // 2, 0), (w // 2, h - 1), (0, h // 2), (w - 1, h // 2)]:
        if work.getpixel(p) != SENTINEL and sum(work.getpixel(p)) > 720:
            ImageDraw.floodfill(work, p, SENTINEL, thresh=THRESH)
    r, g, b = work.split()
    # Background = exactly the sentinel colour; the picture is opaque everywhere else.
    bg = ImageChops.darker(ImageChops.darker(r.point(lambda v: 255 if v > 250 else 0), b.point(lambda v: 255 if v > 250 else 0)),
                           g.point(lambda v: 255 if v < 5 else 0))
    mask = bg.point(lambda v: 255 - v).filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))
    out = im.convert("RGBA")
    out.putalpha(mask)
    out.save(path, quality=88, method=6)
    return True


if __name__ == "__main__":
    files = [ASSETS / f"{n}.webp" for n in sys.argv[1:]] or sorted(ASSETS.glob("*.webp"))
    done = sum(cut(f) for f in files)
    print(f"{done} cut, {len(files) - done} already transparent")
