#!/usr/bin/env python3
"""Converts the web fonts of the reference theme (woff2) into the TTFs bundled in the app.

Usage: fonts.py <dir-with-woff2> <output-dir>

The Latin subsets of the Fontsource packages are used:

    @fontsource/inter       300 400 500 600 700 800
    @fontsource/cinzel      500
    @fontsource/oswald      700
    @fontsource/montserrat  300 400 500 700 800

Android loads the files directly (Typeface.createFromAsset), so only the outlines matter,
but the name table is rewritten as well: the Fontsource files all claim to be "Regular" of
a family such as "Montserrat Thin", which confuses every tool that looks at the family.

Needs fontTools and brotli (pip install fonttools brotli).
"""
import os
import sys

from fontTools.ttLib import TTFont

# file stem -> (family, subfamily, typographic family, typographic subfamily)
NAMES = {
    "inter-300": ("Inter Light", "Regular", "Inter", "Light"),
    "inter-400": ("Inter", "Regular", "Inter", "Regular"),
    "inter-500": ("Inter Medium", "Regular", "Inter", "Medium"),
    "inter-600": ("Inter SemiBold", "Regular", "Inter", "SemiBold"),
    "inter-700": ("Inter", "Bold", "Inter", "Bold"),
    "inter-800": ("Inter ExtraBold", "Regular", "Inter", "ExtraBold"),
    "cinzel-500": ("Cinzel Medium", "Regular", "Cinzel", "Medium"),
    "oswald-700": ("Oswald", "Bold", "Oswald", "Bold"),
    "montserrat-300": ("Montserrat Light", "Regular", "Montserrat", "Light"),
    "montserrat-400": ("Montserrat", "Regular", "Montserrat", "Regular"),
    "montserrat-500": ("Montserrat Medium", "Regular", "Montserrat", "Medium"),
    "montserrat-700": ("Montserrat", "Bold", "Montserrat", "Bold"),
    "montserrat-800": ("Montserrat ExtraBold", "Regular", "Montserrat", "ExtraBold"),
}


def rename(font, family, subfamily, typo_family, typo_subfamily):
    full = family if subfamily == "Regular" else family + " " + subfamily
    ps = (typo_family + "-" + typo_subfamily).replace(" ", "")
    values = {
        1: family,
        2: subfamily,
        3: full + ";PRIME-ON",
        4: full,
        6: ps,
        16: typo_family,
        17: typo_subfamily,
    }
    name = font["name"]
    for record in list(name.names):
        if record.nameID in values:
            record.string = values[record.nameID]
    # make sure every platform carries the new names
    for name_id, value in values.items():
        name.setName(value, name_id, 3, 1, 0x409)
        name.setName(value, name_id, 1, 0, 0)


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    src, dst = sys.argv[1], sys.argv[2]
    os.makedirs(dst, exist_ok=True)
    total = 0
    for stem, names in sorted(NAMES.items()):
        path = os.path.join(src, stem + ".woff2")
        if not os.path.exists(path):
            print("missing", path)
            continue
        font = TTFont(path)
        font.flavor = None  # woff2 -> plain TrueType
        rename(font, *names)
        out = os.path.join(dst, stem + ".ttf")
        font.save(out)
        total += os.path.getsize(out)
        print("%-18s %7d bytes" % (stem, os.path.getsize(out)))
    print("total %d bytes" % total)


if __name__ == "__main__":
    main()
