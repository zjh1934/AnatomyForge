"""在本地把三轴剖面页跑一遍：起一个静态服务，用 Chromium 打开，等几何装完，
拖一根切面，核对控制台与页面状态，留两张实测截图。

运行：python3 tools/check_section_view.py /data/workspace/层见界面评审
"""

import functools
import http.server
import sys
import threading
from pathlib import Path

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets"


def serve():
    handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(ROOT))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 8765), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def main():
    outdir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/data/workspace/层见界面评审")
    outdir.mkdir(parents=True, exist_ok=True)
    server = serve()
    errors = []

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
        page = browser.new_page(viewport={"width": 430, "height": 760})
        external = []
        page.on("console", lambda m: errors.append("console: " + m.text) if m.type == "error" else None)
        page.on("pageerror", lambda e: errors.append("pageerror: " + str(e)))
        page.on("request", lambda r: external.append(r.url) if not r.url.startswith("http://127.0.0.1:8765/") else None)
        page.goto("http://127.0.0.1:8765/viewer/section.html", wait_until="domcontentloaded")
        page.wait_for_function("window.__section && window.__section.isReady()", timeout=240000)
        status = page.locator("#status").inner_text()
        print("加载完成:", status)
        page.screenshot(path=str(outdir / "13_三轴剖面_浏览器实测.png"))

        page.evaluate("window.__section.setSlice('y', 0.46)")
        page.evaluate("window.__section.setSlice('z', 0.3)")
        page.wait_for_timeout(1200)
        print("切面状态:", page.evaluate("window.__section.isReady()"))
        cut_png = outdir / "13_三轴剖面_切开实测.png"
        page.screenshot(path=str(cut_png))

        page.evaluate("window.__section.setView('top')")
        page.wait_for_timeout(900)
        top_png = outdir / "13_三轴剖面_俯视实测.png"
        page.screenshot(path=str(top_png))

        page.evaluate("window.__section.setView('front')")
        page.evaluate("window.__section.setXray(true)")
        page.wait_for_timeout(900)
        page.screenshot(path=str(outdir / "13_三轴剖面_透视实测.png"))

        # 双击把旋转中心挪到点中的结构：前后取一次 controls.target 比对。
        page.evaluate("window.__section.setXray(false)")
        before = page.evaluate("window.__section.getTarget()")
        page.mouse.dblclick(215, 380)
        page.wait_for_timeout(400)
        after = page.evaluate("window.__section.getTarget()")
        moved = any(abs(a - b) > 1e-4 for a, b in zip(before, after))
        print("双击设旋转中心:", before, "→", after, "生效=", moved)

        # 说名字定位：标准名、口语叫法、英文术语各试一批，命中就出橙框与教学卡。
        page.evaluate("""() => {
            window.__events = [];
            window.__diag = { report: (k, m) => { window.__events.push([k, String(m)]); } };
        }""")
        words = ["股骨", "心脏", "胃", "肝", "肺", "大脑", "大胯骨", "下巴",
                 "femur", "heart", "liver", "stomach"]
        hits = 0
        for w in words:
            page.evaluate("(w) => window.__section.focusByName(w)", w)
            if "没找到" not in page.locator("#card .t").inner_text():
                hits += 1
        print("说名字定位命中:", hits, "/", len(words))
        assert hits >= len(words) - 1, "定位命中率不达标"

        # 点「存这一层」拿到断面状态，拼成书签串再还原，层位与相机要回来。
        page.evaluate("window.__section.reset()")
        page.evaluate("window.__section.setSlice('y', 0.42)")
        page.evaluate("window.__section.focusByName('股骨')")
        page.locator("#save-layer").click()
        events = page.evaluate("window.__events")
        saved = [m for k, m in events if k == "section-bookmark"]
        assert saved, "存这一层没有上报状态"
        import json
        state = json.loads(saved[-1])
        line = "|".join([
            "这一层的笔记", state["zh"], state["label"], state["axis"],
            str(state["t"]), ",".join(map(str, state["target"])),
            ",".join(map(str, state["camera"])), state["fma"],
        ])
        page.evaluate("window.__section.restoreBookmark(" + json.dumps(line) + ")")
        restored = page.evaluate(
            "(a) => window.__section.getState().sliceT[a]", state["axis"],
        )
        print("剖面书签往返:", round(state["t"], 4), "→", round(restored, 4))
        assert abs(restored - state["t"]) < 1e-6, "书签层位没还原"
        page.screenshot(path=str(outdir / "16_剖面_定位与书签实测.png"))

        from PIL import Image
        def orange_pixels(path):
            im = Image.open(path).convert("RGB")
            return sum(
                1 for r, g, b in im.getdata()
                if 150 < r < 250 and 95 < g < 195 and b < 150
            )
        print("暖橙断面像素（正面/俯视）:", orange_pixels(cut_png), orange_pixels(top_png))

        info = page.evaluate("""() => ({
            canvas: !!document.querySelector('canvas'),
            width: document.querySelector('canvas')?.width || 0,
            slices: window.__section.isReady(),
            gl: (() => { const c=document.querySelector('canvas'); return !!(c && (c.getContext('webgl2')||c.getContext('webgl'))); })()
        })""")
        print("渲染检查:", info)
        browser.close()

    server.shutdown()
    print("外网请求数:", len(external))
    print("控制台错误数:", len(errors))
    for e in errors[:8]:
        print(" ", e[:240])


if __name__ == "__main__":
    main()
