#!/usr/bin/env python3
"""Checks that a build result is one installable APK and not an XAPK / APKS / APKM bundle.

Usage: check_apk.py <apk> [--aapt2 <path>]

The check is deliberately strict, because a TV box installer that cannot recognise the
file as a plain APK offers to "install XAPK" instead:

  * the file is a valid zip that starts with PK\\x03\\x04
  * it contains AndroidManifest.xml (binary XML), resources.arsc and classes.dex
  * it contains no nested .apk/.xapk/.apks/.apkm and no manifest.json / info.json
  * every dex is DEX 039 (Android 9+)
  * resources.arsc is stored and every stored entry starts on a 4-byte boundary
  * aapt2 reports package com.primeon.app, minSdk 28 and the HomeActivity launcher
  * the HTML view (assets/web/prime-on.html) is bundled whole and WebActivity is declared
"""
import os
import re
import struct
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BUNDLE_SUFFIXES = (".apk", ".xapk", ".apks", ".apkm")
BUNDLE_FILES = ("manifest.json", "info.json")


def fail(message):
    print("FAIL: " + message)
    sys.exit(1)


def stored_offsets(path):
    """(name, data offset) of every STORED entry, read from the central directory."""
    with open(path, "rb") as f:
        data = f.read()
    eocd = data.rfind(b"PK\x05\x06")
    if eocd < 0:
        fail("no end-of-central-directory record")
    _sig, _disk, _cd_disk, _here, total, _size, cd_off, _len = struct.unpack_from("<IHHHHIIH", data, eocd)
    out = []
    pos = cd_off
    for _ in range(total):
        fields = struct.unpack_from("<IHHHHHHIIIHHHHHII", data, pos)
        if fields[0] != 0x02014B50:
            fail("damaged central directory")
        comp, fnl, exl, cml, off = fields[4], fields[10], fields[11], fields[12], fields[16]
        name = data[pos + 46:pos + 46 + fnl].decode("utf-8", "replace")
        if comp == 0:
            name_len, extra_len = struct.unpack_from("<HH", data, off + 26)
            out.append((name, off + 30 + name_len + extra_len))
        pos += 46 + fnl + exl + cml
    return out


def main():
    args = sys.argv[1:]
    if not args:
        fail("usage: check_apk.py <apk> [--aapt2 <path>]")
    apk = args[0]
    aapt2 = args[args.index("--aapt2") + 1] if "--aapt2" in args else os.path.join(ROOT, ".toolchain", "aapt2")
    if not os.path.isfile(apk):
        fail("file not found: " + apk)

    with open(apk, "rb") as f:
        if f.read(4) != b"PK\x03\x04":
            fail("not a zip file (does not start with PK\\x03\\x04)")

    with zipfile.ZipFile(apk) as z:
        broken = z.testzip()
        if broken:
            fail("corrupted zip entry: " + broken)
        names = z.namelist()
        for name in names:
            low = name.lower()
            if low.endswith(BUNDLE_SUFFIXES):
                fail("bundle, not a single APK: contains " + name)
            if low in BUNDLE_FILES:
                fail("bundle, not a single APK: contains " + name)
        for required in ("AndroidManifest.xml", "resources.arsc", "classes.dex"):
            if required not in names:
                fail("missing " + required)
        if z.read("AndroidManifest.xml")[:4] != b"\x03\x00\x08\x00":
            fail("AndroidManifest.xml is not binary XML")
        if z.getinfo("resources.arsc").compress_type != zipfile.ZIP_STORED:
            fail("resources.arsc is compressed (Android 11+ refuses such APKs)")
        dexes = sorted(n for n in names if re.fullmatch(r"classes\d*\.dex", n))
        page = "assets/web/prime-on.html"
        if page not in names:
            fail("missing " + page + " (the HTML view)")
        data = z.read(page)
        if not data.startswith(b"<!DOCTYPE html>") or b"</html>" not in data[-64:]:
            fail(page + " is not the complete HTML view")
        for dex in dexes:
            if z.read(dex)[:8] != b"dex\n039\x00":
                fail(dex + " is not DEX 039 (Android 9+)")

    for name, offset in stored_offsets(apk):
        if offset % 4:
            fail("stored entry %s is not 4-byte aligned (offset %d)" % (name, offset))

    if not os.path.isfile(aapt2):
        fail("aapt2 not found: " + aapt2)
    result = subprocess.run([aapt2, "dump", "badging", apk], capture_output=True, text=True)
    badging = result.stdout
    package = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging)
    if not package or package.group(1) != "com.primeon.app":
        fail("unexpected package name")
    sdk = re.search(r"sdkVersion:'(\d+)'", badging)
    if not sdk or int(sdk.group(1)) != 28:
        fail("minSdk is not 28")
    if "com.primeon.app.ui.HomeActivity" not in badging:
        fail("HomeActivity is not a launcher activity")
    if "native-code" in badging:
        fail("unexpected native code")
    tree = subprocess.run([aapt2, "dump", "xmltree", apk, "--file", "AndroidManifest.xml"],
                          capture_output=True, text=True).stdout
    if "com.primeon.app.ui.WebActivity" not in tree:
        fail("WebActivity (the HTML view) is not declared in the manifest")

    print("OK: %s" % apk)
    print("    %d bytes, %d entries, %d dex, package %s %s (%s), minSdk 28"
          % (os.path.getsize(apk), len(names), len(dexes), package.group(1), package.group(3), package.group(2)))


if __name__ == "__main__":
    main()
