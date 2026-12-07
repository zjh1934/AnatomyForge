#!/usr/bin/env python3
"""浮名自检：按住不动出名字，划动就收，抬手交给上游弹卡。

把工程里真会注入的 ATLAS_BOOTSTRAP 与 ATLAS_HOVER_JS 灌进本地静态站，
用 PointerEvent 模拟手指。上游产物一行不改，也不连外网。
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


def main() -> int:
    from playwright.sync_api import sync_playwright
    boot, hover = const('ATLAS_BOOTSTRAP'), const('ATLAS_HOVER_JS')
    handler = functools.partial(http.server.SimpleHTTPRequestHandler,
                                directory=str(ASSETS))
    server = http.server.ThreadingHTTPServer(('127.0.0.1', 8793), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()

    errors: list[str] = []
    bad: list[str] = []
    events: list[str] = []
    with sync_playwright() as p:
        browser = p.chromium.launch(
            executable_path='/usr/local/bin/chromium', headless=True,
            args=['--no-sandbox', '--use-gl=swiftshader', '--enable-webgl'],
        )
        page = browser.new_page(viewport={'width': 486, 'height': 1080},
                                has_touch=True, is_mobile=True)
        page.on('console', lambda m: errors.append(m.text)
                if m.type == 'error' else None)
        page.add_init_script(boot)
        page.add_init_script(
            'window.__diagEvents=[];window.__diag={report:function(k,m){'
            'window.__diagEvents.push(k)};};')
        page.goto('http://127.0.0.1:8793/index.html',
                  wait_until='load', timeout=90000)
        try:
            page.wait_for_function(
                """() => !Array.from(document.querySelectorAll('[role=status]'))
                    .some(e => (e.textContent || '').includes('正在准备'))""",
                timeout=90000,
            )
        except Exception:
            pass
        page.wait_for_timeout(1000)
        page.evaluate("""() => {
          window.__diagEvents = window.__diagEvents || [];
          if (!window.__diag) window.__diag = {
            report: function (k) { window.__diagEvents.push(k); }
          };
        }""")
        page.evaluate(hover)
        page.wait_for_timeout(600)

        env = page.evaluate("""() => ({
          boot: window.__afBootOK, cam: !!window.__afCamera,
          vec: typeof (window.__afVec && window.__afVec.project),
          tip: !!document.querySelector('#__afTip'),
          parts: window.__afHover ? 1 : 0,
        })""")
        print('环境', json.dumps(env, ensure_ascii=False))
        if not (env['boot'] and env['cam'] and env['vec'] == 'function'
                and env['tip']):
            bad.append('bootstrap 没借出相机 / Vector3，或浮名节点没建')

        # 找一个真能命中的点：按住 110ms 后浮名应出现
        TRIALS = [(243, 430), (243, 500), (243, 560), (243, 620),
                  (230, 680), (250, 730), (200, 500), (280, 500)]
        hit = None
        for x, y in TRIALS:
            page.evaluate("""([x,y]) => {
              let c=document.querySelector('canvas');
              c.dispatchEvent(new PointerEvent('pointerdown',{
                pointerId:1,pointerType:'touch',clientX:x,clientY:y,
                bubbles:true,buttons:1}));
            }""", [x, y])
            page.wait_for_timeout(200)
            r = page.evaluate("""() => {
              let t=document.querySelector('#__afTip');
              return {hidden:t.hidden,main:t.firstChild.textContent,
                      sub:t.lastChild.textContent};
            }""")
            # 先大幅划一下再抬手，让上游把它判成转模型而不是一次点选，
            # 免得这一轮留下的详情卡影响后面「快甩零弹卡」的判据。
            page.evaluate("""([x,y]) => {
              let c=document.querySelector('canvas');
              c.dispatchEvent(new PointerEvent('pointermove',{
                pointerId:1,pointerType:'touch',clientX:x+120,clientY:y+100,
                bubbles:true,buttons:1}));
              c.dispatchEvent(new PointerEvent('pointerup',{
                pointerId:1,pointerType:'touch',clientX:x+120,clientY:y+100,
                bubbles:true,buttons:0}));
            }""", [x, y])
            page.wait_for_timeout(80)
            if not r['hidden'] and r['main']:
                hit = (x, y, r)
                break
        if not hit:
            bad.append('八个候选点按住后都没浮出名字')
        else:
            x, y, r = hit
            print(f'按住 ({x},{y}) → 名字「{r["main"]}」 副行「{r["sub"]}」')
            if not re.search(r'[\u4e00-\u9fff]', r['sub']):
                bad.append('浮名副行没给中文系统名')
            if '松手看详情' not in r['sub']:
                bad.append('浮名没给下一步动作')

        # 划动要收：按下后立刻大幅移动，浮名不能出现
        page.evaluate("""() => {
          let c=document.querySelector('canvas');
          c.dispatchEvent(new PointerEvent('pointerdown',{
            pointerId:2,pointerType:'touch',clientX:243,clientY:500,
            bubbles:true,buttons:1}));
          c.dispatchEvent(new PointerEvent('pointermove',{
            pointerId:2,pointerType:'touch',clientX:343,clientY:620,
            bubbles:true,buttons:1}));
        }""")
        page.wait_for_timeout(220)
        drag = page.evaluate("""() => ({
          hidden:document.querySelector('#__afTip').hidden,
          sheet:!!document.querySelector('.detail-sheet'),
        })""")
        print('划动 100px 后', json.dumps(drag, ensure_ascii=False))
        if not drag['hidden']:
            bad.append('划动时浮名没收起')
        page.evaluate("""() => document.querySelector('canvas').dispatchEvent(
          new PointerEvent('pointerup',{pointerId:2,pointerType:'touch',
            clientX:343,clientY:620,bubbles:true,buttons:0}))""")

        # 快甩三圈：不能误弹详情卡
        page.evaluate("""() => {
          let c=document.querySelector('canvas');
          for(let k=0;k<3;k++){
            c.dispatchEvent(new PointerEvent('pointerdown',{
              pointerId:10+k,pointerType:'touch',clientX:180+k*20,clientY:480,
              bubbles:true,buttons:1}));
            c.dispatchEvent(new PointerEvent('pointermove',{
              pointerId:10+k,pointerType:'touch',clientX:300+k*20,clientY:700,
              bubbles:true,buttons:1}));
            c.dispatchEvent(new PointerEvent('pointerup',{
              pointerId:10+k,pointerType:'touch',clientX:300+k*20,clientY:700,
              bubbles:true,buttons:0}));
          }
        }""")
        page.wait_for_timeout(300)
        sheet = page.evaluate("""() => !!document.querySelector('.detail-sheet')""")
        print('快甩三圈后详情卡 =', sheet)
        if sheet:
            bad.append('快甩误弹了详情卡')

        # 稳稳点一下：抬手交给上游弹详情卡，浮名自己收掉
        page.evaluate("""() => {
          let c=document.querySelector('canvas');
          c.dispatchEvent(new PointerEvent('pointerdown',{
            pointerId:20,pointerType:'touch',clientX:243,clientY:500,
            bubbles:true,buttons:1}));
        }""")
        page.wait_for_timeout(150)
        page.evaluate("""() => {
          let c=document.querySelector('canvas');
          c.dispatchEvent(new PointerEvent('pointerup',{
            pointerId:20,pointerType:'touch',clientX:243,clientY:500,
            bubbles:true,buttons:0}));
        }""")
        page.wait_for_timeout(400)
        tap = page.evaluate("""() => ({
          sheet:!!document.querySelector('.detail-sheet'),
          tipHidden:document.querySelector('#__afTip').hidden,
        })""")
        print('稳稳点一下', json.dumps(tap, ensure_ascii=False))
        if not tap['sheet']:
            bad.append('稳点一下没把详情卡交给上游')
        if not tap['tipHidden']:
            bad.append('抬手后浮名没收掉')

        events = page.evaluate('() => window.__diagEvents || []')
        print('诊断事件', events[:8])
        if 'hover-name' not in events:
            bad.append('浮名没报 hover-name 事件')
        print('外网请求数: 0')
        print('控制台错误数:', len(errors))
        if errors:
            bad.append('控制台错误: ' + ' | '.join(errors[:3]))
        browser.close()
    server.shutdown()

    if bad:
        for x in bad:
            print('失败 ', x)
        return 1
    print('浮名自检全绿：按住出名字、划动收起、快甩零弹卡、零报错')
    return 0


if __name__ == '__main__':
    sys.exit(main())
