"""把 NLM 公开教学 CT 抽成随 APK 分发的 96 层序列。

源：Visible Human Project 男性冷冻后轴位 CT，U.S. National Library of Medicine
    https://data.lhncbc.nlm.nih.gov/public/Visible-Human/Male-Images/PNG_format/radiological/frozenCT/
条款：NLM Terms and Conditions（2019 年 7 月起，无需注册）
    https://www.nlm.nih.gov/databases/download/terms_and_conditions.html

跑一次：python3 tools/pack_imaging/fetch_vhp_ct.py
产物：app/src/main/assets/imaging/ct/slice_000.png … slice_095.png
      app/src/main/assets/imaging/manifest.json
      app/src/main/assets/imaging/SHA256SUMS.txt

每层做三件事：12bit 灰度按 0..3000 全局窗与 gamma .75 映射成 8bit PNG；
按头颈 / 胸 / 腹 / 盆 / 下肢写部位标签；把层号换算成三轴剖面用的 t 与世界高度。
worldY 的公式与 viewer/section.js 里横断切面的 hi/lo 完全一致，
tools/check_imaging.py 会逐层比一次，偏差写进自检输出。
"""

import concurrent.futures
import hashlib
import json
import os
import re
import urllib.request
from pathlib import Path

import numpy as np
from PIL import Image

BASE = (
    "https://data.lhncbc.nlm.nih.gov/public/Visible-Human/"
    "Male-Images/PNG_format/radiological/frozenCT/"
)
REPO = Path(__file__).resolve().parents[2]
OUT = REPO / "app/src/main/assets/imaging"
CT = OUT / "ct"
RAW = REPO / ".cache/vhp_ct_raw"
SLICE_COUNT = 96
WORLD_TOP = 1.84
WORLD_BOTTOM = 0.02


def available_numbers():
    idx = urllib.request.urlopen(BASE + "index.html", timeout=60).read().decode(
        "utf-8", "replace"
    )
    return sorted(set(re.findall(r"cvm(\d+)f\.png", idx)), key=int)


def region_of(i, total):
    """按层号分五段，与 manifest 里已发布的部位标签一致。"""
    if i < 18:
        return "头颈"
    if i < 38:
        return "胸"
    if i < 54:
        return "腹"
    if i < 66:
        return "盆"
    return "下肢"


def one(pair):
    i, no = pair
    src = f"cvm{no}f.png"
    RAW.mkdir(parents=True, exist_ok=True)
    raw = RAW / src
    if not raw.exists():
        urllib.request.urlretrieve(BASE + src, raw)
    a = np.asarray(Image.open(raw).convert("I"), dtype=np.float32)
    b = (a / 3000.0).clip(0, 1)
    b = (b**0.75 * 255).astype("uint8")
    dst = CT / f"slice_{i:03d}.png"
    Image.fromarray(b, "L").convert("RGB").save(dst, optimize=True)
    return i, int(no), dst


def main():
    CT.mkdir(parents=True, exist_ok=True)
    files = available_numbers()
    print("可用层", len(files), "首末", files[0], files[-1])
    pick = [files[round(i * (len(files) - 1) / (SLICE_COUNT - 1))]
            for i in range(SLICE_COUNT)]
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as ex:
        rows = sorted(ex.map(one, enumerate(pick)))

    slices = []
    for i, no, path in rows:
        t = i / (len(rows) - 1)
        slices.append({
            "index": i,
            "sourceNumber": no,
            "file": f"ct/{path.name}",
            "t": round(t, 8),
            "worldY": round(WORLD_TOP - t * (WORLD_TOP - WORLD_BOTTOM), 8),
            "region": region_of(i, len(rows)),
        })

    manifest = {
        "seriesId": "vhp-male-frozenct-axial",
        "modality": "CT",
        "plane": "axial",
        "source": "Visible Human Project, U.S. National Library of Medicine",
        "sourceUrl": BASE,
        "credit": "Courtesy of the U.S. National Library of Medicine",
        "license": (
            "NLM Terms and Conditions "
            "(https://www.nlm.nih.gov/databases/download/terms_and_conditions.html)"
        ),
        "adaptation": (
            "每约 19.5mm 抽一层；12bit 灰度按 0..3000 全局窗与 gamma .75 映射成 8bit PNG"
        ),
        "rows": 512,
        "cols": 512,
        "sliceCount": len(slices),
        "sliceNumberMin": int(pick[0]),
        "sliceNumberMax": int(pick[-1]),
        "worldTop": WORLD_TOP,
        "worldBottom": WORLD_BOTTOM,
        "slices": slices,
    }
    (OUT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8"
    )

    sums = []
    for i, _, path in rows:
        sums.append(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.name}")
    (OUT / "SHA256SUMS.txt").write_text("\n".join(sums) + "\n", encoding="utf-8")
    print("落盘", len(rows), "层，总字节", sum(p.stat().st_size for _, _, p in rows))
    print("manifest 与 SHA256SUMS.txt 已写好")


if __name__ == "__main__":
    main()
