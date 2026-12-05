#!/usr/bin/env python3
"""状态话术自检：一张数据文件管住 3D 的装载、久等、失败、切档与系统回执。

学的是 3DBody 资源表「一档状态一句固定中文」的形状，验的是咱自己这份。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'app/src/main/assets'
WV = ROOT / 'render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt'
VS = ROOT / 'feature/atlas/src/main/kotlin/com/anatomyforge/feature/atlas/ViewerScreen.kt'


def main() -> int:
    doc = json.loads((ASSETS / 'anatomy/statusLines.json').read_text(encoding='utf-8'))
    w = WV.read_text(encoding='utf-8')
    v = VS.read_text(encoding='utf-8')
    bad: list[str] = []

    stages = doc.get('stages', {})
    for key in ('preparing', 'assembling', 'ready'):
        s = stages.get(key, {})
        if not s.get('title') or 'hint' not in s:
            bad.append(f'{key} 档缺标题或提示')
    if doc.get('slow', {}).get('afterMs') != 8000:
        bad.append('久等阈值不是 8000ms')
    if len(doc.get('modeOpen', {})) != 5:
        bad.append('切档回执不是 5 档')
    for name in ('OFFLINE_FULL', 'OFFLINE_ACU', 'SECTION', 'IMAGING', 'ONLINE'):
        if name not in doc.get('modeOpen', {}):
            bad.append(f'缺 {name} 的切档回执')

    # 每一档状态都得有一句能读的话，且前半说现在、后半给动作
    for key in ('failed', 'slow'):
        s = doc.get(key, {})
        if not s.get('title') or not s.get('hint'):
            bad.append(f'{key} 缺话术')
    if '{system}' not in doc.get('systemBrowse', ''):
        bad.append('系统回执没带结构名占位')

    # 渲染层到界面层的链路
    for token in ('onStage: (String) -> Unit',
                  'stageCallback.value("preparing")',
                  'stageCallback.value("assembling")',
                  'onStage("ready")',
                  'stageCallback.value("failed")'):
        if token not in w:
            bad.append(f'渲染层缺 {token}')
    for token in ('loadStatusLines', 'LoadingVeil', 'ProblemCard(',
                  'status.modeOpen', 'status.systemBrowse',
                  'onStage = { stage = it }'):
        if token not in v:
            bad.append(f'界面层缺 {token}')

    blacklist = ('本机页面没读出来', '模型分片没读出来', '上游站连上了再看',
                 '模型没加载出来', '这档的几何还没准备好', '重新加载',
                 '用离线穴位')
    for word in blacklist:
        if word in v:
            bad.append(f'界面层还有研发黑话：{word}')

    # 逐档打印，给评审看
    print('=== 三档装载 ===')
    for key in ('preparing', 'assembling', 'ready'):
        s = stages[key]
        print(f'  {key:11s} {s["title"]}  /  {s["hint"]}')
    print('=== 久等 8 秒 ===')
    print(f'  {doc["slow"]["title"]} / {doc["slow"]["hint"]} → 按钮「{doc["actions"]["slowExit"]}」')
    print('=== 失败 ===')
    print(f'  {doc["failed"]["title"]} / {doc["failed"]["hint"]}')
    print(f'  按钮：{doc["actions"]["retry"]} / {doc["actions"]["fallback"]}')
    print('=== 切档回执 ===')
    for k, text in doc['modeOpen'].items():
        print(f'  {k:14s} {text}')
    print('=== 系统浏览 ===')
    print(' ', doc['systemBrowse'].replace('{system}', '骨骼').replace('{count}', '280'))

    if bad:
        for x in bad:
            print('失败 ', x)
        return 1
    print('状态话术自检全绿：一档一句、五档回执、研发黑话零残留')
    return 0


if __name__ == '__main__':
    sys.exit(main())
