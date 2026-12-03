#!/usr/bin/env python3
"""Draws the launcher icon and writes every asset the app needs.

Design (from the project's own mockup): bright blue background, outlined Star of David on top, a small white calendar page
with four binder rings, a darker weekday band and one dark date cell with the Hebrew letters of the day written with plain
strokes (no font, so there is nothing to license). Everything is on a 108 unit canvas like an Android adaptive icon: the art
stays inside the 72 unit centre area (18..90).

Run:  python tools/make_icon.py        (needs Pillow)
Writes: app/src/main/res/drawable-*dpi/ic_launcher_foreground.png, ic_launcher_monochrome.png,
        app/src/main/res/values/ic_launcher_background.xml, mipmap-anydpi-v26/ic_launcher.xml,
        docs/play-store-icon-512.png
"""
import math
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
BG, STAR, BAND, PAGE, RING, HOLE, CELL = "#1982dd", "#0d4fb0", "#1f6fc4", "#f7f8fa", "#a1a1a3", "#4b4b4b", "#1b2a44"
BIG = 1728  # drawing size in pixels (16 px per unit), shrunk for each density
K = BIG / 108.0


def p(v):
    return v * K


def rrect(d, x0, y0, x1, y1, r, fill):
    d.rounded_rectangle([p(x0), p(y0), p(x1), p(y1)], radius=p(r), fill=fill)


def polyline(d, pts, width, fill):
    """Line with round caps and joints."""
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        d.line([p(x0), p(y0), p(x1), p(y1)], fill=fill, width=int(p(width)))
    for x, y in pts:
        r = p(width) / 2
        d.ellipse([p(x) - r, p(y) - r, p(x) + r, p(y) + r], fill=fill)


def curve(p0, p1, p2, n=14):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0], (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1])
            for t in [i / n for i in range(n + 1)]]


def star(d, color):
    cx, cy, r = 54, 28, 7
    w, b = r * 0.866, r * 0.5
    for tri in ([(cx, cy - r), (cx + w, cy + b), (cx - w, cy + b), (cx, cy - r)], [(cx, cy + r), (cx - w, cy - b), (cx + w, cy - b), (cx, cy + r)]):
        polyline(d, tri, 1.8, color)


def page(d, page_color, ring_color, hole_color):
    rrect(d, 25, 41.5, 83, 85.5, 8, page_color)
    for x in (35, 45.5, 62.5, 73):
        rrect(d, x - 2.5, 33, x + 2.5, 48, 2.5, ring_color)
        r = 3.1
        d.ellipse([p(x - r), p(47.6 - r), p(x + r), p(47.6 + r)], fill=hole_color)


def letters(d, color):
    """The Hebrew day "ט״ו" (15) in plain strokes: tet on the right, gershayim, vav on the left."""
    w = 3.0
    # tet: left arm, round bowl, right arm that bends over to the left at the top
    tet = [(57.8, 67.8), (57.8, 75)] + curve((57.8, 75), (57.8, 80), (62.1, 80))[1:] + curve((62.1, 80), (66.4, 80), (66.4, 75))[1:] + [(66.4, 70.6)]         + curve((66.4, 70.6), (66.4, 67.2), (62.2, 67.2))[1:]
    polyline(d, tet, w, color)
    polyline(d, [(52.6, 67), (51.6, 70.8)], 2.0, color)  # gershayim
    polyline(d, [(55.2, 67), (54.2, 70.8)], 2.0, color)
    polyline(d, [(44.5, 67), (44.5, 79)], w, color)  # vav
    polyline(d, [(40.6, 67), (44.5, 67)], w, color)


def art(background=True):
    img = Image.new("RGBA", (BIG, BIG), BG if background else (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    star(d, STAR)
    page(d, PAGE, RING, HOLE)
    rrect(d, 29.5, 50.5, 78.5, 59.5, 2.2, BAND)
    rrect(d, 44.5, 53.6, 63.5, 56.4, 1.4, "#ffffff")  # abstract weekday label
    rrect(d, 29.5, 62, 78.5, 83, 4.5, CELL)
    letters(d, "#ffffff")
    return img


def mono():
    """Single-colour silhouette for themed icons (Android 13+): page, star and date cell as one shape."""
    img = Image.new("RGBA", (BIG, BIG), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    star(d, "#000000")
    rrect(d, 25, 41.5, 83, 85.5, 8, "#000000")
    for x in (35, 45.5, 62.5, 73):
        rrect(d, x - 2.5, 33, x + 2.5, 48, 2.5, "#000000")
    # cut the details out so the shape still reads as a calendar
    cut = Image.new("L", (BIG, BIG), 0)
    cd = ImageDraw.Draw(cut)
    rrect(cd, 29.5, 50.5, 78.5, 59.5, 2.2, 255)
    rrect(cd, 29.5, 62, 78.5, 83, 4.5, 255)
    cut_img = Image.new("RGBA", (BIG, BIG), (0, 0, 0, 0))
    alpha = img.getchannel("A")
    alpha.paste(0, mask=cut)
    cut_img.putalpha(alpha)
    d2 = ImageDraw.Draw(cut_img)
    letters(d2, "#000000")
    return cut_img


def save(img, size, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.resize((size, size), Image.LANCZOS).save(path, optimize=True)


def main():
    fg, mn, full = art(background=False), mono(), art(background=True)
    for name, px in (("mdpi", 108), ("hdpi", 162), ("xhdpi", 216), ("xxhdpi", 324), ("xxxhdpi", 432)):
        save(fg, px, os.path.join(RES, "drawable-" + name, "ic_launcher_foreground.png"))
        save(mn, px, os.path.join(RES, "drawable-" + name, "ic_launcher_monochrome.png"))
    os.makedirs(os.path.join(RES, "values"), exist_ok=True)
    with open(os.path.join(RES, "values", "ic_launcher_background.xml"), "w", encoding="utf-8", newline="\n") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">%s</color>\n</resources>\n' % BG)
    os.makedirs(os.path.join(RES, "mipmap-anydpi-v26"), exist_ok=True)
    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n</adaptive-icon>\n')
    for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(RES, "mipmap-anydpi-v26", n), "w", encoding="utf-8", newline="\n") as f:
            f.write(adaptive)
    # Play Store icon: the same art, full square, no rounded corners or shadow (the store rounds it)
    save(full, 512, os.path.join(ROOT, "docs", "play-store-icon-512.png"))
    print("icon assets written")


if __name__ == "__main__":
    main()
