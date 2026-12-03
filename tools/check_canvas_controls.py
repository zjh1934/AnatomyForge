"""把这一轮新增的三样东西在本地 Chromium 里真跑一遍：

1. 剖面页 / 穴位页的三档底色、30-60-自动帧率、自转桥，读 getState 核对；
2. 离线全量页的注入控制桥（源码从 AnatomyWebView.kt 提取，单一来源），
   验默认骨骼锚把系统勾选项收敛到骨骼，再验 +肌肉 与 全部；
3. 留三张实测截图，控制台错误一并报出来。

运行：python3 tools/check_canvas_controls.py /data/workspace/层见界面评审
"""

import functools
import http.server
import re
import sys
import threading
from pathlib import Path

from playwright.sync_api import sync_playwright
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets"
REPO = Path(__file__).resolve().parents[1]
PORT = 8767


def serve():
    handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(ROOT))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", PORT), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def control_js():
    t = (REPO / "render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt").read_text(
        encoding="utf-8"
    )
    m = re.search(r'private const val ATLAS_CONTROL_JS = """\n(.*?)\n"""', t, re.S)
    if not m:
        raise SystemExit("没从 AnatomyWebView.kt 里找到 ATLAS_CONTROL_JS")
    return m.group(1)


def non_bg_pixels(path, sample=(8, 8)):
    im = Image.open(path).convert("RGB")
    bg = im.getpixel(sample)
    return sum(1 for px in im.getdata() if px != bg)


def main():
    outdir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/data/workspace/层见界面评审")
    outdir.mkdir(parents=True, exist_ok=True)
    server = serve()
    errors = []
    base = f"http://127.0.0.1:{PORT}"
    js = control_js()

    with sync_playwright() as p:
        browser = p.chromium.launch(
            headless=True,
            executable_path="/usr/local/bin/chromium",
            args=[
                "--use-gl=angle",
                "--use-angle=swiftshader",
                "--enable-unsafe-swiftshader",
                "--disable-dev-shm-usage",
                "--no-sandbox",
            ],
        )
        for page_name, url, obj in (
            ("剖面", "/viewer/section.html", "__section"),
            ("穴位", "/viewer/offline.html", "__anatomy"),
        ):
            pg = browser.new_page(viewport={"width": 430, "height": 760})
            pg.on("console", lambda m: errors.append(f"console[{page_name}]: " + m.text)
                  if m.type == "error" else None)
            pg.on("pageerror", lambda e: errors.append(f"pageerror[{page_name}]: " + str(e)))
            pg.goto(base + url, wait_until="domcontentloaded")
            pg.wait_for_function(f"window.{obj} && window.{obj}.isReady()", timeout=240000)
            pg.evaluate(f"window.{obj}.setBackground('paper')")
            pg.evaluate(f"window.{obj}.setFrameRate('30')")
            pg.evaluate(f"window.{obj}.setSpin(true)")
            pg.wait_for_timeout(600)
            state = pg.evaluate(f"window.{obj}.getState()")
            attr = pg.evaluate("document.documentElement.getAttribute('data-bg')")
            print(f"[{page_name}] getState={state} data-bg={attr}")
            assert state["bg"] == "paper" and attr == "paper", f"{page_name} 底色没切过去"
            assert state["fps"] == "30" and state["spin"] is True, f"{page_name} 帧率或自转没生效"
            shot = outdir / f"14_画布底色_纸底_{page_name}.png"
            pg.screenshot(path=str(shot))
            print(f"[{page_name}] 纸底截图非背景像素={non_bg_pixels(shot)}")
            pg.evaluate(f"window.{obj}.setBackground('ink')")
            pg.evaluate(f"window.{obj}.setSpin(false)")
            pg.evaluate(f"window.{obj}.setFrameRate('auto')")
            pg.close()

        # 离线全量：注入控制桥，验证默认骨骼锚与递增加法。
        pg = browser.new_page(viewport={"width": 430, "height": 760})
        pg.on("console", lambda m: errors.append("console[全量]: " + m.text)
              if m.type == "error" else None)
        pg.on("pageerror", lambda e: errors.append("pageerror[全量]: " + str(e)))
        pg.goto(base + "/index.html", wait_until="domcontentloaded")
        pg.wait_for_function("document.querySelectorAll('button').length > 20", timeout=120000)
        before = pg.evaluate("document.querySelectorAll('input[type=checkbox]:checked').length")
        pg.evaluate(js)
        pg.wait_for_function(
            "window.__atlasControl && window.__atlasControl.isReady()", timeout=60000
        )
        pg.wait_for_timeout(900)
        skeleton = pg.evaluate("document.querySelectorAll('input[type=checkbox]:checked').length")
        print(f"[全量] 默认系统勾选 {before} → 骨骼锚后 {skeleton}")
        assert skeleton < before, "骨骼锚没有把系统收敛到骨骼"
        pg.evaluate("window.__atlasControl.addSystem('肌肉')")
        pg.wait_for_timeout(400)
        plus = pg.evaluate("document.querySelectorAll('input[type=checkbox]:checked').length")
        print(f"[全量] +肌肉 后勾选={plus}")
        assert plus > skeleton, "+肌肉 没把肌肉系统加回来"
        pg.evaluate("window.__atlasControl.showAll()")
        pg.wait_for_timeout(400)
        restored = pg.evaluate("document.querySelectorAll('input[type=checkbox]:checked').length")
        print(f"[全量] 全部 后勾选={restored}")
        assert restored >= before, "全部 没有恢复系统显隐"
        pg.screenshot(path=str(outdir / "14_画布底色_离线全量骨骼锚.png"))
        pg.close()
        browser.close()

    server.shutdown()
    print("控制台错误数:", len(errors))
    for e in errors[:8]:
        print(" ", e[:240])
    if errors:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
