"""Bakes the notice banner font: Galmuri at 3/4 GUI px per font pixel, the chat font's size (7.5).

BetterHud's own TTF parser gives a 14-row cell, which is 10.5 px at this size and blurs. Here the cell has 16 rows drawn
12 px high, so every edge stays hard.   py tools/notice_font.py   (from Kokonut_HUD)
-> common-resources/default/assets/notice/{hangul,etc}.png, default/texts/notice-font.yml, {notice,title}-widths.properties
"""
import json
from pathlib import Path

from fontTools.ttLib import TTFont
from PIL import Image, ImageFont

ROOT = Path(__file__).resolve().parent.parent / "common-resources"
TTF = ROOT / "default/fonts/galmuri11.ttf"
EM, ROWS, HEIGHT, BASELINE = 10, 16, 12, 12  # ROWS texture rows drawn HEIGHT px high; ink ends on row BASELINE - 1
HANGUL_ADVANCE = 8
RANGES = [(0x21, 0x7E), (0xA1, 0xFF), (0x2010, 0x2027), (0x2030, 0x203B), (0x2100, 0x2122), (0x2190, 0x21FF),
          (0x2200, 0x22FF), (0x2460, 0x2473), (0x25A0, 0x266F), (0x3001, 0x3015), (0x3131, 0x3163), (0x20A9, 0x20A9)]

font = ImageFont.truetype(str(TTF), EM, layout_engine=ImageFont.Layout.BASIC)
known = TTFont(TTF).getBestCmap()


def advance(width):
    return int(0.5 + width * HEIGHT / ROWS) + 1


def cell(char):
    raw, (left, top) = font.getmask2(char, mode="L", anchor="ls")
    if not raw.size[0] or not raw.size[1]:
        return None
    ink = Image.frombytes("L", raw.size, bytes(raw))
    box = ink.getbbox()
    if box is None:
        return None
    ink = ink.crop(box)
    x, y = max(0, left + box[0]), BASELINE + top + box[1]
    if set(ink.tobytes()) - {0, 255} or y < 0 or y + ink.height > ROWS:
        return None  # not on the pixel grid, or taller than the cell
    out = Image.new("L", (x + ink.width, ROWS))
    out.paste(ink, (x, y))
    return out


def sheet(name, chars, cols, width):
    if len(chars) % cols:
        raise ValueError(f"{name}: {len(chars)} characters do not fill rows of {cols}")
    alpha = Image.new("L", (cols * width, len(chars) // cols * ROWS))
    for i, char in enumerate(chars):
        alpha.paste(cells[char], (i % cols * width, i // cols * ROWS))
    image = Image.new("RGBA", alpha.size, "white")
    image.putalpha(alpha)
    image.save(ROOT / f"default/assets/notice/{name}.png", optimize=True)
    rows = ["".join(chars[i:i + cols]) for i in range(0, len(chars), cols)]
    return (f"    {name}:\n      file: notice/{name}.png\n      codepoints:\n"
            + "".join(f"        - {json.dumps(row, ensure_ascii=False)}\n" for row in rows))


cells = {}
for code in [c for a, b in RANGES for c in range(a, b + 1)] + list(range(0xAC00, 0xD7A4)):
    if code in known and (image := cell(chr(code))) is not None:
        cells[chr(code)] = image
hangul = [c for c in cells if "가" <= c <= "힣"]
assert len(hangul) == 11172
for char in hangul:  # every syllable advances 8 px, as in chat
    image = cells[char]
    if advance(image.width) < HANGUL_ADVANCE:
        width = next(w for w in range(image.width, 20) if advance(w) == HANGUL_ADVANCE)
        wide = Image.new("L", (width, ROWS))
        wide.paste(image)
        wide.putpixel((width - 1, BASELINE - 1), 1)  # counted as width, discarded by the text shader (alpha < 0.1)
        cells[char] = image = wide
    assert advance(image.width) == HANGUL_ADVANCE, char
blank = Image.new("L", (1, ROWS))  # BetterHud's own space is fixed at 4 px; this invisible one advances 2, as in chat
blank.putpixel((0, BASELINE - 1), 1)
cells["\u00a0"] = blank
etc = ["\u00a0"] + [c for c in cells if c not in set(hangul) and c != "\u00a0"]
rare = [c for c in etc if 0x2200 <= ord(c) <= 0x22FF or 0xC0 <= ord(c) <= 0xFF]
for char in rare[len(rare) - len(etc) % 16:] if len(etc) % 16 else []:  # full rows only
    etc.remove(char)

body = "".join(sheet(n, c, k, max(cells[x].width for x in c)) for n, c, k in (("hangul", hangul, 114), ("etc", etc, 16)))
(ROOT / "default/texts/notice-font.yml").write_text(
    "# 공지 배너 글꼴(채팅과 같은 갈무리 7.5). 생성: py tools/notice_font.py. 레이아웃에서 scale 0.75로 그려야 선명합니다.\n"
    "notice_font:\n  type: bitmap\n  chars:\n" + body, encoding="utf-8", newline="\n")
(ROOT / "notice-widths.properties").write_text(
    "# 공지 배너 글꼴의 글자 폭(GUI px). 한글은 모두 8. 생성: py tools/notice_font.py\n"
    + "".join(f"{ord(c):x}={advance(cells[c].width)}\n" for c in etc), encoding="utf-8", newline="\n")
(ROOT / "title-widths.properties").write_text(
    "# 같은 글꼴을 원래 크기(scale 1.0)로 그릴 때의 글자 폭: 입장 알림 제목. 한글은 모두 10. 생성: py tools/notice_font.py\n"
    + "".join(f"{ord(c):x}={cells[c].width + 1}\n" for c in etc), encoding="utf-8", newline="\n")
assert {cells[c].width + 1 for c in hangul} == {10}
ink = Image.new("L", (20, ROWS))
for char in hangul:
    ink.paste(255, (0, 0), cells[char].point(lambda a: 255 if a > 1 else 0))
print(len(hangul), len(etc), "hangul ink rows", ink.getbbox())
