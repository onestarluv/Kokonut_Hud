"""Notice banner panels: a black strip fading out to both sides with a thin line above and below.

The line is white and the strip black, so the layout's colour tints only the line (공지 orange, 경고 red).
py tools/notice_panel.py   (from Kokonut_HUD) -> common-resources/default/assets/notice/panel_<width>_<lines>.png
"""
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "common-resources/default/assets/notice"
WIDTHS, HEIGHTS, FADE = (128, 192, 256), {1: 28, 2: 38, 3: 48}, 40  # a glyph cannot be wider than 256 px
STRIP, LINE = 150, 235

for width in WIDTHS:
    for lines, height in HEIGHTS.items():
        image = Image.new("RGBA", (width, height))
        for x in range(width):
            edge = min(x, width - 1 - x)
            fade = min(1, (edge + 1) / FADE)
            fade = fade * fade * (3 - 2 * fade)
            for y in range(height):
                line = y in (0, height - 1)
                level = max(1, round((LINE if line else STRIP) * fade))  # never 0: BetterHud trims empty columns
                image.putpixel((x, y), (255, 255, 255, level) if line else (0, 0, 0, level))
        image.save(OUT / f"panel_{width}_{lines}.png", optimize=True)
