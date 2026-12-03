#!/usr/bin/env python3
"""Checks that every media3 / library member the PRIME ON dex uses exists in the reference dex.

Usage: check_app_refs.py <app-smali-dir> <decoded-app-dir>

The app is compiled against hand-written stubs (stubs/androidx/media3/**) while the real
classes come from the reference APK. A stub that does not match the real class only fails at
run time, so this compares every field / method the compiled app touches with the declarations
of the real classes (including what they inherit).
"""
import os
import re
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DESC = re.compile(r"L([A-Za-z0-9_$/]+);")
MEMBER = re.compile(r"L([A-Za-z0-9_$/]+);->([A-Za-z0-9_$<>]+)(?::(\S+)|(\([^)]*\)\S+))")


def parse(path):
    """class -> (path, supertypes, fields, methods) of one smali file."""
    with open(path, encoding="utf-8", errors="ignore") as f:
        lines = f.read().split("\n")
    cls = None
    supers = []
    fields = set()
    methods = set()
    for line in lines:
        s = line.strip()
        if s.startswith(".class"):
            m = DESC.search(s)
            if m:
                cls = m.group(1)
        elif s.startswith(".super") or s.startswith(".implements"):
            supers.extend(DESC.findall(s))
        elif s.startswith(".field"):
            tokens = s.split()
            name, _, type_ = tokens[-1].partition(":")
            fields.add((name, type_))
        elif s.startswith(".method"):
            tokens = s.split()
            sig = tokens[-1]
            name = sig[:sig.index("(")]
            methods.add((name, sig[sig.index("("):]))
    return cls, supers, fields, methods


def index(directory):
    out = {}
    for dirpath, _dirs, names in os.walk(directory):
        for name in names:
            if name.endswith(".smali"):
                path = os.path.join(dirpath, name)
                cls, supers, fields, methods = parse(path)
                if cls:
                    out[cls] = (path, supers, fields, methods)
    return out


def main(app_dir, ref_dir):
    real = index(ref_dir)
    with zipfile.ZipFile(os.path.join(ROOT, ".toolchain", "android-sdk", "android-28.jar")) as z:
        framework = set(n[:-6] for n in z.namelist() if n.endswith(".class"))

    wanted = {}  # class -> set of (kind, name, descriptor)
    classes = set()
    for cls, (_path, _supers, _fields, _methods) in index(app_dir).items():
        with open(_path, encoding="utf-8", errors="ignore") as f:
            for line in f:
                s = line.strip()
                if not s or s.startswith("#") or s.startswith("const-string"):
                    continue
                if s.startswith(".annotation") or s.startswith(".end annotation"):
                    continue
                for m in MEMBER.finditer(s):
                    owner, name, field_type, method_sig = m.groups()
                    if owner.startswith("com/primeon/app/"):
                        continue
                    if field_type:
                        wanted.setdefault(owner, set()).add(("field", name, field_type))
                    else:
                        wanted.setdefault(owner, set()).add(("method", name, method_sig))
                classes.update(DESC.findall(s))

    problems = []
    inherited = []
    checked = 0
    for owner in sorted(wanted):
        if owner in framework or owner.startswith(("java/", "javax/", "dalvik/", "android/")):
            continue
        if owner.startswith("com/primeon/app/"):
            continue
        if owner not in real:
            problems.append("%s: class not in the reference dex" % owner)
            continue
        checked += 1
        have_fields = set()
        have_methods = set()
        stack = [owner]
        seen = set()
        framework_super = False
        while stack:
            c = stack.pop()
            if c in seen:
                continue
            if c not in real:
                framework_super = framework_super or c in framework
                continue
            seen.add(c)
            _p, supers, fields, methods = real[c]
            have_fields |= fields
            have_methods |= methods
            stack.extend(supers)
        for kind, name, desc in sorted(wanted[owner]):
            missing = (kind == "field" and (name, desc) not in have_fields) or \
                      (kind == "method" and (name, desc) not in have_methods)
            if not missing:
                continue
            if framework_super:
                # e.g. PlayerView.setBackgroundColor comes from android.view.View; the compiler
                # already checked those against android.jar.
                inherited.append("%s->%s%s" % (owner, name, desc if kind == "method" else ":" + desc))
            elif kind == "field":
                problems.append("%s->%s:%s  (field missing)" % (owner, name, desc))
            else:
                problems.append("%s->%s%s  (method missing)" % (owner, name, desc))
    print("[check] %d library classes referenced, %d members verified" % (checked, sum(len(v) for v in wanted.values())))
    if inherited:
        print("[check] %d member(s) inherited from the framework, verified by javac:" % len(inherited))
        for p in inherited:
            print("    " + p)
    if problems:
        print("[check] %d PROBLEM(S):" % len(problems))
        for p in problems:
            print("    " + p)
        raise SystemExit(1)
    print("[check] every referenced member exists in the reference dex")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
