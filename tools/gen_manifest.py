#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""构建期生成 assets/manifest.json（运行时零网络）

输入:
  assets/schemas/fma_map.csv      FMA 主键映射（列名见 schema）
  assets/models/**/*.glb          离线网格
  assets/models/**/*.glb.license  逐模型许可声明（缺失则标 UNKNOWN，校验会拦截）

输出:
  assets/manifest.json           字段见 assets/schemas/manifest.schema.json

用法:
    python3 tools/gen_manifest.py
    python3 tools/gen_manifest.py --dry-run
"""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import os
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FMA_MAP = ROOT / "assets/schemas/fma_map.csv"
MODELS = ROOT / "assets/models"
OUTPUT = ROOT / "assets/manifest.json"

SYSTEMS = {
    "skeletal", "muscular", "nervous", "cardiovascular", "arteries", "veins",
    "digestive", "respiratory", "urinary", "reproductive", "endocrine",
    "lymphatic", "integumentary", "connective", "sensory",
}


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def read_fma_map() -> dict[str, dict[str, str]]:
    mapping: dict[str, dict[str, str]] = {}
    if not FMA_MAP.exists():
        return mapping
    with FMA_MAP.open(encoding="utf-8", newline="") as f:
        rows = [line for line in f if not line.lstrip().startswith("#")]
        for row in csv.DictReader(rows):
            sid = (row.get("source_id") or "").strip()
            if sid:
                mapping[sid] = {k: (v or "").strip() for k, v in row.items()}
    return mapping


def atomic_write(path: Path, text: str) -> None:
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(text, encoding="utf-8")
    os.replace(tmp, path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    fma_map = read_fma_map()
    items: list[dict] = []
    glbs = sorted(MODELS.rglob("*.glb")) if MODELS.exists() else []

    for glb in glbs:
        stem = glb.stem
        meta = fma_map.get(stem, {})
        lic_file = glb.with_suffix(glb.suffix + ".license")
        license_id = lic_file.read_text(encoding="utf-8").strip() if lic_file.exists() else "UNKNOWN"
        system = meta.get("system") or (glb.parent.name if glb.parent.name in SYSTEMS else "unknown")
        items.append({
            "fma_id": meta.get("fma_id") or stem,
            "zh_cn": meta.get("zh_cn", ""),
            "en": meta.get("en", ""),
            "system": system,
            "file": glb.relative_to(ROOT).as_posix(),
            "license": license_id,
            "source": meta.get("source_repo", "") or "见 ATTRIBUTION.md",
            "no_encryption": license_id.startswith("CC-BY-SA"),
            "size": glb.stat().st_size,
            "sha256": sha256(glb),
        })

    payload = {
        "version": 1,
        "generator": "tools/gen_manifest.py",
        "note": "构建期一次性生成；运行时零网络；license 非白名单由 check_assets_license.py 拦截",
        "items": items,
    }
    text = json.dumps(payload, ensure_ascii=False, indent=2) + "\n"

    if args.dry_run:
        print(text)
        return 0

    atomic_write(OUTPUT, text)
    print(f"已生成 {OUTPUT.relative_to(ROOT).as_posix()}，共 {len(items)} 条")
    if not glbs:
        print("骨架阶段尚无 GLB 模型：清单为空，属预期状态（P2 起填入）")
    unknown = [i for i in items if i["license"] == "UNKNOWN"]
    if unknown:
        print(f"[WARN] {len(unknown)} 个模型缺少 .glb.license 声明，check_assets_license.py 会拦截")
    print("下一步：python3 tools/check_assets_license.py")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
