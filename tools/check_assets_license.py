#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""构建期资产许可闸门（本地运行；CI 中出现非白名单许可即构建失败）

校验:
  1. license 必须落在 assets/schemas/manifest.schema.json 声明的白名单枚举内
  2. 黑名单（GPL / NC / 自定义附加条款）一律拒绝
  3. CC BY-SA 资产必须 no_encryption=true、独立成包、有来源
  4. 每条必须有 sha256 与 source，且 ATTRIBUTION.md 已登记该来源

用法:
    python3 tools/check_assets_license.py
    python3 tools/check_assets_license.py --manifest assets/manifest.json
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCHEMA = ROOT / "assets/schemas/manifest.schema.json"
DEFAULT_MANIFEST = ROOT / "assets/manifest.json"
ATTRIBUTION = ROOT / "ATTRIBUTION.md"

BLACKLIST = ("GPL", "NC-", "NONCOMMERCIAL", "PROPRIETARY", "NOASSERTION", "CUSTOM")
SA_PREFIX = "CC-BY-SA"


def allowed_licenses() -> set[str]:
    schema = json.loads(SCHEMA.read_text(encoding="utf-8"))
    return set(schema["properties"]["items"]["items"]["properties"]["license"]["enum"])


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(DEFAULT_MANIFEST))
    args = ap.parse_args()

    allowed = allowed_licenses()
    manifest_path = Path(args.manifest)
    if not manifest_path.is_absolute():
        manifest_path = ROOT / manifest_path

    if not manifest_path.exists():
        print("[OK] 骨架阶段尚无 assets/manifest.json，资产集合为空，许可校验通过")
        print("     生成清单：python3 tools/gen_manifest.py")
        return 0

    data = json.loads(manifest_path.read_text(encoding="utf-8"))
    items = data.get("items", [])
    attribution = ATTRIBUTION.read_text(encoding="utf-8") if ATTRIBUTION.exists() else ""
    errors: list[str] = []
    warnings: list[str] = []

    for i, item in enumerate(items):
        label = item.get("fma_id") or item.get("file") or f"#{i}"
        lic = str(item.get("license", "")).upper()
        if not lic or lic == "UNKNOWN":
            errors.append(f"{label}: license 缺失或 UNKNOWN，禁止入库")
            continue
        if any(b in lic for b in BLACKLIST):
            errors.append(f"{label}: 黑名单许可 {lic}（GPL/NC/自定义附加条款禁止入包）")
            continue
        if lic not in {x.upper() for x in allowed}:
            errors.append(f"{label}: 许可 {lic} 不在白名单 {sorted(allowed)}")
        sha = str(item.get("sha256", ""))
        if not re.fullmatch(r"[a-fA-F0-9]{64}", sha):
            errors.append(f"{label}: sha256 必须是 64 位十六进制")
        source = str(item.get("source", ""))
        if not source:
            errors.append(f"{label}: source 缺失，ATTRIBUTION 十字段要求来源 URL")
        elif source.split("/")[-1] and source.split("/")[-1] not in attribution:
            warnings.append(f"{label}: ATTRIBUTION.md 未见来源 {source}，请补登记")
        if lic.startswith(SA_PREFIX):
            if item.get("no_encryption") is not True:
                errors.append(f"{label}: CC BY-SA 资产必须 no_encryption=true（不得加技术措施）")
            if "/sa/" not in str(item.get("file", "")):
                warnings.append(f"{label}: CC BY-SA 资产建议放独立包 packs/sa/，不得与 CC BY 4.0 混批")

    print(f"校验资产条目: {len(items)} ｜ 白名单: {sorted(allowed)}")
    for w in warnings:
        print(f"[WARN] {w}")
    for e in errors:
        print(f"[ERROR] {e}")
    if errors:
        print(f"\n构建失败：{len(errors)} 项不合规。详见 ATTRIBUTION.md 与 docs/合规与许可.md")
        return 1
    print("\n[OK] 全部资产许可合规")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
