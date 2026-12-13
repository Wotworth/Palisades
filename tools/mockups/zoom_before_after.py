#!/usr/bin/env python3
"""
Makes mockups/v2/v2-zoom-before-after.png: the same two pieces of version 2's phone-size wide tile,
enlarged four times, from the first version 2 (commit 78aa733, Chris, 13 Dec: "blocky and cartoon like"
when zoomed in) and from the sheet now in mockups/v2.

Run from the repository root after recording the mockups (NaturalMockupTest):
    python3 tools/mockups/zoom_before_after.py
Needs Pillow and git. The enlarging is plain bilinear, about what a tablet does when you pinch a picture.
"""
import io
import subprocess
from PIL import Image, ImageDraw, ImageFont

BEFORE_COMMIT = "78aa733"
SHEET = "mockups/v2/v1-v2-today.png"
OUT = "mockups/v2/v2-zoom-before-after.png"
ZOOM = 4
PIECE = (280, 120)
# (row of the sheet, label, where the piece starts on the tile)
PIECES = [
    (1, "13 Dec, 10:00 AM: the middle of the cliffs, in the Sun", (300, 180)),
    (4, "13 Dec, 3:45 PM: the left of the cliffs, the Sun about to go behind them", (60, 185)),
]


def version2_tiles(sheet):
    """The version 2 tiles of a 'through the day' sheet, top to bottom: found by their place in the layout."""
    px = sheet.load()
    w, h = sheet.size
    x_probe = w - 350  # inside the right-hand (version 2) column
    rows, start = [], None
    for y in range(h):
        lit = sum(px[x_probe, y]) > 30
        if lit and start is None:
            start = y
        if not lit and start is not None:
            if y - start > 100:
                rows.append((start, y))
            start = None
    y0 = rows[1][0] + 50
    xs = [x for x in range(w) if sum(px[x, y0]) > 30]
    right = xs[-1] + 1
    return [sheet.crop((right - 696, a, right, a + 342)) for a, _ in rows]


def main():
    old = Image.open(io.BytesIO(subprocess.check_output(["git", "show", f"{BEFORE_COMMIT}:{SHEET}"]))).convert("RGB")
    new = Image.open(SHEET).convert("RGB")
    before, after = version2_tiles(old), version2_tiles(new)
    light = ImageFont.truetype("app/src/main/res/font/selawik_light.ttf", 44)
    font = ImageFont.truetype("app/src/main/res/font/selawik_regular.ttf", 26)
    small = ImageFont.truetype("app/src/main/res/font/selawik_regular.ttf", 24)
    pw, ph = PIECE[0] * ZOOM, PIECE[1] * ZOOM
    pad = 30
    height = pad + 70 + 80 + len(PIECES) * (50 + 2 * (40 + ph + 14)) + pad
    out = Image.new("RGB", (pw + 2 * pad, height), (0, 0, 0))
    d = ImageDraw.Draw(out)
    y = pad
    d.text((pad, y), "Version 2 zoomed in four times: before and after", font=light, fill=(255, 255, 255))
    y += 70
    d.text((pad, y), "The same pieces of the phone-size wide tile (280 by 120 of its 696 by 342 pixels), enlarged four times.", font=small, fill=(187, 187, 187))
    y += 80
    for row, label, (x0, y0) in PIECES:
        d.text((pad, y), label, font=font, fill=(255, 255, 255))
        y += 50
        for name, tiles in (("Before: the first version 2", before), ("After: redrawn at true scale", after)):
            d.text((pad, y), name, font=small, fill=(187, 187, 187))
            y += 40
            piece = tiles[row].crop((x0, y0, x0 + PIECE[0], y0 + PIECE[1])).resize((pw, ph), Image.BILINEAR)
            out.paste(piece, (pad, y))
            y += ph + 14
    out.save(OUT, optimize=True)
    print(OUT, out.size)


if __name__ == "__main__":
    main()
