#!/usr/bin/env python3
"""Draws the provisional PRIME ON logo and writes the launcher icons / TV banner.

Usage: make_logo.py <res-dir>

Everything is drawn with Pillow (no external assets): a blue gradient tile with a white
"play inside a power ring" mark, plus the "PRIME ON" wordmark for the TV banner.
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFont

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def bold_font(size):
    """DejaVu Sans Bold when the system has it (it is part of the GitHub runner image),
    otherwise Pillow's built-in font so the build never depends on a system package."""
    if os.path.exists(FONT_BOLD):
        return ImageFont.truetype(FONT_BOLD, size)
    return ImageFont.load_default()

TOP = (46, 77, 255)
BOTTOM = (10, 20, 102)
WHITE = (255, 255, 255, 255)
DARK = (11, 11, 16)

S = 1024  # supersampled canvas


def gradient(size, top=TOP, bottom=BOTTOM):
    img = Image.new("RGB", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x + y) / (2.0 * (size - 1))
            px[x, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
    return img


def mark(size, scale=1.0):
    """White ring with a gap at the top + play triangle, on a transparent canvas."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx = cy = size / 2.0
    r = size * 0.30 * scale
    w = int(size * 0.060 * scale)
    # ring: gap of 70 degrees centred at the top (-90 deg)
    start = -90 + 35
    end = 270 - 35
    d.arc([cx - r, cy - r, cx + r, cy + r], start, end, fill=WHITE, width=w)
    for angle in (start, end):
        ex = cx + r * math.cos(math.radians(angle))
        ey = cy + r * math.sin(math.radians(angle))
        d.ellipse([ex - w / 2, ey - w / 2, ex + w / 2, ey + w / 2], fill=WHITE)
    # play triangle (slightly shifted right so it looks centred)
    t = size * 0.115 * scale
    ox = cx + size * 0.015 * scale
    oy = cy + size * 0.02 * scale
    d.polygon([(ox - t * 0.80, oy - t), (ox - t * 0.80, oy + t), (ox + t, oy)], fill=WHITE)
    return img


def rounded_mask(size, radius):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return mask


def circle_mask(size):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    return mask


def legacy_icon():
    base = gradient(S).convert("RGBA")
    base.alpha_composite(mark(S))
    return base


def adaptive_foreground():
    return mark(S, scale=1.0)


def adaptive_background():
    return gradient(S).convert("RGBA")


def banner(width, height):
    # dark background with a dim blue gradient
    base = gradient(height).resize((width, height))
    dark = Image.new("RGB", (width, height), DARK)
    img = Image.blend(dark, base, 0.28)

    icon_px = int(height * 0.60)
    icon = legacy_icon().resize((icon_px, icon_px), Image.LANCZOS)
    icon.putalpha(rounded_mask(icon_px, int(icon_px * 0.22)))
    icon_x = int(height * 0.18)
    img.paste(icon, (icon_x, int((height - icon_px) / 2)), icon)

    d = ImageDraw.Draw(img)
    text_x = icon_x + icon_px + int(height * 0.16)
    available = width - text_x - int(height * 0.14)
    font_size = int(height * 0.30)
    while font_size > 8:
        font = bold_font(font_size)
        bbox = d.textbbox((0, 0), "PRIME ON", font=font)
        if bbox[2] - bbox[0] <= available:
            break
        font_size -= 2
    text_h = bbox[3] - bbox[1]
    d.text((text_x, (height - text_h) / 2 - bbox[1]), "PRIME ON", font=font, fill=WHITE)
    return img


def save(img, path, size):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out = img.resize(size, Image.LANCZOS) if img.size != size else img
    out.save(path, "PNG", optimize=True)


DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}


def main(res_dir):
    icon = legacy_icon()
    fg = adaptive_foreground()
    bg = adaptive_background()
    for name, factor in DENSITIES.items():
        px = int(round(48 * factor))
        d = os.path.join(res_dir, "mipmap-" + name)
        save(icon, os.path.join(d, "ic_launcher.png"), (px, px))
        round_icon = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        round_icon.paste(icon, (0, 0), circle_mask(S))
        save(round_icon, os.path.join(d, "ic_launcher_round.png"), (px, px))
        fpx = int(round(108 * factor))
        save(fg, os.path.join(d, "ic_launcher_foreground.png"), (fpx, fpx))
        save(bg, os.path.join(d, "ic_launcher_background.png"), (fpx, fpx))

    save(banner(640, 360), os.path.join(res_dir, "mipmap-xhdpi", "ic_banner.png"), (320, 180))
    save(banner(960, 540), os.path.join(res_dir, "mipmap-xxhdpi", "ic_banner.png"), (480, 270))

    adaptive = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
        '</adaptive-icon>\n'
    )
    v26 = os.path.join(res_dir, "mipmap-anydpi-v26")
    os.makedirs(v26, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(v26, name), "w", encoding="utf-8") as f:
            f.write(adaptive)


if __name__ == "__main__":
    main(sys.argv[1])
