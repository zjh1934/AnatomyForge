"""模拟真机上 Android 侧的 gzip 分片处理，验证模型一定能装出来。

AnatomyWebView 现在把 /models/*.bin.gz 用 GZIPInputStream 解开后交给页面，
页面拿到的就是解压后的字节，不再依赖 WebView 的 DecompressionStream，也不受
Content-Encoding 影响。这个脚本同时把 DecompressionStream 置空，模拟一台
老 WebView，三套页面都要能装好模型。

运行：python3 tools/check_gzip_bridge.py /data/workspace/层见界面评审
"""

import functools
import gzip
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


class BridgeHandler(http.server.SimpleHTTPRequestHandler):
    """对 .gz 返回解压后的字节，其余照常当静态文件。"""

    def do_GET(self):
        path = self.path.split("?")[0]
        # Android 侧把 .bin 与 .bin.gz 两条路径都映射到同一份 gzip 解开。
        if path.startswith("/models/") and (path.endswith(".bin") or path.endswith(".bin.gz")):
            target = ROOT / (path.removesuffix(".gz").lstrip("/") + ".gz")
            if target.exists():
                try:
                    data = gzip.decompress(target.read_bytes())
                except OSError as e:
                    self.send_error(500, str(e))
                    return
                self.send_response(200)
                self.send_header("Content-Type", "application/octet-stream")
                self.send_header("Content-Length", str(len(data)))
                self.send_header("Cache-Control", "no-store")
                self.end_headers()
                self.wfile.write(data)
                return
        super().do_GET()

    def log_message(self, *args):
        pass


def serve():
    handler = functools.partial(BridgeHandler, directory=str(ROOT))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 8767), handler)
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
            # 模拟一台不支持 DecompressionStream 的旧 WebView
            page.add_init_script(
                "Object.defineProperty(window, 'DecompressionStream', { value: undefined, configurable: true });"
            )
            page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
            page.on("pageerror", lambda e: errors.append("pageerror: " + str(e)))
            try:
                page.goto("http://127.0.0.1:8767" + path, wait_until="domcontentloaded", timeout=60000)
                page.wait_for_timeout(14000)
                info = page.evaluate("""() => {
                    const c = document.querySelector('canvas');
                    const gl = c && (c.getContext('webgl2') || c.getContext('webgl'));
                    const st = document.getElementById('status');
                    return { canvas: !!c, gl: !!gl, status: (st && st.textContent) || '',
                             body: document.body.innerText.slice(0, 140) };
                }""")
                shot = outdir / f"gzip桥自检_{name}.png"
                page.screenshot(path=str(shot))
                from PIL import Image
                im = Image.open(shot).convert("RGB")
                colored = sum(1 for r, g, b in im.getdata()
                              if (r > 45 or g > 60 or b > 75) and not (r < 30 and g < 45 and b < 60))
                print(f"[{name}] 解压字节 + 无 DecompressionStream → canvas={info['canvas']} "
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
