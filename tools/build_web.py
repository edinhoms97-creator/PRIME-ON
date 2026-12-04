#!/usr/bin/env python3
"""Builds web/prime-on.html, the single-file 16:9 view of the reference page.

Usage: python3 tools/build_web.py [--legacy-test OUT.html]

Inputs (none of them is in the repository):
  work/primeon-html/resp_02_*_index.html   the reference page (HTML + CSS + JS), saved from
                                           https://01a23db1-37b6-709b-b5f0-66f9538f78d2.arena.site/?embed=true
  work/primeon-html/app_styles.css          its stylesheets as the browser applied them
  work/fonts/dl/x_*/package/files/*.woff2   Inter, Cinzel, Oswald, Montserrat (latin), fetched
                                           with `npm pack @fontsource/<family>@5.3.0`

The reference page is copied as it is. The only changes are the ones needed to run it as a
single self-contained file in 16:9:

  * Tailwind (preflight + the .ring utility of the cards) and the fonts are inlined instead
    of being loaded from jsdelivr / Google Fonts;
  * the page scrolls inside #scroll, inside the #view stage;
  * vw / vh resolve against the stage (--vw / --vh): the layout is the reference layout
    between 1280x720 and 1920x1080 and is scaled as a whole outside that range;
  * the small-screen media queries only apply in portrait;
  * fallbacks for older WebViews (no @layer / @property / inset / cqw / aspect-ratio).

--legacy-test writes a variant with those fallbacks forced on (cqw and aspect-ratio removed
from the CSS) so that the fallback path can be compared with the normal one.
"""
import base64
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REF_DIR = os.path.join(ROOT, "work", "primeon-html")
FONT_DIR = os.path.join(ROOT, "work", "fonts", "dl")
OUT = os.path.join(ROOT, "web", "prime-on.html")
FONT_VERSION = "5.3.0"

LATIN = ("U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+0304,U+0308,"
         "U+0329,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD")

# family -> weights requested by the reference <link> to Google Fonts
FONTS = [
    ("Inter", [300, 400, 500, 600, 700, 800]),
    ("Cinzel", [400, 500, 600]),
    ("Oswald", [500, 700]),
    ("Montserrat", [300, 500, 700, 800]),
]


def sub(text, old, new, count=1):
    found = text.count(old)
    if found != count:
        raise SystemExit("expected %d occurrence(s) of %r, found %d" % (count, old[:70], found))
    return text.replace(old, new)


def font_files():
    """Returns {file name: path}, downloading the fontsource packages when they are missing."""
    missing = []
    for family, weights in FONTS:
        for weight in weights:
            name = "%s-latin-%d-normal.woff2" % (family.lower(), weight)
            if len(glob.glob(os.path.join(FONT_DIR, "x_*", "package", "files", name))) != 1:
                missing.append(family)
                break
    if missing:
        os.makedirs(FONT_DIR, exist_ok=True)
        for family in sorted(set(missing)):
            print("fetching @fontsource/%s@%s" % (family, FONT_VERSION))
            subprocess.run(["npm", "pack", "--silent", "@fontsource/%s@%s" % (family, FONT_VERSION)],
                           cwd=FONT_DIR, check=True, stdout=subprocess.DEVNULL)
            target = os.path.join(FONT_DIR, "x_" + family)
            subprocess.run(["tar", "-xzf", "fontsource-%s-%s.tgz" % (family, FONT_VERSION), "-C", target],
                           cwd=FONT_DIR, check=True)
    files = {}
    for family, weights in FONTS:
        for weight in weights:
            name = "%s-latin-%d-normal.woff2" % (family.lower(), weight)
            matches = glob.glob(os.path.join(FONT_DIR, "x_*", "package", "files", name))
            if len(matches) != 1:
                raise SystemExit("font not found: " + name)
            files[name] = matches[0]
    return files


def font_faces():
    out = []
    total = 0
    for family, weights in FONTS:
        for weight in weights:
            data = open(font_files()["%s-latin-%d-normal.woff2" % (family.lower(), weight)], "rb").read()
            total += len(data)
            b64 = base64.b64encode(data).decode("ascii")
            out.append(
                "@font-face{font-family:'%s';font-style:normal;font-weight:%d;font-display:swap;"
                "src:url(data:font/woff2;base64,%s) format('woff2');unicode-range:%s}"
                % (family, weight, b64, LATIN))
    print("fonts: %d files, %d bytes" % (len(out), total))
    return "\n".join(out)


def block_end(lines, start):
    """Index of the line after the block that opens on line `start`."""
    depth = 0
    for i in range(start, len(lines)):
        depth += lines[i].count("{") - lines[i].count("}")
        if i > start and depth <= 0:
            return i + 1
    raise SystemExit("unterminated block at line %d" % (start + 1))


def tailwind_css():
    """Tailwind's preflight and the .ring utility, flattened.

    The dump keeps the cascade layers and the @property registrations of Tailwind v4. Both
    are dropped: WebViews before Chrome 99 ignore layered rules and WebViews before 85 do
    not know @property, which would leave the cards without their 1px ring. The page only
    uses the bare `ring` class, whose computed value is `0 0 0 1px currentcolor`.
    """
    lines = open(os.path.join(REF_DIR, "app_styles.css"), encoding="utf-8").read().split("\n")
    end = next(i for i, line in enumerate(lines) if line.startswith(":root { --bg:"))
    out = ["/* Tailwind v4 (preflight) + a utilitário .ring, embutidos sem @layer / @property */"]
    i = 0
    while i < end:
        s = lines[i].strip()
        if s.startswith("@layer properties;") or s.startswith("@layer theme,"):
            i += 1
        elif s in ("@layer theme {", "@layer base {"):
            stop = block_end(lines, i)
            out.extend(lines[i + 1:stop - 1])
            i = stop
        elif s == "@layer utilities {":
            i = block_end(lines, i)
            out.append(".ring { box-shadow: 0 0 0 1px currentcolor; }")
        elif s == "@layer properties {":
            i = block_end(lines, i)
        elif s.startswith("@property "):
            i += 1
        else:
            out.append(lines[i])
            i += 1
    css = "\n".join(out).strip() + "\n"
    if css.count("{") != css.count("}"):
        raise SystemExit("unbalanced braces in the flattened Tailwind CSS")
    if re.search(r"^\s*@(layer|property)\b", css, re.M):
        raise SystemExit("layer or property rule left in the Tailwind CSS")
    print("tailwind: %d bytes" % len(css))
    return css


def expand_inset(match):
    values = match.group(1).split()
    if len(values) == 1:
        values = values * 4
    elif len(values) == 2:
        values = [values[0], values[1], values[0], values[1]]
    elif len(values) == 3:
        values = [values[0], values[1], values[2], values[1]]
    if len(values) != 4:
        raise SystemExit("inset with %d values" % len(values))
    return "top:%s;right:%s;bottom:%s;left:%s" % tuple(values)


def app_css(css, legacy):
    # viewport units -> stage units
    css, n = re.subn(r"(\d*\.?\d+)(v)([wh])\b", r"calc(\1 * var(--v\3))", css)
    print("viewport units replaced: %d" % n)
    if re.search(r"\d(?:vw|vh)\b", css):
        raise SystemExit("viewport unit left in the CSS: %r" % re.findall(r".{12}\d(?:vw|vh)\b", css))

    # inset -> top / right / bottom / left (WebView < Chrome 87)
    css, n = re.subn(r"inset:([^;}]+)", expand_inset, css)
    print("inset shorthands expanded: %d" % n)

    if legacy:
        css = re.sub(r"aspect-ratio:[^;}]+;?", "", css)
        css = re.sub(r"font-size:\d*\.?\d+cqw;?", "", css)
        if "cqw" in css or "aspect-ratio" in css:
            raise SystemExit("cqw / aspect-ratio left in the legacy CSS")

    css = sub(css, "  --tx:#f4f4f4; --mu:#9a9a9f; --w:#fff;\n",
              "  --tx:#f4f4f4; --mu:#9a9a9f; --w:#fff;\n"
              "  /* 16:9: 1vw e 1vh passam a valer na área de desenho (JS: fit) */\n"
              "  --vw:1vw; --vh:1vh;\n")
    css = sub(css, "body{margin:0;min-height:calc(100 * var(--vh));overflow-x:hidden;background:var(--bg)}\nbody.lock{overflow:hidden}\n",
              "body{margin:0;overflow:hidden;background:var(--bg)}\nbody.lock #scroll{overflow:hidden}\n")
    css = sub(css, "/* ---------- Layout ---------- */\n",
              """/* ---------- 16:9: área de desenho (1280×720 a 1920×1080) escalada para a tela ---------- */
#view{position:fixed;left:0;top:0;width:100%;height:100%;overflow:hidden;background:var(--bg);transform-origin:0 0}
#scroll{position:absolute;top:0;right:0;bottom:0;left:0;overflow-x:hidden;overflow-y:auto;scrollbar-width:none}
#scroll::-webkit-scrollbar{display:none}
/* em tela cheia a caixa 16:9 pode ser maior que a tela: não encolhe, é escalada (JS: fit) */
.stage{flex:none}

/* ---------- Layout ---------- */
""")
    for width in (1200, 1000, 860, 520):
        css = sub(css, "@media(max-width:%dpx){" % width,
                  "@media(max-width:%dpx) and (orientation:portrait){" % width)
    return css


FIT_JS = """/* ---------- 16:9: a área de desenho (--vw / --vh) e a escala ---------- */
const view=$('#view'),scroller=$('#scroll'),root=document.documentElement;
const MIN_W=1280,MIN_H=720,MAX_W=1920,MAX_H=1080;
function fit(){
  const W=innerWidth,H=innerHeight,portrait=H>W;
  let s=1;
  if(!portrait){
    if(W<MIN_W||H<MIN_H)s=Math.min(W/MIN_W,H/MIN_H);        // telas menores: reduz
    else if(W>MAX_W||H>MAX_H)s=Math.max(W/MAX_W,H/MAX_H);   // telas maiores: amplia
  }
  const w=Math.round(W/s),h=Math.round(H/s);
  s=portrait?1:Math.min(W/w,H/h);
  view.style.width=w+'px';view.style.height=h+'px';
  view.style.transform=s===1?'none':`scale(${s})`;
  root.style.setProperty('--vw',(w/100)+'px');root.style.setProperty('--vh',(h/100)+'px');
  // em tela cheia o elemento é posto pela UA no tamanho da tela: a caixa 16:9 é escalada
  const fs=document.fullscreenElement||document.webkitFullscreenElement;
  if(fs){
    const t=plEl.getBoundingClientRect().width/(plEl.offsetWidth||1)||1;   // escala herdada do #view
    plEl.style.setProperty('--vw',(w/100)+'px');plEl.style.setProperty('--vh',(h/100)+'px');
    stage.style.transform=Math.abs(t-s)<.01?'':`scale(${s/t})`;
  }else{plEl.style.removeProperty('--vw');plEl.style.removeProperty('--vh');stage.style.transform=''}
  legacyFit();
}
/* ---------- WebView antigo (sem cqw / aspect-ratio): os mesmos tamanhos, calculados por JS ---------- */
const LEGACY_CQW=__LEGACY_CQW__,LEGACY_AR=__LEGACY_AR__;
const PT_K={t0:.105,t1:.15,t2:.105};
const AR=[['.poster.tall',2/3],['.poster.sq',11/12],['.thumb',16/10],['.chan',1],['.mhero',2],['.stage',16/9]];
/* getComputedStyle().width devolve a caixa de borda (box-sizing:border-box); cqw usa a caixa de conteúdo */
const boxW=e=>parseFloat(getComputedStyle(e).width)||e.offsetWidth;
const cssW=e=>{const s=getComputedStyle(e);return boxW(e)-parseFloat(s.paddingLeft)-parseFloat(s.paddingRight)-parseFloat(s.borderLeftWidth)-parseFloat(s.borderRightWidth)};
function legacyFit(){
  if(LEGACY_CQW)$$('.pt').forEach(e=>{const p=e.closest('.poster');if(p)e.style.fontSize=(cssW(p)*(PT_K[[...e.classList].find(c=>c in PT_K)]||.115)).toFixed(3)+'px'});
  if(LEGACY_AR)AR.forEach(a=>$$(a[0]).forEach(e=>{e.style.height=(boxW(e)/a[1]).toFixed(3)+'px'}));
}
if(LEGACY_CQW||LEGACY_AR){let q=0;const sched=()=>{if(!q)q=requestAnimationFrame(()=>{q=0;legacyFit()})};new MutationObserver(sched).observe(document.body,{childList:true,subtree:true})}

/* ---------- Header: ícones, sino, perfil ---------- */"""


def main():
    legacy_out = None
    if "--legacy-test" in sys.argv:
        legacy_out = os.path.abspath(sys.argv[sys.argv.index("--legacy-test") + 1])
    legacy = legacy_out is not None
    out_path = legacy_out or OUT

    ref_path = glob.glob(os.path.join(REF_DIR, "resp_02_*_index.html"))[0]
    html = open(ref_path, encoding="utf-8").read()

    # ------------------------------------------------------------------ head
    html = sub(html, """<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@300;400;500;600;700;800&family=Cinzel:wght@400;500;600&family=Oswald:wght@500;700&family=Montserrat:wght@300;500;700;800&display=swap" rel="stylesheet">
<script src="https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4"></script>
""", """<!-- 16:9: o Tailwind (preflight + .ring) e as fontes foram embutidos: o arquivo roda sem internet -->
<style id="tailwind">
%s</style>
""" % tailwind_css())

    # ------------------------------------------------------------------ CSS
    start = html.index("<style>\n/* =========================================================\n   PRIME ON")
    end = html.index("</style>", start)
    css = app_css(html[start + len("<style>\n"):end], legacy)
    html = html[:start + len("<style>\n")] + css + html[end:]

    # fonts after the app stylesheet
    html = sub(html, "</style>\n</head>",
              "</style>\n<style id=\"fonts\">\n/* Fontes do Google Fonts (subconjunto latino), embutidas */\n%s\n</style>\n</head>"
              % font_faces())

    # ------------------------------------------------------------------ body
    html = sub(html, '<body data-view="home">\n\n<header id="hdr">',
              '<body data-view="home">\n\n<!-- 16:9: tudo fica dentro de #view; a página rola em #scroll -->\n'
              '<div id="view"><div id="scroll">\n<header id="hdr">')
    html = sub(html, '<main id="app"></main>\n<div id="modal" aria-modal="true" role="dialog"></div>\n',
              '<main id="app"></main>\n</div>\n<div id="modal" aria-modal="true" role="dialog"></div>\n')
    html = sub(html, '<div id="toast" role="status"></div>\n\n<script>',
              '<div id="toast" role="status"></div>\n</div>\n\n<script>')

    # the hosting platform's analytics script is not part of the app
    html = sub(html, """<script type="module" src="https://static.cloudflareinsights.com/beacon.min.js/""",
              """<!--<script type="module" src="https://static.cloudflareinsights.com/beacon.min.js/""")
    html = sub(html, """crossorigin="anonymous"></script>
</body>""", """crossorigin="anonymous"></script>-->
</body>""")

    # ------------------------------------------------------------------ JS
    html = sub(html, "const y=window.scrollY;", "const y=scroller.scrollTop;", 2)
    html = sub(html, "if(keepFocus){window.scrollTo(0,y);", "if(keepFocus){scroller.scrollTop=y;")
    html = sub(html, "render(false);window.scrollTo(0,0);", "render(false);scroller.scrollTop=0;")
    html = sub(html, "render();window.scrollTo(0,y);", "render();scroller.scrollTop=y;")
    html = sub(html, "addEventListener('scroll',()=>hdr.classList.toggle('solid',S.view!=='home'||scrollY>30),{passive:true});",
              "scroller.addEventListener('scroll',()=>hdr.classList.toggle('solid',S.view!=='home'||scroller.scrollTop>30),{passive:true});")
    html = sub(html, "S.view!=='home'||window.scrollY>30);", "S.view!=='home'||scroller.scrollTop>30);")
    html = sub(html, "P.sy=window.scrollY", "P.sy=scroller.scrollTop")
    html = sub(html, "render(false);window.scrollTo(0,P.sy||0);", "render(false);scroller.scrollTop=P.sy||0;")
    if "window.scroll" in html:
        raise SystemExit("window scroll reference left in the JS")

    supports = "!(window.CSS&&CSS.supports&&CSS.supports(%r,%r))"
    fit_js = (FIT_JS.replace("__LEGACY_CQW__", "true" if legacy else supports % ("font-size", "1cqw"))
              .replace("__LEGACY_AR__", "true" if legacy else supports % ("aspect-ratio", "1/1")))
    html = sub(html, """/* ---------- Header: ícones, sino, perfil ---------- */""", fit_js)

    html = sub(html, "renderBell();renderUser();render(false);",
              """fit();addEventListener('resize',fit);addEventListener('orientationchange',fit);
document.addEventListener('fullscreenchange',fit);document.addEventListener('webkitfullscreenchange',fit);
renderBell();renderUser();render(false);legacyFit();""")

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as handle:
        handle.write(html)
    print("wrote %s (%d bytes, %d lines)" % (os.path.relpath(out_path, ROOT), len(html.encode("utf-8")),
                                             html.count("\n") + 1))


if __name__ == "__main__":
    main()
