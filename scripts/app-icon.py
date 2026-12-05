#!/usr/bin/env python3
"""App icon: a Swiss shopping trolley ("Poschtiwägeli"), drawn here as vector shapes.

    python3 scripts/app-icon.py

Writes the adaptive icon foreground and the progress trolley (Android) and mockups/bilder/icon.png
(source of the release asset icon.png). Needs macOS `sips` and Pillow.
"""
import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
FOREGROUND = ROOT / "android/app/src/main/res/drawable-nodpi/ic_launcher_art.png"
ICON = ROOT / "mockups/bilder/icon.png"
WEB = ROOT / "server/web/icons"  # home screen icons of the web app
LOGO = ROOT / "android/app/src/main/res/drawable-nodpi/logo.png"  # shown inside the app
TROLLEY = ROOT / "android/app/src/main/res/drawable-nodpi/wagen.png"
TROLLEY_NIGHT = ROOT / "android/app/src/main/res/drawable-night-nodpi/wagen.png"

BACKGROUND = "#0F5F63"  # same as ic_background in values/themes.xml
BAG, FLAP = "#8FD9C4", "#62BFA7"  # mint, like the palette "bright and petrol"
GREEN, GREEN_DARK = "#6FA34A", "#55823A"
WHITE, CREAM = "#FFFFFF", "#FFF6E8"
BREAD, CRUST = "#E2A04A", "#B9772B"


def leaf(x, y, angle, length, colour):
    a, b, c = length * 0.32, length * 0.28, length * 0.78
    return (
        f'<path transform="translate({x} {y}) rotate({angle})" fill="{colour}" '
        f'd="M0 0 C {a} {-b}, {length * 0.30} {-c}, 0 {-length} '
        f'C {-length * 0.30} {-c}, {-a} {-b}, 0 0 Z"/>'
    )


def trolley(line=WHITE, hub=BACKGROUND):
    """`line` colours handle, wheel and stand, `hub` the middle of the wheel."""
    body = "".join([
        leaf(455, 372, -34, 160, GREEN_DARK),
        leaf(465, 372, -6, 185, GREEN),
        leaf(478, 376, 24, 150, GREEN_DARK),
        # bread
        f'<path d="M545 385 L610 245 Q640 205 680 228 Q712 252 695 295 L615 390 Z" fill="{BREAD}"/>',
        f'<path d="M625 262 l38 22 M603 305 l38 22" stroke="{CRUST}" stroke-width="12" stroke-linecap="round" fill="none"/>',
        # frame and handle
        f'<path d="M660 700 L742 262 Q748 232 780 232 L812 232" stroke="{line}" stroke-width="34" '
        'stroke-linecap="round" stroke-linejoin="round" fill="none"/>',
        # bag with flap
        f'<path d="M350 360 L690 360 Q716 360 712 388 L666 700 Q662 724 638 724 L376 724 Q352 724 350 700 '
        f'L322 388 Q320 360 350 360 Z" fill="{BAG}"/>',
        f'<path d="M322 388 Q320 360 350 360 L690 360 Q716 360 712 388 L702 456 L330 456 Z" fill="{FLAP}"/>',
        f'<rect x="478" y="436" width="76" height="46" rx="23" fill="{CREAM}"/>',
        # wheel and stand
        f'<circle cx="640" cy="742" r="72" fill="{line}"/>',
        f'<circle cx="640" cy="742" r="26" fill="{hub}"/>',
        f'<path d="M388 724 L362 806" stroke="{line}" stroke-width="30" stroke-linecap="round" fill="none"/>',
    ])
    # Centred and scaled so that everything stays inside the adaptive icon's safe zone.
    return f'<g transform="translate(512 512) scale(0.76) translate(-562 -505)">{body}</g>'


def render(folder, **colours):
    """The drawing on a transparent 1728 px square (= 108 dp of the adaptive icon)."""
    svg, png = Path(folder) / "icon.svg", Path(folder) / "icon.png"
    svg.write_text(
        '<svg xmlns="http://www.w3.org/2000/svg" width="1728" height="1728" viewBox="0 0 1024 1024">'
        f"{trolley(**colours)}</svg>"
    )
    subprocess.run(["sips", "-s", "format", "png", str(svg), "--out", str(png)], check=True, capture_output=True)
    return Image.open(png).convert("RGBA")


def cut_out(art):
    """Only the trolley, on a transparent square: it rolls along the progress bar."""
    art = art.crop(art.getbbox())
    side = max(art.size)
    square = Image.new("RGBA", (side, side))
    square.alpha_composite(art, ((side - art.width) // 2, side - art.height))
    return square.resize((128, 128), Image.LANCZOS)


def main():
    with tempfile.TemporaryDirectory() as folder:
        art = render(folder)
        on_light = render(folder, line=BACKGROUND, hub=WHITE)

    # Dark handle and wheel on the light card, white ones in dark mode.
    cut_out(on_light).save(TROLLEY, optimize=True)
    cut_out(art).save(TROLLEY_NIGHT, optimize=True)

    art.resize((432, 432), Image.LANCZOS).save(FOREGROUND, optimize=True)

    # icon.png shows what a launcher shows: the central 72 of 108 dp, with rounded corners.
    edge = art.width * 18 // 108
    full = Image.new("RGBA", art.size, BACKGROUND)
    full.alpha_composite(art)
    visible = full.crop((edge, edge, art.width - edge, art.height - edge)).resize((1200, 1200), Image.LANCZOS)
    mask = Image.new("L", (4800, 4800), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 4799, 4799), radius=1056, fill=255)
    # iOS rounds the corners itself and wants the square filled.
    for size in (180, 192, 512):
        visible.resize((size, size), Image.LANCZOS).convert("RGB").save(WEB / f"icon-{size}.png", optimize=True)
    visible.putalpha(mask.resize((1200, 1200), Image.LANCZOS))
    visible.save(ICON, optimize=True)
    visible.resize((192, 192), Image.LANCZOS).save(LOGO, optimize=True)


if __name__ == "__main__":
    main()
