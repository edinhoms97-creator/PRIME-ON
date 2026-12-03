#!/usr/bin/env python3
"""Download a reference page (wrapper + preview iframe) and take screenshots.

Usage: python3 fetch_reference_page.py <url> <out_dir>

Everything that is downloaded is written to <out_dir>:
  resp_*.html       every HTML document the browser received
  wrapper_dom.html  the wrapper page after its scripts ran
  app_dom.html      the preview iframe document after its scripts ran
  app_styles.css    the stylesheets of the preview document
  shot_*.png        screenshots at 16:9 and portrait sizes
  report.json       what was found
"""
import asyncio
import json
import os
import sys
import urllib.parse

from playwright.async_api import async_playwright

URL = sys.argv[1]
OUT = sys.argv[2]
os.makedirs(OUT, exist_ok=True)

NAV = ["TV", "Filmes", "Séries", "Novos & Recentes", "Watch List", "Buscar"]
SHOT = 0

SCROLL_JS = """() => {
  const els = [...document.querySelectorAll('*')].filter(e => e.scrollHeight > e.clientHeight + 40);
  els.sort((a, b) => (b.scrollHeight - b.clientHeight) - (a.scrollHeight - a.clientHeight));
  const e = els[0] || document.scrollingElement || document.documentElement;
  e.scrollTop = e.scrollTop + Math.round(e.clientHeight * 0.8);
  return {tag: e.tagName, cls: String(e.className), sh: e.scrollHeight, ch: e.clientHeight, top: e.scrollTop};
}"""

TOP_JS = """() => {
  const els = [...document.querySelectorAll('*')].filter(e => e.scrollHeight > e.clientHeight + 40);
  els.sort((a, b) => (b.scrollHeight - b.clientHeight) - (a.scrollHeight - a.clientHeight));
  const e = els[0] || document.scrollingElement || document.documentElement;
  e.scrollTop = 0;
  return true;
}"""

HIDE_BANNER = ".floating-banner{display:none!important}"


def safe(name):
    return "".join(c if c.isalnum() or c in "-_." else "_" for c in str(name))


async def snap(page, report, name):
    global SHOT
    SHOT += 1
    path = os.path.join(OUT, "shot_%02d_%s.png" % (SHOT, safe(name)))
    try:
        await page.screenshot(path=path)
        report["shots"].append({"name": name, "file": os.path.basename(path)})
    except Exception as exc:  # noqa: BLE001
        print("screenshot failed:", name, exc)


async def click_text(frame, text):
    roots = [frame.locator("nav, header").first, frame]
    for root in roots:
        for exact in (True, False):
            try:
                loc = root.get_by_text(text, exact=exact)
                count = await loc.count()
            except Exception:  # noqa: BLE001
                continue
            for i in range(count):
                el = loc.nth(i)
                try:
                    if await el.is_visible():
                        await el.click(timeout=3000)
                        return True
                except Exception:  # noqa: BLE001
                    continue
    return False


async def dump_frame(frame, name, report):
    try:
        content = await frame.content()
        with open(os.path.join(OUT, name), "w", encoding="utf-8") as handle:
            handle.write(content)
        report[name] = len(content)
    except Exception as exc:  # noqa: BLE001
        report[name + "_error"] = str(exc)


async def run():
    report = {"url": URL, "documents": [], "shots": []}
    async with async_playwright() as p:
        browser = await p.chromium.launch(headless=True, args=["--no-sandbox", "--disable-gpu"])
        ctx = await browser.new_context(viewport={"width": 1280, "height": 720})
        page = await ctx.new_page()

        async def on_response(resp):
            try:
                ct = (resp.headers or {}).get("content-type", "")
                if resp.request.resource_type == "document" or "text/html" in ct:
                    body = await resp.body()
                    u = urllib.parse.urlparse(resp.url)
                    path = (u.path.strip("/") or "index")[:60]
                    name = "resp_%02d_%s_%s.html" % (len(report["documents"]), safe(u.netloc), safe(path))
                    with open(os.path.join(OUT, name), "wb") as handle:
                        handle.write(body)
                    report["documents"].append({
                        "url": resp.url,
                        "status": resp.status,
                        "content_type": ct,
                        "file": name,
                        "bytes": len(body),
                    })
            except Exception as exc:  # noqa: BLE001
                print("response save failed:", exc)

        page.on("response", on_response)
        await page.goto(URL, wait_until="load", timeout=60000)
        await page.wait_for_timeout(3000)
        try:
            await page.add_style_tag(content=HIDE_BANNER)
        except Exception as exc:  # noqa: BLE001
            print("banner hide failed:", exc)

        frames = page.frames[1:]
        report["frame_urls"] = [f.url for f in page.frames]
        app = frames[0] if frames else page.main_frame

        await dump_frame(page.main_frame, "wrapper_dom.html", report)
        await dump_frame(app, "app_dom.html", report)
        try:
            css = await app.evaluate(
                "() => [...document.styleSheets].map(s => { try { return [...s.cssRules]"
                ".map(r => r.cssText).join('\\n'); } catch (e) { return ''; } }).join('\\n')"
            )
            with open(os.path.join(OUT, "app_styles.css"), "w", encoding="utf-8") as handle:
                handle.write(css)
            report["css_bytes"] = len(css)
        except Exception as exc:  # noqa: BLE001
            report["css_error"] = str(exc)

        await snap(page, report, "home_1280x720")

        for i in range(8):
            try:
                state = await app.evaluate(SCROLL_JS)
            except Exception as exc:  # noqa: BLE001
                report.setdefault("scroll_errors", []).append(str(exc))
                break
            await page.wait_for_timeout(500)
            await snap(page, report, "home_scroll_%d" % (i + 1))
            if state.get("top", 0) + state.get("ch", 0) >= state.get("sh", 0) - 4:
                break
        try:
            await app.evaluate(TOP_JS)
        except Exception:  # noqa: BLE001
            pass

        for label in NAV:
            ok = await click_text(app, label)
            await page.wait_for_timeout(900)
            await snap(page, report, "nav_%s_%s" % (label, "ok" if ok else "miss"))
            if ok:
                try:
                    await app.evaluate(SCROLL_JS)
                    await page.wait_for_timeout(500)
                    await snap(page, report, "nav_%s_scroll" % label)
                    await app.evaluate(TOP_JS)
                except Exception:  # noqa: BLE001
                    pass

        await click_text(app, "Home")
        await page.wait_for_timeout(900)
        if await click_text(app, "Assistir"):
            await page.wait_for_timeout(2500)
            await snap(page, report, "player_1280x720")
        if await click_text(app, "Mais informações"):
            await page.wait_for_timeout(1500)
            await snap(page, report, "details_1280x720")
        await ctx.close()

        for width, height in ((1920, 1080), (1600, 900), (430, 932)):
            context = await browser.new_context(viewport={"width": width, "height": height})
            other = await context.new_page()
            await other.goto(URL, wait_until="load", timeout=60000)
            await other.wait_for_timeout(2500)
            try:
                await other.add_style_tag(content=HIDE_BANNER)
            except Exception:  # noqa: BLE001
                pass
            await snap(other, report, "home_%dx%d" % (width, height))
            await context.close()
        await browser.close()

    with open(os.path.join(OUT, "report.json"), "w", encoding="utf-8") as handle:
        json.dump(report, handle, indent=2, ensure_ascii=False)
    print(json.dumps(report, indent=2, ensure_ascii=False))


asyncio.run(run())
