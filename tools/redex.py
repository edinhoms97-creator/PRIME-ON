#!/usr/bin/env python3
"""Re-dexes an APK with D8 and adds the PRIME ON dex.

Usage: redex.py <raw-apk> <app-dex> <out-dir>

The reference APK ships DEX 039 with default interface methods, which needs Android 9 (API 28).
D8 runs with --min-api 28 so the result is one consistent set of DEX 039 files.

Android 5..8 is not an option for this code base: with --min-api 21 D8 dies in an internal
NullPointerException (com.android.tools.r8.graph.e6.H1) while desugaring the R8 default-method
accessors of the reference dex files.
"""
import glob
import os
import re
import shutil
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)

JAVA = os.path.join(ROOT, ".toolchain", "py", "jdk4py", "java-runtime", "bin", "java")
D8_JAR = os.path.join(ROOT, ".toolchain", "jadxmcp", "jadx-mcp.jar")
LIB = os.path.join(ROOT, ".toolchain", "android-sdk", "android-28.jar")
MIN_API = "28"
DEX_VERSION = b"039"


def main(raw, app_dex, out_dir):
    work = os.path.join(ROOT, "build", "redex")
    shutil.rmtree(work, ignore_errors=True)
    os.makedirs(os.path.join(work, "in"))
    shutil.rmtree(out_dir, ignore_errors=True)
    os.makedirs(out_dir)

    inputs = []
    with zipfile.ZipFile(raw) as z:
        names = sorted((n for n in z.namelist() if re.fullmatch(r"classes\d*\.dex", n)),
                       key=lambda n: 0 if n == "classes.dex" else int(re.findall(r"\d+", n)[0]))
        for name in names:
            path = os.path.join(work, "in", name)
            with open(path, "wb") as f:
                f.write(z.read(name))
            inputs.append(path)
    inputs.append(os.path.abspath(app_dex))

    cmd = [JAVA, "-Xmx2500m", "-cp", D8_JAR, "com.android.tools.r8.D8",
           "--min-api", MIN_API, "--lib", LIB, "--output", out_dir]
    cmd += inputs
    print("[redex] running D8 on %d dex files (min-api %s)" % (len(inputs), MIN_API))
    result = subprocess.run(cmd, capture_output=True, text=True)
    tail = (result.stdout + result.stderr).strip().splitlines()
    if result.returncode != 0:
        print("\n".join(tail[-60:]))
        raise SystemExit("[redex] D8 failed")
    warnings = [line for line in tail if "warning" in line.lower() or "Warning" in line]
    if warnings:
        print("[redex] %d warning line(s), first few:" % len(warnings))
        for line in warnings[:8]:
            print("    " + line)

    produced = sorted(glob.glob(os.path.join(out_dir, "classes*.dex")))
    if not produced:
        raise SystemExit("[redex] no dex produced")
    for path in produced:
        with open(path, "rb") as f:
            version = f.read(8)[4:7]
        print("[redex] %s  %d bytes  version %s"
              % (os.path.basename(path), os.path.getsize(path), version.decode("ascii")))
        if version != DEX_VERSION:
            raise SystemExit("[redex] unexpected dex version")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])
