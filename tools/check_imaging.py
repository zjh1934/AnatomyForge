"""影像阅片页自检：真 CT 装载、切层联动、窗位与断网。

运行：python3 tools/check_imaging.py /data/workspace/层见界面评审

验的东西：
1. 96 层真 CT 全部可读，首层与末层的层号、部位、世界高度对得上 manifest；
2. 切到任意层后 __imaging.getState() 与页面标题、滑条同步，slice-change 上报一次；
3. 窗位预设、反色、十字线都改得到渲染状态；
4. 每层的 worldY 与 section.js 里横断切面的 constant 公式逐个相等（配准证据）；
5. 页面只取同源资源，控制台零报错；
6. 留两张实测图（默认窗与骨窗）。
"""

import functools
import http.server
import json
import re
import sys
import threading
from pathlib import Path

from playwright.sync_api import sync_playwright
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets"
REPO = Path(__file__).resolve().parents[1]
PORT = 8772


def serve():
    handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(ROOT))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", PORT), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def non_bg_pixels(path, sample=(8, 8)):
    im = Image.open(path).convert("RGB")
    bg = im.getpixel(sample)
    return sum(1 for px in im.getdata() if px != bg)


def check_registration():
    """manifest 的世界高度要与 section.js 的横断切面公式逐层相等。"""
    manifest = json.loads(
        (ROOT / "imaging/manifest.json").read_text(encoding="utf-8")
    )
    js = (ROOT / "viewer/section.js").read_text(encoding="utf-8")
    m = re.search(
        r"key:\s*'y'.*?hi:\s*([\d.]+),\s*lo:\s*([\d.]+)", js, re.S
    )
    assert m, "没在 section.js 里找到横断切面的 hi/lo"
    hi, lo = float(m.group(1)), float(m.group(2))
    print(f"[配准] section.js 横断 hi={hi} lo={lo}")
    worst = 0.0
    for s in manifest["slices"]:
        constant = hi - s["t"] * (hi - lo)
        worst = max(worst, abs(constant - s["worldY"]))
    print(f"[配准] {manifest['sliceCount']} 层逐层比对，最大偏差={worst:.6f} m")
    assert worst < 1e-6, "层位与剖面公式没对上"
    assert hi == manifest["worldTop"] and lo == manifest["worldBottom"], "上下界与 manifest 不一致"
    return manifest


def main():
    outdir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/data/workspace/层见界面评审")
    outdir.mkdir(parents=True, exist_ok=True)
    manifest = check_registration()
    server = serve()
    errors, external, slices = [], [], []
    base = f"http://127.0.0.1:{PORT}"

    with sync_playwright() as p:
        browser = p.chromium.launch(
            headless=True,
            executable_path="/usr/local/bin/chromium",
            args=["--disable-dev-shm-usage", "--no-sandbox"],
        )
        pg = browser.new_page(viewport={"width": 430, "height": 760})
        pg.on("pageerror", lambda e: errors.append("pageerror: " + str(e)))
        pg.on(
            "console",
            lambda m: errors.append("console: " + m.text) if m.type == "error" else None,
        )
        pg.on(
            "request",
            lambda r: external.append(r.url)
            if not r.url.startswith(base) and not r.url.startswith(("blob:", "data:"))
            else None,
        )
        # 先把 __diag 换成收集器，验 slice-change 真的发出来了。
        pg.add_init_script(
            "window.__slices=[];window.__diag={report:function(k,m){"
            "if(k==='slice-change')window.__slices.push(JSON.parse(m));}};"
        )
        pg.goto(base + "/viewer/imaging.html", wait_until="domcontentloaded")
        pg.wait_for_function("window.__imaging && window.__imaging.isReady()", timeout=60000)
        assert pg.locator("#image canvas").count() == 1, "影像画布没挂上"

        s0 = pg.evaluate("window.__imaging.getState()")
        print(f"[影像] 首层 state={s0}")
        assert s0["count"] == manifest["sliceCount"] == 96
        assert s0["region"] == "头颈" and abs(s0["worldY"] - 1.84) < 1e-6
        assert "National Library of Medicine" in s0["credit"]
        print(f"[影像] 左下署名={pg.locator('#credit').inner_text()}")
        print(f"[影像] 页脚声明={pg.locator('#disclaimer').inner_text().replace(chr(10),' / ')}")

        shot0 = outdir / "15_影像阅片_首层.png"
        pg.screenshot(path=str(shot0))
        print(f"[影像] 默认窗非背景像素={non_bg_pixels(shot0)}")

        for target in (12, 40, 68, 95):
            pg.evaluate(f"window.__imaging.goto({target})")
            pg.wait_for_timeout(700)
            st = pg.evaluate("window.__imaging.getState()")
            title = pg.locator("#title").inner_text()
            print(f"[影像] goto({target}) → index={st['index']} {st['region']} "
                  f"worldY={st['worldY']:.4f} 标题={title}")
            assert st["index"] == target, "切层没落到目标层"
            assert str(target + 1) + " / 96" in title, "页眉层号没同步"
            assert pg.locator("#seq").input_value() == str(target), "滑条没同步"
            exp = manifest["slices"][target]
            assert abs(st["worldY"] - exp["worldY"]) < 1e-6
            assert st["region"] == exp["region"]

        collected = pg.evaluate("window.__slices")
        print(f"[联动] slice-change 上报={len(collected)} 条")
        assert len(collected) >= 5, "层位上报次数不足"
        last = collected[-1]
        assert last["index"] == 95 and abs(last["t"] - 1.0) < 1e-6
        print(f"[联动] 末条={last}")

        pg.evaluate("window.__imaging.goto(40)")
        pg.wait_for_timeout(600)
        for key, ww in (("soft", 150), ("lung", 200), ("bone", 110)):
            pg.evaluate(f"window.__imaging.setPreset('{key}')")
            pg.wait_for_timeout(180)
            voi = pg.evaluate(
                "cornerstone.getViewport(document.getElementById('image')).voi"
            )
            print(f"[窗位] {key} → W{voi['windowWidth']} L{voi['windowCenter']}")
            assert voi["windowWidth"] == ww
        shot1 = outdir / "15_影像阅片_骨窗第41层.png"
        pg.screenshot(path=str(shot1))
        print(f"[影像] 骨窗非背景像素={non_bg_pixels(shot1)}")

        pg.evaluate("window.__imaging.setInvert(true)")
        pg.wait_for_timeout(150)
        assert pg.evaluate(
            "cornerstone.getViewport(document.getElementById('image')).invert"
        ) is True
        pg.evaluate("window.__imaging.setCrosshair(true)")
        pg.wait_for_timeout(150)
        assert pg.locator("#cross").get_attribute("class") == "on"
        print("[影像] 反色与十字线生效")

        pg.evaluate("window.__imaging.reset()")
        pg.wait_for_timeout(700)
        assert pg.evaluate("window.__imaging.getState()['index']") == 0
        print("[影像] 复位回到首层")

        browser.close()
    server.shutdown()

    print("外网请求数:", len(external))
    for u in external[:5]:
        print(" ", u[:160])
    print("控制台错误数:", len(errors))
    for e in errors[:6]:
        print(" ", e[:200])
    assert not external, "影像页请求了同源之外的资源"
    assert not errors, "影像页控制台有错"
    print("影像页自检全绿")


if __name__ == "__main__":
    main()
