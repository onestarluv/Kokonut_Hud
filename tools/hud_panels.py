"""Panels behind the location card, the notice card, the system message, the warning and the skill card, in the look of the menus (menu/style/Skin).

A panel is written as text: an edge bar, dark pieces of 64, 32 .. 1 px and, for the cards, a 64 px tail that fades to the
right. HudPanel.kt joins the pieces so that the panel is exactly as wide as its text needs. The bar is white; its colour
comes from the text. One sheet row per height.   py tools/hud_panels.py   (from Kokonut_HUD)
-> common-resources/default/assets/panel/{location,notice,system,skill,skill_bar,warning,warning_sign}.png, default/texts/panel-font.yml
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "common-resources/default"
SHADE, CELL = (10, 17, 24), 64
WARNING_SHADE = (58, 14, 16)
PIECES = (64, 32, 16, 8, 4, 2, 1)
LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
# name: (heights, opacity, opacity at the end of the tail, True = stands on the cell's bottom edge)
SHEETS = {"location": ((20, 31), 0.80, 0.12, False), "notice": ((27, 37, 47), 0.82, 0.45, False),
          "system": ((16, 26, 36, 46), 0.80, None, True), "skill": ((19,), 0.80, 0.12, False),
          "warning": ((16, 26, 36, 46), 0.85, None, True)}
# The sign at the left of a warning, centred on a panel of each height. The gaps show the panel.
SIGN = ("     ##     ", "    ####    ", "    ####    ", "   ##  ##   ", "   ##  ##   ",
        "  ###  ###  ", "  ########  ", " ####  #### ", " ########## ", "############")
GAUGE = (255, 64)  # opacity of the filled part and of the rest, 2 px high


def ease(t):
    return t * t * (3 - 2 * t)


yml = "# HUD 판 조각(왼쪽 선 · 바탕 64~1px · 옅어지는 끝). HudPanel.kt가 글자 폭에 맞춰 이어 붙입니다. 생성: py tools/hud_panels.py\n"
for name, (heights, alpha, end, bottom) in SHEETS.items():
    columns, cell = 2 + len(PIECES), max(heights)
    shade = WARNING_SHADE if name == "warning" else SHADE
    sheet = Image.new("RGBA", (columns * CELL, cell * len(heights)))
    for row, height in enumerate(heights):
        top = row * cell + (cell - height if bottom else 0)
        dark = shade + (round(alpha * 255),)
        sheet.paste((255, 255, 255, 255), (0, top, 2, top + height))
        for i, width in enumerate(PIECES, 1):
            sheet.paste(dark, (i * CELL, top, i * CELL + width, top + height))
        if end is not None:
            for x in range(CELL):
                level = round((alpha + (end - alpha) * ease((x + 1) / CELL)) * 255)
                assert level >= 27  # the text shader drops anything fainter
                left = (columns - 1) * CELL + x
                sheet.paste(SHADE + (level,), (left, top, left + 1, top + height))
        else:
            sheet.paste(dark, ((columns - 1) * CELL, top, columns * CELL, top + height))  # unused
    (ROOT / "assets/panel").mkdir(parents=True, exist_ok=True)
    sheet.save(ROOT / f"assets/panel/{name}.png", optimize=True)
    yml += f"{name}_panel_font:\n  type: bitmap\n  chars:\n    pieces:\n      file: panel/{name}.png\n      codepoints:\n"
    yml += "".join(f'        - "{LETTERS[r * columns:(r + 1) * columns]}"\n' for r in range(len(heights)))
sheet = Image.new("RGBA", (len(PIECES) * CELL, 2 * len(GAUGE)))
for row, level in enumerate(GAUGE):
    for i, width in enumerate(PIECES):
        sheet.paste((255, 255, 255, level), (i * CELL, row * 2, i * CELL + width, row * 2 + 2))
sheet.save(ROOT / "assets/panel/skill_bar.png", optimize=True)
yml += "skill_bar_font:\n  type: bitmap\n  chars:\n    pieces:\n      file: panel/skill_bar.png\n      codepoints:\n"
yml += "".join(f'        - "{LETTERS[r * len(PIECES):(r + 1) * len(PIECES)]}"\n' for r in range(len(GAUGE)))
heights = SHEETS["warning"][0]
sheet = Image.new("RGBA", (len(SIGN[0]) * len(heights), max(heights)))
for i, height in enumerate(heights):
    for y, row in enumerate(SIGN, max(heights) - height + (height - len(SIGN)) // 2):
        for x, dot in enumerate(row, i * len(SIGN[0])):
            if dot == "#":
                sheet.putpixel((x, y), (255, 255, 255, 255))
sheet.save(ROOT / "assets/panel/warning_sign.png", optimize=True)
yml += "warning_sign_font:\n  type: bitmap\n  chars:\n    pieces:\n      file: panel/warning_sign.png\n      codepoints:\n"
yml += f'        - "{LETTERS[:len(heights)]}"\n'
(ROOT / "texts/panel-font.yml").write_text(yml, encoding="utf-8", newline="\n")
