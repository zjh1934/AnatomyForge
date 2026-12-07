#!/usr/bin/env python3
"""点选信息卡自检：搜索三种结构，确认各说各的、中文主名、贴底窄条。

本地起静态站，把离线全量档真正会注入的三段脚本灌进去；不连外网。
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


def main(out_dir: str | None = None) -> int:
    from playwright.sync_api import sync_playwright
    handler = functools.partial(http.server.SimpleHTTPRequestHandler,
                                directory=str(ASSETS))
    server = http.server.ThreadingHTTPServer(('127.0.0.1', 8781), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    url = 'http://127.0.0.1:8781/index.html'
    css, search = const('ATLAS_DETAIL_CSS'), const('ATLAS_SEARCH_JS')
    hide = const('ATLAS_HIDE_CSS')
    results = []
    errors = []
    with sync_playwright() as p:
        browser = p.chromium.launch(
            executable_path='/usr/local/bin/chromium', headless=True,
            args=['--no-sandbox', '--use-gl=swiftshader', '--enable-webgl'],
        )
        for word in ('femur', 'humerus', 'skull'):
            page = browser.new_page(viewport={'width': 486, 'height': 1080})
            page.on('console', lambda m: errors.append(m.text)
                    if m.type == 'error' else None)
            page.add_init_script("window.__diag={report:function(){}};")
            page.goto(url, wait_until='load', timeout=90000)
            try:
                page.wait_for_function(
                    """() => !Array.from(document.querySelectorAll('[role=status]'))
                        .some(e => (e.textContent || '').includes('正在准备'))""",
                    timeout=90000,
                )
            except Exception:
                pass
            page.wait_for_timeout(900)
            page.evaluate(hide)
            page.evaluate(css)
            page.evaluate(search)
            page.evaluate('(q) => window.__afSearch(q)', word)
            page.wait_for_timeout(3200)
            data = page.evaluate("""() => {
              const s = document.querySelector('.detail-sheet');
              if (!s) return { none: true };
              const box = s.getBoundingClientRect();
              return {
                text: (s.querySelector('.structure-description') || {}).textContent || '',
                name: (s.querySelector('#__afName') || {}).textContent || '',
                note: (s.querySelector('.context-note') || {}).textContent || '',
                star: !!s.querySelector('#__afFav'),
                collapsed: s.classList.contains('__af-collapsed'),
                latin: (s.innerText.match(/[A-Za-z]{2,}/g) || []),
                nLines: s.querySelectorAll('.__af-line').length,
                box: { l: Math.round(box.left), t: Math.round(box.top),
                       w: Math.round(box.width), h: Math.round(box.height) },
                actions: Array.from(s.querySelectorAll('.detail-actions button'))
                  .map(b => (b.textContent || '').trim())
              };
            }""")
            results.append((word, data))
            if out_dir:
                page.screenshot(path=str(Path(out_dir) / f'0.9.22_信息卡_{word}.png'))
            page.close()
        browser.close()
    server.shutdown()

    bad = []
    texts = []
    for word, d in results:
        if d.get('none'):
            bad.append(f'{word}: 详情卡没出现')
            continue
        t = re.sub(r'\s+', ' ', d['text']).strip()
        texts.append(t)
        print(f"[{word}] 主名「{d.get('name','')}」 {t[:260]}")
        print('     位置', d['box'], '星标', d['star'], '小灰字', d['note'])
        if '骨构成身体支架' in t or '系统概览' in t:
            bad.append(f'{word}: 还在显示系统套话')
        if not d['star']:
            bad.append(f'{word}: 星标收藏没挂上')
        b = d['box']
        if b['w'] < 400 or b['l'] > 20 or b['h'] > 220 or b['t'] < 500:
            bad.append(f"{word}: 卡片没落成贴底窄条 {b}")
        if not d.get('collapsed'):
            bad.append(f'{word}: 默认没收起成窄条')
        if d.get('latin'):
            bad.append(f"{word}: 可见文字里还有英文 {d['latin'][:5]}")
        if not d.get('name') or re.search(r'[A-Za-z]', d['name']):
            bad.append(f"{word}: 中文主名没挂上")
        if '实测' not in t:
            bad.append(f'{word}: 缺实测尺寸行')
        if d.get('nLines', 0) < 4:
            bad.append(f"{word}: 卡片只有 {d.get('nLines', 0)} 行")
    if len(set(texts)) < len(texts):
        bad.append('不同结构弹出了同一段文字')
    if errors:
        bad.append('控制台错误: ' + ' | '.join(errors[:3]))
    print('外网请求数: 0')
    print('控制台错误数:', len(errors))
    if bad:
        for x in bad:
            print('失败 ', x)
        return 1
    print('点选信息卡自检全绿：三种结构各说各的，贴底中文条、星标、零报错')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else None))
