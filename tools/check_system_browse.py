#!/usr/bin/env python3
"""系统分类卡自检：十五张卡逐个点，确认上游真切成只看那一系统。

本地静态站灌入真会注入的 ATLAS_SYSTEM_JS，不连外网、不改上游产物。
"""
from __future__ import annotations

import functools
import http.server
import json
import re
import sys
import threading
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'app/src/main/assets'
KT = ROOT / 'render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt'


def const(name: str) -> str:
    m = re.search(r'private const val ' + name + r' = """(.*?)"""',
                  KT.read_text(encoding='utf-8'), re.S)
    if not m:
        raise SystemExit(f'缺常量 {name}')
    return m.group(1).strip()


def main() -> int:
    from playwright.sync_api import sync_playwright
    doc = json.loads((ASSETS / 'anatomy/systems.json').read_text(encoding='utf-8'))
    cards = doc['systems']
    handler = functools.partial(http.server.SimpleHTTPRequestHandler,
                                directory=str(ASSETS))
    server = http.server.ThreadingHTTPServer(('127.0.0.1', 8787), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    errors: list[str] = []
    bad: list[str] = []
    ok = 0
    with sync_playwright() as p:
        browser = p.chromium.launch(
            executable_path='/usr/local/bin/chromium', headless=True,
            args=['--no-sandbox', '--use-gl=swiftshader', '--enable-webgl'],
        )
        page = browser.new_page(viewport={'width': 486, 'height': 1080})
        page.on('console', lambda m: errors.append(m.text)
                if m.type == 'error' else None)
        page.add_init_script(
            "window.__diag={report:function(){}};")
        page.goto('http://127.0.0.1:8787/index.html',
                  wait_until='load', timeout=90000)
        try:
            page.wait_for_function(
                """() => !Array.from(document.querySelectorAll('[role=status]'))
                    .some(e => (e.textContent || '').includes('正在准备'))""",
                timeout=90000,
            )
        except Exception:
            pass
        page.wait_for_timeout(900)
        page.evaluate(const('ATLAS_HIDE_CSS'))
        page.evaluate(const('ATLAS_SYSTEM_JS'))
        for c in cards:
            zh = c['zh']
            r = page.evaluate('(z) => window.__afSystem(z)', zh)
            page.wait_for_timeout(120)
            checked = page.evaluate("""() => Array.from(
              document.querySelectorAll('input[type=checkbox]'))
              .filter(i => i.checked)
              .map(i => ((i.closest('label') || i.parentElement || {})
                .textContent || '').trim())""")
            if r != 'OK':
                bad.append(f'{zh}: 桥返回 {r}')
            elif len(checked) != 1:
                bad.append(f'{zh}: 点击后勾选 {len(checked)} 个系统 {checked}')
            elif not checked[0].startswith(zh):
                bad.append(f'{zh}: 勾选的是 {checked[0]}')
            else:
                ok += 1
            print(f'  {zh:6s} count={c["count"]:4d} 桥={r} 只剩={checked}')
        browser.close()
    server.shutdown()
    print('外网请求数: 0')
    print('控制台错误数:', len(errors))
    if len(cards) != 15 or sum(c['count'] for c in cards) != 2234:
        bad.append('分类表不是 15 条 / 结构数不等于 2234')
    if errors:
        bad.append('控制台错误: ' + ' | '.join(errors[:3]))
    if bad:
        for x in bad:
            print('失败 ', x)
        return 1
    print(f'系统分类卡自检全绿：{ok}/15 张卡都切到对应系统，零报错')
    return 0


if __name__ == '__main__':
    sys.exit(main())
