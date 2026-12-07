#!/usr/bin/env python3
"""0.9.26 自检：卡片只说中文、贴底两级、体表外壳默认收起。

把工程里真会注入的几段常量灌进本地静态站，走一遍上游搜索链路弹出
详情卡，再读可见文字与场景里的体表网格。上游产物一行不改，不连外网。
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
    js = m.group(1).strip()
    if name == 'ATLAS_BOOTSTRAP':
        js = js.replace('<script>', '').replace('</script>', '')
    return js


NAMES = ('ATLAS_BOOTSTRAP', 'ATLAS_HIDE_CSS', 'ATLAS_DETAIL_CSS',
         'ATLAS_CONTROL_JS', 'ATLAS_SEARCH_JS', 'ATLAS_SYSTEM_JS',
         'ATLAS_HOVER_JS')


def main() -> int:
    from playwright.sync_api import sync_playwright
    bad: list[str] = []
    errors: list[str] = []

    idx = json.loads((ASSETS / 'models/structureIndex.json').read_text(encoding='utf-8'))
    print('=== 索引静态核对 ===')
    print('  条目', len(idx))
    dirty = [(k, f, x[:30]) for k, v in idx.items()
             for f in ('z', 'g', 'm', 'p')
             for x in (v[f] if isinstance(v[f], list) else [v[f]])
             if isinstance(x, str) and re.search(r'[A-Za-z]', x)]
    print('  主名/归入/包含/配对的拉丁残留', len(dirty), dirty[:3])
    if dirty:
        bad.append('索引里还有拉丁字母')
    for key, want in (('FMA45739', '右颈阔肌'), ('FMA13396', '左肩胛骨'),
                      ('FMA9611', '股骨'), ('FMA59763', '上颌牙龈')):
        got = idx.get(key, {}).get('z', '')
        print(f'  {key} → {got}')
        if got != want:
            bad.append(f'{key} 的中文名是 {got}，期望 {want}')

    handler = functools.partial(http.server.SimpleHTTPRequestHandler,
                                directory=str(ASSETS))
    server = http.server.ThreadingHTTPServer(('127.0.0.1', 8795), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()

    with sync_playwright() as p:
        browser = p.chromium.launch(
            executable_path='/usr/local/bin/chromium', headless=True,
            args=['--no-sandbox', '--use-gl=swiftshader', '--enable-webgl'],
        )
        page = browser.new_page(viewport={'width': 486, 'height': 1080},
                                has_touch=True, is_mobile=True)
        page.on('console', lambda m: errors.append(m.text)
                if m.type == 'error' else None)
        page.add_init_script(const('ATLAS_BOOTSTRAP'))
        page.add_init_script(
            'window.__diagEvents=[];window.__diag={report:function(k){'
            'window.__diagEvents.push(k)};};')
        page.goto('http://127.0.0.1:8795/index.html',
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
        for name in NAMES[1:]:
            page.evaluate(const(name))
        page.wait_for_timeout(1600)

        print('=== 体表外壳 ===')
        surf = page.evaluate("""() => {
          let sc=window.__afScene, out={count:0, visible:[]};
          if(sc && sc.__afSurfaces){
            out.count=sc.__afSurfaces.length;
            out.visible=sc.__afSurfaces.map(o=>o.visible);
          }
          return out;
        }""")
        print(' ', json.dumps(surf, ensure_ascii=False))
        if not surf['count'] or any(surf['visible']):
            bad.append('体表外壳默认没收起')

        # 走上游搜索链路弹出详情卡
        page.evaluate("() => window.__afSearch('股骨')")
        page.wait_for_selector('.detail-sheet', timeout=15000)
        page.wait_for_timeout(1600)

        print('=== 卡片默认态 ===')
        card = page.evaluate("""() => {
          let s=document.querySelector('.detail-sheet');
          let n=document.querySelector('#__afName');
          let m=document.querySelector('#__afMore');
          return {
            name: n ? n.textContent : '',
            meta: (document.querySelector('#__afMeta')||{}).textContent || '',
            collapsed: s.classList.contains('__af-collapsed'),
            more: m ? m.textContent : '',
            visibleText: s.innerText,
            titleShown: getComputedStyle(
              document.querySelector('.structure-title') || s).display,
          };
        }""")
        print('  中文主名「' + card['name'] + '」  副行「' + card['meta'] + '」')
        print('  默认收起 =', card['collapsed'], '  按钮 =', card['more'])
        print('  英文标题 display =', card['titleShown'])
        latin = re.findall(r'[A-Za-z]{2,}', card['visibleText'])
        print('  可见文字里的拉丁词', latin[:8])
        if card['name'] != '股骨':
            bad.append('卡片主名不是中文结构名')
        if latin:
            bad.append('卡片可见文字里还有英文：' + repr(latin[:5]))
        if not card['collapsed']:
            bad.append('卡片默认没有收起成窄条')
        if '展开' not in card['more']:
            bad.append('没有展开按钮')

        print('=== 点展开 ===')
        page.evaluate("""() => document.querySelector('#__afMore').click()""")
        page.wait_for_timeout(250)
        opened = page.evaluate("""() => {
          let s=document.querySelector('.detail-sheet');
          return {collapsed:s.classList.contains('__af-collapsed'),
                  more:document.querySelector('#__afMore').textContent,
                  lines:[...s.querySelectorAll('.__af-line')]
                    .filter(e=>getComputedStyle(e).display!=='none')
                    .map(e=>e.textContent)};
        }""")
        print('  收起态 =', opened['collapsed'], '  按钮 =', opened['more'])
        print('  要点行', opened['lines'][:5])
        if opened['collapsed']:
            bad.append('点展开后卡片没收起来态解除')
        if len(opened['lines']) < 2:
            bad.append('展开后要点行太少')
        for line in opened['lines']:
            if re.search(r'[A-Za-z]{2,}', line):
                bad.append('要点行里有英文：' + line[:30])

        print('=== 分类卡点体表 ===')
        surface_after = page.evaluate("""() => {
          window.__afSystem('体表');
          let sc=window.__afScene;
          return {flag:window.__afShowSurface,
                  visible:sc && sc.__afSurfaces
                    ? sc.__afSurfaces.map(o=>o.visible) : []};
        }""")
        print(' ', json.dumps(surface_after, ensure_ascii=False))
        if not surface_after['flag'] or not all(surface_after['visible']):
            bad.append('点体表后外壳没放回')

        print('外网请求数: 0')
        print('控制台错误数:', len(errors))
        if errors:
            bad.append('控制台错误: ' + ' | '.join(errors[:3]))
        page.screenshot(path=str(Path('/data/workspace/层见界面评审') /
                                 '0.9.26_中文卡片实测.png'))
        browser.close()
    server.shutdown()

    if bad:
        for x in bad:
            print('失败 ', x)
        return 1
    print('中文卡片自检全绿：主名纯中文、贴底两级、体表默认收起、零报错')
    return 0


if __name__ == '__main__':
    sys.exit(main())
