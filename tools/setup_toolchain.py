#!/usr/bin/env python3
"""Downloads everything tools/build.sh needs into .toolchain/ (about 350 MB).

Usage: setup_toolchain.py

  .toolchain/py                 Java 17 runtime (jdk4py, a JRE) and Pillow
  .toolchain/javac/tools.jar    OpenJDK 8 javac (com.sun.tools.javac.Main)
  .toolchain/apktool2           apktool 2.9.3 (+ its bundled aapt2)
  .toolchain/signer2            apksigner
  .toolchain/jadxmcp            jadx-mcp.jar, which ships D8 (com.android.tools.r8.D8)
  .toolchain/android-sdk        android-28.jar / android-33.jar
  .toolchain/framework          apktool framework (installed on the first decode)

Only PyPI, the npm registry and codeload.github.com are needed.
"""
import io
import json
import os
import subprocess
import sys
import tarfile
import urllib.parse
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T = os.path.join(ROOT, ".toolchain")
UA = {"User-Agent": "primeon-build/1.0"}


def log(message):
    print("[setup] " + message, flush=True)


def fetch(url):
    request = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def npm_member(package, version, member, out_path):
    """Saves one file of an npm package tarball."""
    if os.path.exists(out_path) and os.path.getsize(out_path) > 0:
        log("have " + os.path.relpath(out_path, ROOT))
        return
    meta = json.loads(fetch("https://registry.npmjs.org/%s/%s"
                            % (urllib.parse.quote(package, safe="@/"), version)))
    data = fetch(meta["dist"]["tarball"])
    with tarfile.open(fileobj=io.BytesIO(data)) as tar:
        extracted = tar.extractfile(member).read()
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(extracted)
    log("%s %s -> %s (%d bytes)" % (package, version, os.path.relpath(out_path, ROOT), len(extracted)))


def github_archive_members(repo, branch, wanted, out_dir):
    """Stream-extracts files from a GitHub repository archive (codeload)."""
    missing = [name for name in wanted
               if not os.path.exists(os.path.join(out_dir, name))]
    if not missing:
        log("have " + ", ".join(wanted))
        return
    url = "https://codeload.github.com/%s/tar.gz/refs/heads/%s" % (repo, branch)
    log("downloading %s (%s) ..." % (repo, branch))
    request = urllib.request.Request(url, headers=UA)
    os.makedirs(out_dir, exist_ok=True)
    with urllib.request.urlopen(request, timeout=300) as response:
        with tarfile.open(fileobj=response, mode="r|gz") as tar:
            for member in tar:
                base = os.path.basename(member.name)
                if member.isfile() and base in missing:
                    data = tar.extractfile(member).read()
                    with open(os.path.join(out_dir, base), "wb") as f:
                        f.write(data)
                    log("  %s (%d bytes)" % (base, len(data)))


def pip_install(target, *packages):
    marker = os.path.join(target, ".installed")
    if os.path.exists(marker) and open(marker).read().split() == list(packages):
        log("have " + ", ".join(packages))
        return
    log("pip install " + " ".join(packages))
    subprocess.run([sys.executable, "-m", "pip", "install", "--quiet", "--disable-pip-version-check",
                    "--target", target] + list(packages), check=True)
    with open(marker, "w") as f:
        f.write(" ".join(packages))


def main():
    os.makedirs(T, exist_ok=True)
    pip_install(os.path.join(T, "py"), "jdk4py==17.0.9.2")
    pip_install(os.path.join(T, "pylib"), "pillow")

    npm_member("dataslope-tools-jar", "1.0.0", "package/tools.jar",
               os.path.join(T, "javac", "tools.jar"))
    apktool = os.path.join(T, "apktool2", "apktool.jar")
    npm_member("@postar/apktool-node", "0.3.4", "package/lib/apktool.jar", apktool)
    npm_member("@postar/apktool-node", "0.3.4", "package/lib/apksigner.jar",
               os.path.join(T, "signer2", "apksigner.jar"))
    npm_member("jadx-mcp", "1.4.1", "package/jadx-mcp.jar",
               os.path.join(T, "jadxmcp", "jadx-mcp.jar"))

    aapt2 = os.path.join(T, "aapt2")
    if not os.path.exists(aapt2):
        with zipfile.ZipFile(apktool) as z:
            data = z.read("prebuilt/linux/aapt2")
        with open(aapt2, "wb") as f:
            f.write(data)
        os.chmod(aapt2, 0o755)
        log("aapt2 extracted from apktool.jar (%d bytes)" % len(data))

    github_archive_members("1fexd/aosp-android-jar-mirror", "master",
                           ["android-28.jar", "android-33.jar"],
                           os.path.join(T, "android-sdk"))

    os.makedirs(os.path.join(T, "framework"), exist_ok=True)
    os.makedirs(os.path.join(T, "keys"), exist_ok=True)
    java = os.path.join(T, "py", "jdk4py", "java-runtime", "bin", "java")
    result = subprocess.run([java, "-jar", apktool, "--version"], capture_output=True, text=True)
    log("apktool " + (result.stdout or result.stderr).strip())
    result = subprocess.run([java, "-cp", os.path.join(T, "jadxmcp", "jadx-mcp.jar"),
                             "com.android.tools.r8.D8", "--version"], capture_output=True, text=True)
    log("D8 " + (result.stdout or result.stderr).strip().splitlines()[0])
    log("done; now run ./tools/build.sh")


if __name__ == "__main__":
    main()
