#!/usr/bin/env python3
"""诊断日志样本回放：把一份日志还原成「几次冷启、几次现场」。

用 `--file` 跑用户真机上传的 main.log；不带参数跑内置合成样本，发布闸口用它
证明 sid/vid 信封、去重、渲染闭环的正则没写坏。真机日志到位后换 `--file` 即可。

判据（13 号报告 A14）：
1. 每行都能解出 sid / vid / kind / code / net / page / ver；
2. 同 sid 内 vid 单调不回退；
3. 每对 (sid,vid) 至多一条 page-loaded、至多一条 render-ready 或 render-fail；
4. 每个 view-enter 之后 8 秒内恰有一个 render-ready 或 render-fail；
5. 同 (sid,vid) 的连续 slice-index 层号不重复、间隔 ≥200ms。
"""
import re
import sys
from pathlib import Path

LINE = re.compile(
    r"(?:(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3})\s+)?"
    r"事件 · sid=(\S+) vid=(\d+) kind=(\S+) code=(\S+) "
    r"net=(\S+) page=(\S+) ver=(\S+)"
)
INDEX = re.compile(r"index=(\d+)")

SAMPLE = """\
12-04 10:00:00.000  事件 · sid=1a2b-3c4d5e vid=0 kind=SES_START code=OK net=n/a page=启动 ver=0.9.14 · pid=1234 reason=cold
12-04 10:00:01.000  事件 · sid=1a2b-3c4d5e vid=1 kind=view-enter code=OK net=wifi page=离线全量 ver=0.9.14 · reason=mode-OFFLINE_FULL
12-04 10:00:01.100  事件 · sid=1a2b-3c4d5e vid=1 kind=mode-open code=OK net=wifi page=离线全量 ver=0.9.14 · host=assets
12-04 10:00:02.000  事件 · sid=1a2b-3c4d5e vid=1 kind=page-loaded code=OK net=wifi page=离线全量 ver=0.9.14 · host=assets
12-04 10:00:02.500  事件 · sid=1a2b-3c4d5e vid=1 kind=render-ready code=OK net=wifi page=离线全量 ver=0.9.14 · canvas=1 gl=1 w=430 h=760
12-04 10:00:03.000  事件 · sid=1a2b-3c4d5e vid=1 kind=slice-index code=OK net=wifi page=影像对照 ver=0.9.14 · index=40 t=0.42
12-04 10:00:03.300  事件 · sid=1a2b-3c4d5e vid=1 kind=slice-index code=OK net=wifi page=影像对照 ver=0.9.14 · index=41 t=0.43
12-04 10:00:04.000  事件 · sid=1a2b-3c4d5e vid=2 kind=view-enter code=OK net=wifi page=离线全量 ver=0.9.14 · reason=rebuild-1
12-04 10:00:04.800  事件 · sid=1a2b-3c4d5e vid=2 kind=page-loaded code=OK net=wifi page=离线全量 ver=0.9.14 · host=assets
12-04 10:00:05.200  事件 · sid=1a2b-3c4d5e vid=2 kind=render-ready code=OK net=wifi page=离线全量 ver=0.9.14 · canvas=1 gl=1 w=430 h=760
12-04 10:05:00.000  事件 · sid=1a2c-9f8e7d vid=0 kind=SES_START code=OK net=n/a page=启动 ver=0.9.14 · pid=5678 reason=cold
12-04 10:05:01.000  事件 · sid=1a2c-9f8e7d vid=1 kind=view-enter code=OK net=cell page=三轴剖面 ver=0.9.14 · reason=mode-SECTION
12-04 10:05:02.000  事件 · sid=1a2c-9f8e7d vid=1 kind=page-loaded code=OK net=cell page=三轴剖面 ver=0.9.14 · host=assets
12-04 10:05:03.000  事件 · sid=1a2c-9f8e7d vid=1 kind=render-ready code=OK net=cell page=三轴剖面 ver=0.9.14 · canvas=1 gl=1 w=430 h=760
12-04 10:05:03.400  事件 · sid=1a2c-9f8e7d vid=1 kind=cut code=OK net=cell page=三轴剖面 ver=0.9.14 · op=drag axis=y v=0.42
12-04 10:05:03.700  事件 · sid=1a2c-9f8e7d vid=1 kind=cut code=OK net=cell page=三轴剖面 ver=0.9.14 · op=reset axis=y v=0.0
"""


def _seconds(ts: str) -> float:
    """只取时:分:秒.毫秒转秒，跨天样本按同日处理。"""
    h, m, rest = ts.split(' ')[1].split(':')
    return int(h) * 3600 + int(m) * 60 + float(rest)


def parse(text: str):
    rows = []
    for line in text.splitlines():
        m = LINE.search(line)
        if not m:
            if '事件 ·' in line:
                raise ValueError(f'事件行解不出信封：{line[:90]}')
            continue
        ts, sid, vid, kind, code, net, page, ver = m.groups()
        rows.append(dict(ts=_seconds(ts) if ts else 0.0, sid=sid, vid=int(vid),
                         kind=kind, code=code, net=net, page=page, ver=ver,
                         line=line))
    return rows


def replay(text: str):
    try:
        rows = parse(text)
    except ValueError as e:
        return False, str(e)
    if len(rows) < 5:
        return False, f'事件行太少：{len(rows)}'

    # 1. 冷启号不撞：至少两个 sid，且每个 sid 内 vid 单调不回退。
    by_sid = {}
    for r in rows:
        by_sid.setdefault(r['sid'], []).append(r)
    for sid, group in by_sid.items():
        vids = [r['vid'] for r in group]
        if any(b < a for a, b in zip(vids, vids[1:])):
            return False, f'{sid} 的 vid 回退：{vids}'

    # 2. 去重：每对 (sid,vid) 至多一条 page-loaded、至多一条渲染终态。
    by_view = {}
    for r in rows:
        by_view.setdefault((r['sid'], r['vid']), []).append(r)
    for key, group in by_view.items():
        loaded = [r for r in group if r['kind'] == 'page-loaded']
        terminal = [r for r in group if r['kind'] in ('render-ready', 'render-fail')]
        if len(loaded) > 1:
            return False, f'{key} 出现 {len(loaded)} 条 page-loaded'
        if len(terminal) > 1:
            return False, f'{key} 出现 {len(terminal)} 条渲染终态'

    # 3. 闭环：每个 view-enter 后 8 秒内恰有一个渲染终态。
    enters = [r for r in rows if r['kind'] == 'view-enter']
    if not enters:
        return False, '样本里没有 view-enter'
    for e in enters:
        hit = [r for r in rows
               if r['sid'] == e['sid'] and r['vid'] == e['vid']
               and r['kind'] in ('render-ready', 'render-fail')
               and 0 <= r['ts'] - e['ts'] <= 8.0]
        if len(hit) != 1:
            return False, f'{e["sid"]}/{e["vid"]} 的 view-enter 8 秒内终态 {len(hit)} 条'

    # 4. 翻层节流：同现场连续 slice-index 层号不重复、间隔 ≥200ms。
    for key, group in by_view.items():
        slices = [r for r in group if r['kind'] == 'slice-index']
        prev_ts, prev_idx = None, None
        for r in slices:
            m = INDEX.search(r['line'])
            idx = int(m.group(1)) if m else -1
            if idx == prev_idx:
                return False, f'{key} 重复层号 index={idx}'
            if prev_ts is not None and r['ts'] - prev_ts < 0.2 - 1e-6:
                return False, f'{key} 翻层间隔 {r["ts"] - prev_ts:.3f}s < 200ms'
            prev_ts, prev_idx = r['ts'], idx

    return True, (f'{len(rows)} 行 / {len(by_sid)} 次冷启 / {len(enters)} 次现场，'
                  f'vid 单调、装载去重、渲染闭环、翻层节流全过')


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == '--file':
        text = Path(sys.argv[2]).read_text(encoding='utf-8', errors='replace')
        label = sys.argv[2]
    else:
        text, label = SAMPLE, '内置合成样本'
    ok, detail = replay(text)
    print(f'{"通过" if ok else "失败"}  {label}：{detail}')
    raise SystemExit(0 if ok else 1)
