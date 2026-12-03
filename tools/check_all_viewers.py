"""把三套本机页在同一台 Chromium 里跑一遍，看模型是不是真渲染出来。

几何分片在构建期已解成裸 .bin，页面 fetch 到的就是静态字节。这里统一把
DecompressionStream 置空，模拟一台不带自动解压能力的 WebView，确认三页
照样装得起来；顺带核对 canvas、WebGL、非背景像素与控制台错误。

运行：python3 tools/check_all_viewers.py /data/workspace/层见界面评审
"""

import functools
import http.server
import sys
import threading
from pathlib import Path

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets"
PAGES = [
    ("离线全量", "/index.html", 240000),
    ("离线穴位", "/viewer/offline.html", 120000),
    ("三轴剖面", "/viewer/section.html", 240000),
]


def serve():
    handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(ROOT))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 8766), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def main():
    outdir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/data/workspace/层见界面评审")
    outdir.mkdir(parents=True, exist_ok=True)
    server = serve()
    with sync_playwright() as p:
        browser = p.chromium.launch(
            headless=True,
            executable_path="/usr/local/bin/chromium",
            args=["--use-gl=angle", "--use-angle=swiftshader", "--enable-unsafe-swiftshader",
                  "--disable-dev-shm-usage", "--no-sandbox"],
        )
        for name, path, timeout in PAGES:
            errors = []
            page = browser.new_page(viewport={"width": 430, "height": 760})
            # 模拟一台没有 DecompressionStream 的 WebView：页面只读裸 .bin 也能装好。
            page.add_init_script(
                "Object.defineProperty(window, 'DecompressionStream', { value: undefined, configurable: true });"
            )
            page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
            page.on("pageerror", lambda e: errors.append("pageerror: " + str(e)))
            try:
                page.goto("http://127.0.0.1:8766" + path, wait_until="domcontentloaded", timeout=60000)
                page.wait_for_timeout(12000)
                info = page.evaluate("""() => {
                    const c = document.querySelector('canvas');
                    const gl = c && (c.getContext('webgl2') || c.getContext('webgl'));
                    return {
                        canvas: !!c,
                        cssW: c ? c.clientWidth : 0,
                        cssH: c ? c.clientHeight : 0,
                        gl: !!gl,
                        status: (document.getElementById('status') || {}).textContent || '',
                        title: document.title,
                        bodyText: document.body.innerText.slice(0, 160)
                    };
                }""")
                # 数一下非背景色像素，确认画布上真有东西
                shot = outdir / f"浏览器自检_{name}.png"
                page.screenshot(path=str(shot))
                from PIL import Image
                im = Image.open(shot).convert("RGB")
                colored = sum(
                    1 for r, g, b in im.getdata()
                    if (r > 45 or g > 60 or b > 75) and not (r < 30 and g < 45 and b < 60)
                )
                print(f"[{name}] {path} → canvas={info['canvas']} {info['cssW']}x{info['cssH']} "
                      f"gl={info['gl']} 非背景像素={colored}")
                print(f"  状态={info['status'][:100]!r}")
                print(f"  控制台错误={len(errors)}", errors[:2])
            except Exception as e:
                print(f"[{name}] 打开失败: {str(e)[:200]}")
            page.close()
        browser.close()
    server.shutdown()


if __name__ == "__main__":
    main()
