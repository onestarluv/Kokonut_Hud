"""Lays the pictures HudCardsTest draws (bootstrap/bukkit/build/hud-preview) over a screenshot, with the currency band and a
plain hotbar.   py tools/hud_preview.py [screenshot]   (from Kokonut_HUD, after gradlew :bootstrap:bukkit:test) -> hud-preview.png
"""
import sys
from pathlib import Path

from PIL import Image

ROOT, SCALE, W, H = Path(__file__).resolve().parent.parent, 4, 480, 270
size = (W * SCALE, H * SCALE)
if len(sys.argv) > 1:
    shot = Image.open(sys.argv[1]).convert("RGBA")
    width = int(shot.width * 0.62)
    top = int(shot.height * 0.06)
    back = shot.crop((0, top, width, top + width * H // W)).resize(size)
else:
    back = Image.new("RGBA", size, (96, 120, 88, 255))
hotbar = Image.new("RGBA", (182, 22), (20, 20, 20, 255))
for slot in range(9):
    hotbar.paste((95, 95, 95, 160), (1 + slot * 20 + 1, 2, slot * 20 + 20, 20))
out = Image.new("RGB", (size[0], size[1] * 2 + 8), (20, 20, 20))
band = Image.open(ROOT / "common-resources/default/assets/currency/bar.png").convert("RGBA")
for i in (1, 2):
    screen = back.copy()
    for image, at in ((band, (0, 4)), (hotbar, (W // 2 - 91, H - 22))):
        screen.alpha_composite(image.resize((image.width * SCALE, image.height * SCALE), 0), (at[0] * SCALE, at[1] * SCALE))
    screen.alpha_composite(Image.open(ROOT / f"bootstrap/bukkit/build/hud-preview/{i}.png").convert("RGBA"))
    out.paste(screen.convert("RGB"), (0, (i - 1) * (size[1] + 8)))
out.save(ROOT / "hud-preview.png", optimize=True)
