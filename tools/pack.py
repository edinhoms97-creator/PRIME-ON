#!/usr/bin/env python3
"""Packs the final unsigned APK: resources from the apktool build + re-dexed classes.

Usage: pack.py <raw-apk> <dex-dir> <out-apk>

Uncompressed entries (resources.arsc in particular) are aligned on a 4-byte boundary,
which Android 11+ requires for apps targeting API 30+.
"""
import glob
import os
import re
import sys
import zipfile

ALIGN_EXTRA_ID = 0xD935  # same padding id used by zipalign


def dex_index(path):
    name = os.path.basename(path)
    return 0 if name == "classes.dex" else int(re.findall(r"\d+", name)[0])


def main(raw, dex_dir, out):
    dex_files = sorted(glob.glob(os.path.join(dex_dir, "classes*.dex")), key=dex_index)
    if not dex_files:
        raise SystemExit("[pack] no dex files in " + dex_dir)

    entries = []
    with zipfile.ZipFile(raw) as z:
        for info in z.infolist():
            name = info.filename
            if re.fullmatch(r"classes\d*\.dex", name):
                continue
            if name.startswith("META-INF/") and name.rsplit(".", 1)[-1] in ("SF", "RSA", "DSA", "EC"):
                continue
            if name.endswith("/"):
                continue
            entries.append((info, z.read(name)))

    for i, path in enumerate(dex_files):
        name = "classes.dex" if i == 0 else "classes%d.dex" % (i + 1)
        info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
        info.compress_type = zipfile.ZIP_DEFLATED
        info.external_attr = 0o644 << 16
        info.create_system = 3
        with open(path, "rb") as f:
            entries.append((info, f.read()))

    with zipfile.ZipFile(out, "w") as zout:
        for info, data in entries:
            info.flag_bits &= ~0x08  # no data descriptors
            if info.compress_type == zipfile.ZIP_STORED:
                offset = zout.fp.tell()
                remainder = (-(offset + 30 + len(info.filename.encode("utf-8")))) % 4
                info.extra = (b"\x35\xd9" + remainder.to_bytes(2, "little") + b"\x00" * remainder
                              if remainder else b"")
            else:
                info.extra = b""
            zout.writestr(info, data)

    with zipfile.ZipFile(out) as z:
        arsc = z.getinfo("resources.arsc")
        print("[pack] %s: %d entries, %d bytes" % (out, len(z.namelist()), os.path.getsize(out)))
        print("[pack] resources.arsc stored=%s" % (arsc.compress_type == zipfile.ZIP_STORED))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])
