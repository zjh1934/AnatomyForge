#!/usr/bin/env python3
"""从随包的 atlas.json 与 96 条人工词条拍平出点选卡片用的结构索引。

点中 3D 里任意一个结构，都能给「跟这一根有关」的几行信息：中文名、侧别、
实测尺寸、成对关系、归入的解剖分类、包含的子结构，人工词条命中时再补功能
与临床联系。上游那句挂在系统上的套话不再进卡片。

只生成 JSON，不动几何分片、不动上游产物。产物随包放在 assets/models/。
"""
from __future__ import annotations

import json
import re
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
ASSETS = ROOT / 'app/src/main/assets'
ATLAS = ASSETS / 'models/atlas.json'
MANUAL = ASSETS / 'anatomy/structures.json'
OUT = ASSETS / 'models/structureIndex.json'

SYSTEM_ZH = {
    'skeletal': '骨骼', 'muscular': '肌肉', 'connective': '结缔组织',
    'cardiac': '心脏', 'arterial': '动脉', 'venous': '静脉',
    'nervous': '神经', 'sensory': '感觉器官', 'respiratory': '呼吸',
    'digestive': '消化', 'urinary': '泌尿', 'lymphatic': '淋巴',
    'endocrine': '内分泌', 'reproductive': '生殖', 'integumentary': '体表',
}

# 解剖术语：人工词条反查 + 常见骨、肌、脏器词根。够覆盖卡片上会出现的分类名。
EN2ZH = {
    'skull': '颅骨', 'mandible': '下颌骨', 'vertebral column': '脊柱',
    'humerus': '肱骨', 'radius': '桡骨', 'ulna': '尺骨',
    'femur': '股骨', 'tibia': '胫骨', 'fibula': '腓骨', 'patella': '髌骨',
    'hip bone': '髋骨', 'sacrum': '骶骨', 'pelvis': '骨盆',
    'clavicle': '锁骨', 'scapula': '肩胛骨', 'sternum': '胸骨',
    'rib': '肋骨', 'costa': '肋骨', 'vertebra': '椎骨',
    'long bone': '长骨', 'short bone': '短骨', 'flat bone': '扁骨',
    'irregular bone': '不规则骨', 'sesamoid bone': '籽骨',
    'pneumatized bone': '含气骨', 'cartilage': '软骨',
    'ligament': '韧带', 'tendon': '肌腱', 'fascia': '筋膜',
    'muscle': '肌', 'muscle of lower limb': '下肢肌',
    'muscle of free lower limb': '自由下肢肌',
    'muscle of upper limb': '上肢肌',
    'muscle of thigh': '大腿肌', 'muscle of leg': '小腿肌',
    'muscle of pelvis': '盆部肌', 'muscle of pectoral girdle': '肩带肌',
    'thigh': '大腿', 'leg': '小腿', 'foot': '足', 'knee': '膝',
    'lower limb': '下肢', 'upper limb': '上肢', 'free lower limb': '自由下肢',
    'pelvic': '盆部', 'abdomen': '腹', 'thorax': '胸', 'head': '头',
    'neck': '颈', 'face': '面', 'brain': '脑', 'heart': '心脏',
    'lung': '肺', 'liver': '肝', 'stomach': '胃', 'kidney': '肾',
    'spleen': '脾', 'esophagus': '食管', 'trachea': '气管',
    'skin': '皮肤', 'bone': '骨', 'bones': '骨', 'joint': '关节',
    'artery': '动脉', 'vein': '静脉', 'nerve': '神经',
    'skeleton': '骨骼', 'skeleton of head': '颅骨骼',
    'bony pelvis': '骨性骨盆', 'cranium': '颅',
    'neurocranium': '脑颅', 'basicranium': '颅底',
    'viscerocranium': '面颅', 'interosseous membrane': '骨间膜',
    'iliotibial tract': '髂胫束', 'set of': '', 'zone of': '',
    'subdivision of': '', 'part of': '', 'right': '右', 'left': '左',
}

SIDE_WORDS = ('left', 'right')
SHAPE_WORDS = ('long bone', 'short bone', 'flat bone', 'irregular bone',
               'sesamoid bone', 'pneumatized bone')
REGION_WORDS = ('thigh', 'lower limb', 'upper limb', 'leg', 'foot', 'pelvis',
                'head', 'neck', 'face', 'thorax', 'abdomen', 'knee')


def zh(name: str) -> str:
    """英文概念名翻成卡片用的短中文；翻不出就留原名，不编解剖名词。"""
    n = (name or '').strip().lower()
    if not n:
        return ''
    if n in EN2ZH:
        return EN2ZH[n]
    side = ''
    if n.startswith('left '):
        side, n = '左', n[5:]
    elif n.startswith('right '):
        side, n = '右', n[6:]
    if n in EN2ZH:
        return side + EN2ZH[n]
    for k, v in EN2ZH.items():
        if v and n.endswith(' ' + k):
            return (side or zh(n[:-len(k) - 1])) + v
        if v and n.startswith(k + ' of '):
            return v + '的' + zh(n[len(k) + 4:])
    for k in sorted(SHAPE_WORDS + REGION_WORDS, key=len, reverse=True):
        if k in n and k in EN2ZH:
            return side + EN2ZH[k]
    return (side + name.strip()) if side else name.strip()


def side_of(bounds_list: list[list[list[float]]]) -> str:
    xs = [(b[0][0] + b[1][0]) / 2 for b in bounds_list if b and len(b) == 2]
    if not xs:
        return ''
    if min(xs) > 0.008:
        return '左'
    if max(xs) < -0.008:
        return '右'
    if min(xs) < -0.008 and max(xs) > 0.008:
        return '左右成对'
    return '中线'


def main() -> None:
    data = json.loads(ATLAS.read_text(encoding='utf-8'))
    parts = data['parts']
    concepts = data['concepts']
    doc = json.loads(MANUAL.read_text(encoding='utf-8'))
    manual_list = doc['structures'] if isinstance(doc, dict) else doc
    manual = {m['fma'].replace('FMA:', 'FMA'): m for m in manual_list}
    by_en = {m['en'].strip().lower(): m for m in manual_list}
    # 左右两根共用同一条中文词条：Left femur / Right femur 都该拿到「股骨」。
    for m in manual_list:
        by_en.setdefault(m['en'].strip().lower(), m)
    for m in manual_list:
        for side in ('left ', 'right '):
            by_en.setdefault(side + m['en'].strip().lower(), m)

    part_by_id = {p['id']: p for p in parts}
    part_to_concepts = defaultdict(list)
    for c in concepts:
        for pid in c.get('elements', []):
            part_to_concepts[pid].append(c)

    index: dict[str, dict] = {}

    def entry(key: str) -> dict:
        return index.setdefault(key, {
            'z': '', 'e': '', 's': '', 'r': '', 'ln': 0, 'p': '',
            'g': [], 'm': [], 'f': '', 'c': '', 'sd': '',
        })

    def attach(key: str, *, name: str, plist: list[dict], rel: list[dict],
               concept_size: int = 0) -> None:
        e = entry(key)
        bounds = [p['bounds'] for p in plist if p.get('bounds')]
        if not e['e']:
            e['e'] = name
        if not e['s'] and plist:
            e['s'] = SYSTEM_ZH.get(plist[0].get('system', ''), plist[0].get('system', ''))
        if not e['sd']:
            e['sd'] = side_of(bounds)
        if bounds and not e['ln']:
            lo = min(b[0][1] for b in bounds)
            hi = max(b[1][1] for b in bounds)
            e['ln'] = round((hi - lo) * 100)
        # 人工词条按编号或英文名命中；概念级编号也接得上「股骨」这类通用词条。
        m = manual.get(key) or by_en.get(name.strip().lower())
        if m:
            e['z'] = e['z'] or m['zhCn']
            e['r'] = e['r'] or m['region']
            e['f'] = e['f'] or m['function']
            e['c'] = e['c'] or m['clinical']
            # 人工词条说的是一根具体的骨，系统名按词条纠正，不跟着聚合网格走。
            if '骨' in m['zhCn'] or m['zhCn'] == '脊柱':
                e['s'] = '骨骼'
            low = name.strip().lower()
            if not (low.startswith('left ') or low.startswith('right ')):
                e['sd'] = ''
        if not e['z']:
            e['z'] = zh(name)

        # 形态与部位：从这一结构挂着的解剖概念里挑，不写死在模板里。
        names = [c.get('name', '').lower() for c in rel]
        for w in SHAPE_WORDS:
            if any(w in n for n in names) and EN2ZH[w] not in e['g']:
                e['g'].append(EN2ZH[w])
        for w in REGION_WORDS:
            if any(w in n for n in names):
                label = zh(w)
                if label and label not in e['g']:
                    e['g'].append(label)
                break
        # 归入路径：成员数比自己大、又不至于大成套话的上位概念，最多三条。
        ups = sorted(
            [c for c in rel if 2 <= len(c.get('elements', [])) <= 60
             and len(c.get('elements', [])) > concept_size],
            key=lambda c: len(c.get('elements', [])),
        )[:3]
        for c in ups:
            label = zh(c.get('name', ''))
            if label and label not in e['g']:
                e['g'].append(label)
        e['g'] = e['g'][:5]

    # 一、网格级：每个 part 一条，能覆盖直接点模型命中的单根骨头。
    for p in parts:
        key = p.get('conceptId', '')
        if not key:
            continue
        rel = part_to_concepts.get(p['id'], [])
        attach(key, name=p.get('name', ''), plist=[p], rel=rel)
        # 左右配对：找到正好两块、名字互为左右的上位概念。
        for c in rel:
            els = c.get('elements', [])
            if len(els) != 2:
                continue
            ns = [part_by_id.get(x, {}).get('name', '').lower() for x in els]
            if any(n.startswith('left ') for n in ns) and any(n.startswith('right ') for n in ns):
                e = entry(key)
                if not e['p']:
                    other = next((n for n in ns if n != p.get('name', '').lower()), '')
                    e['p'] = f"与{zh(other)}成对，共 2 块"
                break

    # 二、概念级：搜索弹的详情卡给的是概念编号（例如 femur = FMA9611）。
    for c in concepts:
        key = c.get('id', '')
        plist = [part_by_id[x] for x in c.get('elements', []) if x in part_by_id]
        if not key or not plist:
            continue
        # 概念的上位：凡是把自己整组包进去、又没大成套话的概念。
        parents = sorted(
            [x for x in concepts
             if set(c.get('elements', [])) < set(x.get('elements', []))
             and len(x.get('elements', [])) <= 60],
            key=lambda x: len(x.get('elements', [])),
        )[:3]
        attach(key, name=c.get('name', ''), plist=plist, rel=[c] + parents,
               concept_size=len(c.get('elements', [])))
        e = entry(key)
        for x in parents:
            label = zh(x.get('name', ''))
            if label and label not in e['g']:
                e['g'].append(label)
        e['g'] = e['g'][:5]
        els = c.get('elements', [])
        if 2 <= len(els) <= 8:
            e['m'] = [zh(part_by_id[x].get('name', '')) for x in els if x in part_by_id][:6]
        if len(els) == 2 and not e['p']:
            ns = [part_by_id[x].get('name', '') for x in els if x in part_by_id]
            if len(ns) == 2 and any(n.lower().startswith('left ') for n in ns) \
                    and any(n.lower().startswith('right ') for n in ns):
                e['p'] = f"{zh(ns[0])} / {zh(ns[1])} 左右成对，共 2 块"

    # 通用词条按英文名兜底接到概念级编号上（FMA9611 femur → 股骨）。
    for key, e in list(index.items()):
        if e['f']:
            continue
        m = by_en.get(e['e'].strip().lower())
        if m:
            e['z'] = e['z'] or m['zhCn']
            e['r'] = e['r'] or m['region']
            e['f'], e['c'] = m['function'], m['clinical']

    # 去掉空壳条目，控制随包体积。
    index = {k: v for k, v in index.items()
             if v['z'] or v['g'] or v['m'] or v['ln'] or v['f']}
    for v in index.values():
        for k in ('g', 'm'):
            v[k] = [x for x in v[k] if x][:6]
    OUT.write_text(json.dumps(index, ensure_ascii=False, separators=(',', ':')),
                   encoding='utf-8')
    print('写出', OUT, OUT.stat().st_size, '字节；条目', len(index))
    for k in ('FMA9611', 'FMA24475', 'FMA24474', 'FMA5018', 'FMA13301'):
        if k in index:
            print(k, json.dumps(index[k], ensure_ascii=False)[:420])


if __name__ == '__main__':
    main()
