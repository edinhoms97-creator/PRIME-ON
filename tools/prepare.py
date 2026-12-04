#!/usr/bin/env python3
"""Turns the apktool decode of the reference APK into the PRIME ON app tree.

Usage: prepare.py <decoded-app-dir>

What it does
  * deletes the paid parts: PairIP license check, RevenueCat, Play Billing, Play Core and
    the whole reference application package (splash / onboarding / paywall UI);
  * leaves an inert skeleton for every deleted class that the remaining code still names
    (R8 merged the reference app into the library packages, so a few hundred classes still
    mention its model classes);
  * reports the types the reference APK itself never contained (optional Facebook / Amazon /
    Conscrypt classes) without touching them;
  * drops every layout that the remaining code no longer references, plus the splash,
    onboarding and "premium" artwork, sounds and lottie animations;
  * writes a clean manifest (PRIME ON activities only), bumps version, sets minSdk 28;
  * renames the app and installs the provisional logo.
"""
import os
import re
import shutil
import subprocess
import zipfile
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
APP = os.path.abspath(sys.argv[1])
RES = os.path.join(APP, "res")

MIN_SDK = 28
TARGET_SDK = 36
PACKAGE = "com.primeon.app"

DESC = re.compile(r"L([A-Za-z0-9_$/]+);")
# packages that live in the boot image (android.jar stubs do not list libcore)
FRAMEWORK_PREFIXES = ("java/", "javax/", "dalvik/", "sun/", "jdk/", "android/", "libcore/")
STUBS = {}  # class name -> skeleton smali of every class this script deletes
STUB_DIR = "smali_classes4"  # skeletons go into their own dex


def app_version():
    """Version comes from App.java so the manifest and the update checker never diverge."""
    with open(os.path.join(ROOT, "src", "com", "primeon", "app", "App.java"), encoding="utf-8") as f:
        text = f.read()
    code = re.search(r"VERSION_CODE\s*=\s*(\d+)", text)
    name = re.search(r'VERSION_NAME\s*=\s*"([^"]+)"', text)
    if not code or not name:
        raise SystemExit("VERSION_CODE / VERSION_NAME not found in App.java")
    return int(code.group(1)), name.group(1)


VERSION_CODE, VERSION_NAME = app_version()

SMALI_REMOVALS = [
    "smali/com/pairip",                        # Play license check + wrapper Application
    "smali/com/revenuecat",                    # purchases
    "smali_classes2/com/revenuecat",
    "smali_classes3/com/revenuecat",
    "smali/com/android/billingclient",         # Play Billing
    "smali/com/google/android/play",           # Play Core (in-app update / review)
    "smali_classes2/com/iptvstreamsolutions",  # reference app: splash, onboarding, paywall
]

MANIFEST = """<?xml version="1.0" encoding="utf-8" standalone="no"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{package}">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-feature android:name="android.software.leanback" android:required="false" />
    <uses-feature android:name="android.hardware.touchscreen" android:required="false" />
    <uses-feature android:name="android.hardware.faketouch" android:required="false" />
    <queries>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <category android:name="android.intent.category.BROWSABLE" />
            <data android:scheme="https" />
        </intent>
    </queries>
    <application
        android:name="com.primeon.app.PrimeOnApp"
        android:allowBackup="false"
        android:appComponentFactory="androidx.core.app.CoreComponentFactory"
        android:banner="@mipmap/ic_banner"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:largeHeap="true"
        android:resizeableActivity="true"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.IPTV"
        android:usesCleartextTraffic="true">
        <activity
            android:name="com.primeon.app.ui.HomeActivity"
            android:configChanges="keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode"
            android:exported="true"
            android:screenOrientation="sensorLandscape">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
            </intent-filter>
        </activity>
        <activity
            android:name="com.primeon.app.ui.PlayerActivity"
            android:configChanges="keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode"
            android:exported="false"
            android:screenOrientation="sensorLandscape" />
        <activity
            android:name="com.primeon.app.ui.WebActivity"
            android:configChanges="keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode"
            android:exported="false"
            android:screenOrientation="sensorLandscape"
            android:windowSoftInputMode="stateHidden|adjustPan" />
        <activity
            android:name="com.primeon.app.ui.ProfileActivity"
            android:configChanges="keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode"
            android:exported="false"
            android:screenOrientation="sensorLandscape"
            android:windowSoftInputMode="stateHidden|adjustPan" />
    </application>
</manifest>
"""


def rm(path):
    if os.path.isdir(path) and not os.path.islink(path):
        shutil.rmtree(path)
    elif os.path.exists(path) or os.path.islink(path):
        os.remove(path)


def log(message):
    print("[prepare] " + message)


def default_return(ret):
    """Instructions that return a neutral value for the given return descriptor."""
    if ret == "V":
        return ["        return-void"]
    if ret in ("J", "D"):
        return ["        const-wide/16 v0, 0x0", "        return-wide v0"]
    if ret in ("Z", "B", "S", "C", "I", "F"):
        return ["        const/4 v0, 0x0", "        return v0"]
    return ["        const/4 v0, 0x0", "        return-object v0"]


def skeleton(text):
    """Inert copy of a smali class: header, fields and method signatures, no code.

    Methods return null / 0 / void, constructors only chain to the no-argument super
    constructor. The result loads and resolves, so the code that still names the class
    verifies, but nothing of the original behaviour is left.
    """
    out = []
    super_type = "java/lang/Object"
    is_interface = False
    has_noarg_ctor = False
    lines = text.split("\n")
    i = 0
    while i < len(lines):
        s = lines[i].strip()
        i += 1
        if s.startswith(".class"):
            out.append(s)
            is_interface = " interface " in s + " "
        elif s.startswith(".super"):
            out.append(s)
            m = DESC.search(s)
            if m:
                super_type = m.group(1)
        elif s.startswith(".implements") or s.startswith(".source"):
            out.append(s)
        elif s.startswith(".field"):
            out.append(s)
        elif s.startswith(".method"):
            while i < len(lines) and not lines[i].strip().startswith(".end method"):
                i += 1
            i += 1  # skip .end method
            tokens = s.split()
            flags = tokens[1:-1]
            signature = tokens[-1]
            name = signature[:signature.index("(")]
            params, ret = signature[signature.index("("):].split(")")
            abstract = "abstract" in flags or "native" in flags
            if (is_interface and "static" not in flags and "private" not in flags
                    and name != "<clinit>" and not abstract):
                flags = [f for f in flags if f not in ("final", "synchronized", "native", "strictfp")]
                flags.append("abstract")
                abstract = True
            if name == "<init>":
                if super_type == "java/lang/Enum":
                    continue  # only ever called from the (now empty) <clinit>
                has_noarg_ctor = has_noarg_ctor or params == "("
                out.append("    .method %s %s" % (" ".join(flags), signature))
                out.append("        .locals 0")
                out.append("        invoke-direct {p0}, L%s;-><init>()V" % super_type)
                out.append("        return-void")
                out.append("    .end method")
            elif abstract:
                out.append("    .method %s %s" % (" ".join(flags), signature))
                out.append("    .end method")
            else:
                out.append("    .method %s %s" % (" ".join(flags), signature))
                out.append("        .locals 1")
                out.extend(default_return(ret))
                out.append("    .end method")
    if not is_interface and super_type != "java/lang/Enum" and not has_noarg_ctor:
        out.append("    .method public constructor <init>()V")
        out.append("        .locals 0")
        out.append("        invoke-direct {p0}, L%s;-><init>()V" % super_type)
        out.append("        return-void")
        out.append("    .end method")
    return "\n".join(out) + "\n"


def erase_deleted_refs(text):
    """Replaces the types of other deleted classes by java/lang/Object in a skeleton.

    Fields and method signatures keep their shape, but a skeleton never names a class that is
    itself gone, so only the directly referenced classes need a stub (plus their supertypes,
    which stay intact because the verifier checks assignability against them). Erasing can make
    two signatures equal (e.g. <init>(LM3u;J)V and <init>(LPlaylist;J)V); the later one is
    dropped because a class cannot declare the same member twice.
    """
    out = []
    seen = set()
    lines = text.split("\n")
    i = 0
    while i < len(lines):
        line = lines[i]
        s = line.strip()
        if s.startswith(".method") or s.startswith(".field"):
            end = i + 1
            if s.startswith(".method"):
                while end < len(lines) and not lines[end].strip().startswith(".end method"):
                    end += 1
                block = lines[i:end + 1]  # whole method, .end method included
                end += 1
            else:
                block = lines[i:end]  # a field is one line
            erased = [False]

            def sub(m):
                if m.group(1) in STUBS:
                    erased[0] = True
                    return "Ljava/lang/Object;"
                return m.group(0)

            line = DESC.sub(sub, line)
            if erased[0] and s.startswith(".field") and " enum " in " " + s + " ":
                line = re.sub(r"\s+enum\s+", " ", line, count=1)
            key = line.split()[-1]
            if s.startswith(".field"):
                # ".field <flags> name:type [= value]" - the name is the token that holds the colon
                key = next((tok.split(":")[0] for tok in line.split() if ":" in tok), key)
            if key not in seen:
                seen.add(key)
                block[0] = line
                out.extend(block)
            i = end
            continue
        out.append(line)
        i += 1
    return "\n".join(out)


def remember_stub(path):
    """Keeps the skeleton of a smali file that is about to be deleted."""
    try:
        with open(path, encoding="utf-8", errors="ignore") as f:
            text = f.read()
    except OSError:
        return
    m = re.search(r"^\.class .*?L([A-Za-z0-9_$/]+);", text, re.M)
    if m:
        STUBS[m.group(1)] = skeleton(text)


def remember_stubs(root):
    for dirpath, _dirs, names in os.walk(root):
        for name in names:
            if name.endswith(".smali"):
                remember_stub(os.path.join(dirpath, name))


def remove_paid_code():
    for rel in SMALI_REMOVALS:
        path = os.path.join(APP, rel)
        if os.path.exists(path):
            remember_stubs(path)
            rm(path)
            log("removed " + rel)


def remove_previous_app():
    """When the base is a PRIME ON APK (a CI build starts from the latest release),
    drop the app classes it carries: they are always rebuilt from src/."""
    for d in sorted(os.listdir(APP)):
        path = os.path.join(APP, d, "com", "primeon")
        if d.startswith("smali") and os.path.isdir(path):
            rm(path)
            log("removed previous app classes: " + d + "/com/primeon")


def smali_layout_refs():
    dirs = [os.path.join(APP, d) for d in sorted(os.listdir(APP)) if d.startswith("smali")]
    out = subprocess.run(
        ["grep", "-rhoE", r"R\$layout;->[A-Za-z0-9_]+"] + dirs,
        capture_output=True, text=True, check=False)
    return set(re.findall(r"R\$layout;->([A-Za-z0-9_]+)", out.stdout))


def xml_layout_refs(path):
    with open(path, encoding="utf-8", errors="ignore") as f:
        return set(re.findall(r"@layout/([A-Za-z0-9_]+)", f.read()))


def layout_dirs():
    return [os.path.join(RES, d) for d in sorted(os.listdir(RES)) if d.startswith("layout")]


def prune_layouts():
    keep = smali_layout_refs()
    log("layouts referenced by remaining code: %d" % len(keep))
    changed = True
    while changed:
        changed = False
        for dirpath, _dirs, files in os.walk(RES):
            for name in files:
                if not name.endswith(".xml"):
                    continue
                path = os.path.join(dirpath, name)
                base = name[:-4]
                if os.path.basename(dirpath).startswith("layout") and base not in keep:
                    continue  # this file is going away, its references do not matter
                for ref in xml_layout_refs(path):
                    if ref not in keep:
                        keep.add(ref)
                        changed = True
    removed = 0
    for directory in layout_dirs():
        for name in os.listdir(directory):
            if name.endswith(".xml") and name[:-4] not in keep:
                os.remove(os.path.join(directory, name))
                removed += 1
    log("layouts removed: %d (kept %d)" % (removed, len(keep)))


def remove_artwork():
    removed_bytes = 0
    targets = []
    for directory in ("mipmap-nodpi", "mipmap-television-nodpi", "mipmap-anydpi"):
        path = os.path.join(RES, directory)
        if os.path.isdir(path):
            for name in os.listdir(path):
                targets.append(os.path.join(path, name))
    for dirpath, _dirs, files in os.walk(RES):
        base = os.path.basename(dirpath)
        if not base.startswith("mipmap-"):
            continue
        for name in files:
            stem = name.rsplit(".", 1)[0]
            if stem in ("ic_launcher", "ic_launcher_round", "ic_launcher_background",
                        "ic_launcher_foreground", "ic_banner", "ic_playlist_iptv_plus",
                        "ic_playlist_brightflixx"):
                targets.append(os.path.join(dirpath, name))
    for rel in ("raw/splash_open.mp3", "raw/com_android_billingclient_heterodyne_info",
                "raw/com_android_billingclient_registration_info.binarypb",
                "xml/splits0.xml", "xml/com_android_billingclient_phenotype.xml"):
        targets.append(os.path.join(RES, rel))
    for rel in ("assets/lottie", "assets/dexopt"):
        targets.append(os.path.join(APP, rel))
    for rel in ("billing.properties", "app-update.properties", "integrity.properties",
                "review.properties", "stamp-cert-sha256",
                "play-services-ads-identifier.properties", "googleid.properties"):
        targets.append(os.path.join(APP, "unknown", rel))
    for path in targets:
        if os.path.isfile(path):
            removed_bytes += os.path.getsize(path)
        if os.path.exists(path):
            rm(path)
    log("artwork / paid assets removed: %.1f MB" % (removed_bytes / 1048576.0))


def smali_dirs():
    return [os.path.join(APP, d) for d in sorted(os.listdir(APP)) if d.startswith("smali")]


def defined_classes():
    defined = set()
    for d in smali_dirs():
        out = subprocess.run(["grep", "-arhoE", r"^\.class .*L[^;]+;"] + [d],
                             capture_output=True, text=True, check=False)
        for line in out.stdout.splitlines():
            m = re.search(r"L([^;]+);", line)
            if m:
                defined.add(m.group(1).replace("/", "."))
    android_jar = os.path.join(ROOT, ".toolchain", "android-sdk", "android-33.jar")
    with zipfile.ZipFile(android_jar) as z:
        for n in z.namelist():
            if n.endswith(".class"):
                defined.add(n[:-6].replace("/", "."))
    return defined


def prune_broken_classes():
    """Deletes classes whose superclass / interface no longer exists.

    After the paid code is removed a few (unreachable) listeners still implement the deleted
    RevenueCat / Facebook callbacks. Such classes can never load, so they are dropped (and
    replaced by a skeleton if something still names them) until no supertype is missing.
    """
    removed = []
    for _round in range(8):
        defined = defined_classes()
        out = subprocess.run(["grep", "-arE", r"^\.(super|implements) "] + smali_dirs(),
                             capture_output=True, text=True, check=False)
        doomed = set()
        for line in out.stdout.splitlines():
            path, sep, rest = line.partition(":")
            if not sep:
                continue
            for t in re.findall(r"L([^;]+);", rest):
                name = t.replace("/", ".")
                if not (name in defined or name.startswith(("java.", "javax.", "dalvik.", "sun.", "jdk."))):
                    doomed.add(path)
        if not doomed:
            break
        for path in sorted(doomed):
            if os.path.exists(path):
                remember_stub(path)
                os.remove(path)
                removed.append(os.path.relpath(path, APP))
    for rel in removed:
        log("removed broken class " + rel)
    log("broken classes removed: %d" % len(removed))


def parse_references(path):
    """Returns (class name, referenced type names) of one smali file.

    Only real references count. Descriptors inside strings, annotations and comments are
    ignored, otherwise Kotlin type aliases such as kotlin/Function1 would look like missing
    classes.
    """
    with open(path, encoding="utf-8", errors="ignore") as f:
        lines = f.read().split("\n")
    cls = None
    out = set()
    depth = 0
    for line in lines:
        s = line.strip()
        if depth:
            if s.startswith(".annotation"):
                depth += 1
            elif s.startswith(".end annotation"):
                depth -= 1
            continue
        if s.startswith(".annotation"):
            depth = 1
            continue
        if not s or s.startswith("#") or s.startswith(".source") or s.startswith("const-string"):
            continue
        if s.startswith(".class"):
            m = DESC.search(s)
            if m:
                cls = m.group(1)
            continue
        out.update(DESC.findall(s))
    return cls, out


def stub_missing_classes():
    """Gives every class that the remaining code still names, but that was deleted, a skeleton.

    The reference APK was shrunk with R8, which merged the reference application into the
    library packages (media3, androidx, kotlinx.serialization ...). After the old application
    and the paid SDKs are gone, several hundred classes still mention their types. A dangling
    reference is harmless until the instruction runs, but then it is a NoClassDefFoundError, so
    the dex is completed with inert skeletons until nothing points at a deleted class any more.
    """
    paths = {}
    refs = {}
    for d in smali_dirs():
        for dirpath, _dirs, names in os.walk(d):
            for name in names:
                if not name.endswith(".smali"):
                    continue
                path = os.path.join(dirpath, name)
                cls, types = parse_references(path)
                if cls:
                    paths[cls] = path
                    refs[cls] = types
    android_jar = os.path.join(ROOT, ".toolchain", "android-sdk", "android-33.jar")
    with zipfile.ZipFile(android_jar) as z:
        known = set(paths) | set(n[:-6] for n in z.namelist() if n.endswith(".class"))

    created = []
    missing = set()
    for _round in range(24):
        missing = set()
        for types in refs.values():
            for t in types:
                if t not in known and not t.startswith(FRAMEWORK_PREFIXES):
                    missing.add(t)
        todo = sorted(t for t in missing if t in STUBS)
        if not todo:
            break
        for cls in todo:
            # Own dex: smali/ is already close to the 65,536 methods a single dex can hold.
            path = os.path.join(APP, STUB_DIR, cls + ".smali")
            os.makedirs(os.path.dirname(path), exist_ok=True)
            text = erase_deleted_refs(STUBS[cls])
            signatures = [line.split()[-1] for line in text.split("\n")
                          if line.strip().startswith(".method")]
            if len(signatures) != len(set(signatures)):
                raise SystemExit("duplicate method in stub " + cls)
            for line in text.split("\n"):
                if line.strip().startswith((".field", ".method")):
                    for t in DESC.findall(line):
                        if t in STUBS:
                            raise SystemExit("stub %s still names deleted class %s" % (cls, t))
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
            _name, types = parse_references(path)
            paths[cls] = path
            refs[cls] = types
            known.add(cls)
            created.append(cls)
    groups = {}
    for cls in created:
        key = ("reference app" if cls.startswith("com/iptvstreamsolutions/") else
               "RevenueCat" if cls.startswith("com/revenuecat/") else
               "Play Billing" if cls.startswith("com/android/billingclient/") else "other")
        groups[key] = groups.get(key, 0) + 1
    log("inert stubs for deleted classes that are still referenced: %d (%s)"
        % (len(created), ", ".join("%s %d" % kv for kv in sorted(groups.items()))))
    foreign = sorted(missing)
    if foreign:
        log("types the reference APK itself does not contain (left as they were): %d" % len(foreign))
        for t in foreign:
            log("    " + t)
    return foreign


def existing_resources():
    """type -> set of resource names that still exist (files and values entries)."""
    exists = {}
    for dirpath, _dirs, files in os.walk(RES):
        base = os.path.basename(dirpath)
        if base.startswith("values"):
            continue
        kind = base.split("-")[0]
        for name in files:
            exists.setdefault(kind, set()).add(name.rsplit(".", 1)[0])
    tag_re = re.compile(r'<(color|string|dimen|bool|integer|style|attr|array|plurals|id|item)\b[^>]*>')
    for dirpath, _dirs, files in os.walk(RES):
        if not os.path.basename(dirpath).startswith("values"):
            continue
        for name in files:
            if not name.endswith(".xml"):
                continue
            with open(os.path.join(dirpath, name), encoding="utf-8", errors="ignore") as f:
                text = f.read()
            for match in tag_re.finditer(text):
                tag = match.group(1)
                name_match = re.search(r'name="([^"]+)"', match.group(0))
                if not name_match:
                    continue
                if tag == "item":
                    type_match = re.search(r'type="([^"]+)"', match.group(0))
                    kind = type_match.group(1) if type_match else None
                else:
                    kind = tag
                if kind:
                    exists.setdefault(kind, set()).add(name_match.group(1))
    return exists


def prune_public_xml():
    """Removes <public> declarations of resources that were deleted (aapt2 requires it)."""
    path = os.path.join(RES, "values", "public.xml")
    if not os.path.exists(path):
        return
    exists = existing_resources()
    with open(path, encoding="utf-8") as f:
        text = f.read()
    removed = [0]

    def keep(match):
        tag = match.group(0)
        type_match = re.search(r'type="([^"]+)"', tag)
        name_match = re.search(r'name="([^"]+)"', tag)
        if type_match and name_match and name_match.group(1) not in exists.get(type_match.group(1), set()):
            removed[0] += 1
            return ""
        return tag

    text = re.sub(r"<public\b[^>]*/>", keep, text)
    text = re.sub(r"\n\s*\n", "\n", text)
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)
    log("public.xml: %d stale declarations removed" % removed[0])


def resource_names(kind):
    names = set()
    for dirpath, _dirs, files in os.walk(RES):
        for name in files:
            names.add(name.rsplit(".", 1)[0])
    # values-defined resources of the same type (e.g. <item type="drawable" name="x">)
    pattern = re.compile(r'<item[^>]*type="%s"[^>]*name="([A-Za-z0-9_.]+)"' % kind)
    for dirpath, _dirs, files in os.walk(RES):
        for name in files:
            if name.endswith(".xml") and os.path.basename(dirpath).startswith("values"):
                with open(os.path.join(dirpath, name), encoding="utf-8", errors="ignore") as f:
                    names.update(pattern.findall(f.read()))
    return names


def check_dangling():
    problems = []
    kinds = {k: resource_names(k) for k in ("layout", "mipmap", "raw", "xml", "drawable", "anim")}
    pattern = re.compile(r"@(layout|mipmap|raw|xml|drawable|anim)/([A-Za-z0-9_.]+)")
    for dirpath, _dirs, files in os.walk(RES):
        for name in files:
            if not name.endswith(".xml"):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding="utf-8", errors="ignore") as f:
                text = f.read()
            for kind, ref in pattern.findall(text):
                if ref not in kinds[kind]:
                    problems.append("%s -> @%s/%s" % (os.path.relpath(path, APP), kind, ref))
    if problems:
        log("WARNING: dangling resource references (%d):" % len(problems))
        for p in problems[:40]:
            print("    " + p)
    else:
        log("no dangling resource references")


def write_manifest():
    with open(os.path.join(APP, "AndroidManifest.xml"), "w", encoding="utf-8") as f:
        f.write(MANIFEST.format(package=PACKAGE))
    log("manifest rewritten (package %s)" % PACKAGE)


def patch_apktool_yml():
    path = os.path.join(APP, "apktool.yml")
    with open(path, encoding="utf-8") as f:
        lines = f.read().split("\n")
    out = []
    section = None
    for line in lines:
        stripped = line.strip()
        if stripped and not line.startswith(" ") and stripped.endswith(":"):
            section = stripped[:-1]
        if section == "unknownFiles" and stripped.endswith(": 8"):
            if stripped.split(":")[0] in (
                    "billing.properties", "app-update.properties", "integrity.properties",
                    "review.properties", "stamp-cert-sha256",
                    "play-services-ads-identifier.properties", "googleid.properties"):
                continue
        if section == "doNotCompress" and stripped.startswith("- "):
            entry = stripped[2:]
            if entry in ("res/raw/com_android_billingclient_heterodyne_info",
                         "res/raw/com_android_billingclient_registration_info.binarypb",
                         "assets/dexopt/baseline.prof", "assets/dexopt/baseline.profm", "mp3"):
                continue
        line = re.sub(r"^(\s*minSdkVersion:\s*)\d+", r"\g<1>%d" % MIN_SDK, line)
        line = re.sub(r"^(\s*targetSdkVersion:\s*)\d+", r"\g<1>%d" % TARGET_SDK, line)
        line = re.sub(r"^(\s*versionCode:\s*)\d+", r"\g<1>%d" % VERSION_CODE, line)
        line = re.sub(r"^(\s*versionName:\s*).*$", r"\g<1>%s" % VERSION_NAME, line)
        out.append(line)
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    log("apktool.yml: version %s (%d), minSdk %d, targetSdk %d"
        % (VERSION_NAME, VERSION_CODE, MIN_SDK, TARGET_SDK))


def patch_values():
    strings = os.path.join(RES, "values", "strings.xml")
    with open(strings, encoding="utf-8") as f:
        text = f.read()
    text, n = re.subn(r'<string name="app_name">[^<]*</string>',
                      '<string name="app_name">PRIME ON</string>', text)
    if n != 1:
        raise SystemExit("app_name not found in strings.xml")
    with open(strings, "w", encoding="utf-8") as f:
        f.write(text)

    colors = os.path.join(RES, "values", "colors.xml")
    with open(colors, encoding="utf-8") as f:
        text = f.read()
    if "primeon_window_background" not in text:
        text = text.replace("</resources>",
                            '    <color name="primeon_window_background">#FF000000</color>\n'
                            "</resources>")
        with open(colors, "w", encoding="utf-8") as f:
            f.write(text)

    styles = os.path.join(RES, "values", "styles.xml")
    with open(styles, encoding="utf-8") as f:
        text = f.read()
    old = '<style name="Theme.IPTV" parent="@style/Base.Theme.IPTV" />'
    new = ('<style name="Theme.IPTV" parent="@style/Base.Theme.IPTV">\n'
           '        <item name="android:windowBackground">@color/primeon_window_background</item>\n'
           '    </style>')
    if old in text:
        text = text.replace(old, new)
    elif 'name="Theme.IPTV"' not in text or "primeon_window_background" not in text:
        raise SystemExit("Theme.IPTV not found in styles.xml")
    # else: the base is already a PRIME ON APK and the theme is patched
    with open(styles, "w", encoding="utf-8") as f:
        f.write(text)
    log("app name, window background and theme updated")


def install_logo():
    env = dict(os.environ)
    env["PYTHONPATH"] = os.path.join(ROOT, ".toolchain", "pylib") + os.pathsep + env.get("PYTHONPATH", "")
    subprocess.run([sys.executable, os.path.join(HERE, "make_logo.py"), RES], check=True, env=env)
    log("provisional logo installed")


def install_fonts():
    """Copies the bundled typefaces (assets/fonts/*.ttf) into the decoded app."""
    source = os.path.join(ROOT, "assets", "fonts")
    if not os.path.isdir(source):
        log("no assets/fonts directory: the system fonts are used")
        return
    target = os.path.join(APP, "assets", "fonts")
    os.makedirs(target, exist_ok=True)
    names = sorted(n for n in os.listdir(source) if n.endswith(".ttf"))
    for name in names:
        shutil.copyfile(os.path.join(source, name), os.path.join(target, name))
    log("%d typefaces installed" % len(names))


def install_web():
    """Copies the single-file HTML view (web/prime-on.html) into the decoded app."""
    source = os.path.join(ROOT, "web", "prime-on.html")
    if not os.path.isfile(source):
        raise SystemExit("web/prime-on.html not found: the HTML view is part of the app")
    target = os.path.join(APP, "assets", "web")
    os.makedirs(target, exist_ok=True)
    shutil.copyfile(source, os.path.join(target, "prime-on.html"))
    log("HTML view installed (%d bytes)" % os.path.getsize(source))


def main():
    remove_paid_code()
    remove_previous_app()
    prune_broken_classes()
    stub_missing_classes()
    prune_layouts()
    remove_artwork()
    prune_public_xml()
    write_manifest()
    patch_apktool_yml()
    patch_values()
    install_logo()
    install_fonts()
    install_web()
    check_dangling()


if __name__ == "__main__":
    main()
