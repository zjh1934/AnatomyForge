#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""AOCI 认知索引：本地运行，读代码算指纹，帮你把索引刷新到项目现在的样子。

    python3 tools/aoci_index.py --fingerprint   建立/刷新 SHA-256 基线
    python3 tools/aoci_index.py --drift         看哪些对象该重写
    python3 tools/aoci_index.py --scaffold      列出待写条目的骨架
    python3 tools/aoci_index.py --drift --strict 有漂移时返回非零

条目写在 aoci.code.txt：一个目录段配一行「对象名[标签]: F | R | A | S」。
feature/ 段按文件名展开到 15 个模块，其余段按精确路径对上。
索引与源码同一次提交，换会话读一遍就能接上。
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
INDEX = ROOT / "aoci.code.txt"
BASELINE = ROOT / "tools" / ".aoci_baseline.json"

TEXT_EXT = {
    ".md", ".kt", ".kts", ".xml", ".json", ".csv", ".py", ".toml",
    ".txt", ".properties", ".yml", ".yaml", ".html",
}
SKIP_DIRS = {
    ".git", "build", ".gradle", ".idea", "__pycache__",
    "assets/models", "assets/packs", "assets/brand", "logs",
}
SKIP_SUFFIX = {".png", ".jpg", ".jpeg", ".webp", ".jar", ".apk", ".aab", ".svg"}
SKIP_NAMES = {
    "gradlew", "gradlew.bat", "gradle-wrapper.jar", ".nojekyll", "latest.md",
    "项目导图.html", "项目导图.visual-check.json", "项目导图.visual-check.html",
    "releases.json", "manifest.json", "architecture.candidate.json",
    ".aoci_baseline.json",
}
ENTRY_RE = re.compile(r"^([A-Za-z0-9_.\-\u4e00-\u9fff]+)\[([A-Z*0-9]+)\]:\s")
SECTION_RE = re.compile(r"^===\s*(.+?)\s*===\s*$")
WILDCARD_SECTIONS = {"feature/"}


def managed_files() -> list[str]:
    out = []
    for path in ROOT.rglob("*"):
        if not path.is_file():
            continue
        rel = path.relative_to(ROOT).as_posix()
        if any(rel.startswith(d + "/") or rel == d for d in SKIP_DIRS):
            continue
        if path.name in SKIP_NAMES or path.suffix in SKIP_SUFFIX:
            continue
        if path.suffix not in TEXT_EXT and path.name != ".gitignore":
            continue
        out.append(rel)
    return sorted(out)


def parse_index() -> tuple[list[tuple[str, str]], list[str]]:
    entries: list[tuple[str, str]] = []
    wildcards: list[str] = []
    section = ""
    files = managed_files()
    for line in INDEX.read_text(encoding="utf-8").splitlines():
        m = SECTION_RE.match(line.strip())
        if m:
            section = m.group(1)
            continue
        if not section or line.startswith("#") or not line.strip():
            continue
        em = ENTRY_RE.match(line.strip())
        if not em:
            continue
        name = em.group(1)
        declared = name if section in ("/", "") else f"{section.rstrip('/')}/{name}"
        if section in WILDCARD_SECTIONS:
            wildcards.append(name)
            for rel in files:
                if rel.startswith("feature/") and Path(rel).name == name:
                    entries.append((rel, line.strip()))
        else:
            entries.append((declared, line.strip()))
    return entries, wildcards


def digest(path: Path, *, normalized: bool = False) -> str:
    data = path.read_bytes()
    if normalized:
        data = data.replace(b"\r\n", b"\n").replace(b"\r", b"\n")
    return hashlib.sha256(data).hexdigest()


def atomic_write(path: Path, text: str) -> None:
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(text, encoding="utf-8")
    os.replace(tmp, path)


def whole_index_fingerprint(files: list[str]) -> str:
    h = hashlib.sha256()
    for rel in files:
        h.update(rel.encode("utf-8"))
        h.update(digest(ROOT / rel).encode("ascii"))
    return h.hexdigest()


def resolve_entries(entries, files):
    by_path = set(files)
    by_name: dict[str, list[str]] = {}
    for rel in files:
        by_name.setdefault(Path(rel).name, []).append(rel)
    resolved, relocated = set(), []
    for declared, _ in entries:
        if declared in by_path:
            resolved.add(declared)
            continue
        candidates = by_name.get(Path(declared).name, [])
        if len(candidates) == 1:
            resolved.add(candidates[0])
            relocated.append((declared, candidates[0]))
    return resolved, relocated


def cmd_fingerprint() -> int:
    files = managed_files()
    if BASELINE.exists():
        try:
            json.loads(BASELINE.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            print("旧基线暂不可解析，本次保留原文件，下次再刷新", file=sys.stderr)
            return 2
    payload = json.dumps(
        {"schema": "aoci-baseline-v1", "files": {rel: digest(ROOT / rel) for rel in files}},
        ensure_ascii=False, indent=2, sort_keys=True,
    )
    atomic_write(BASELINE, payload + "\n")
    fp = whole_index_fingerprint(files)
    print(f"受管文件: {len(files)}")
    print(f"Whole-Index SHA-256: {fp}")
    print(f"attestation 短指纹: {fp[:12]}")
    print("把短指纹写进新一轮的项目记忆.md")
    return 0


def cmd_drift(strict: bool) -> int:
    files = managed_files()
    entries, wildcards = parse_index()
    indexed, relocated = resolve_entries(entries, files)
    baseline = {}
    if BASELINE.exists():
        try:
            baseline = json.loads(BASELINE.read_text(encoding="utf-8")).get("files", {})
        except json.JSONDecodeError:
            pass

    indexed_files = {"aoci.txt", "aoci.meta.txt", "aoci.code.txt", "aoci.database.txt"}
    observable = [f for f in files if f not in indexed_files]
    missing = [f for f in observable if f not in indexed]
    relocated_declared = {d for d, _ in relocated}
    orphan = [d for d, _ in entries if d not in indexed and d not in files and d not in relocated_declared]
    stale, newline_only, unbaselined = [], [], []
    for rel in files:
        cur = digest(ROOT / rel)
        if rel not in baseline:
            unbaselined.append(rel)
            continue
        if baseline[rel] != cur:
            normalized = hashlib.sha256(
                (ROOT / rel).read_bytes().replace(b"\r\n", b"\n").replace(b"\r", b"\n")
            ).hexdigest()
            (newline_only if normalized == baseline[rel] else stale).append(rel)

    report = {
        "managed": len(files), "indexed_entries": len(entries),
        "wildcard_entries": wildcards, "missing": missing, "orphan": orphan,
        "stale": stale, "unbaselined": unbaselined, "newline_only": newline_only,
        "relocated_section_hints": [{"declared": d, "actual": a} for d, a in relocated],
        "whole_index_sha256": whole_index_fingerprint(files),
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    print("\n== 索引状态 ==")
    print(f"受管 {len(files)} ｜ 条目 {len(entries)} ｜ 指纹 {report['whole_index_sha256'][:12]}")
    for k in ("missing", "orphan", "stale", "unbaselined", "newline_only"):
        print(f"{k:14s}: {len(report[k])}")
    if strict and any(report[k] for k in ("missing", "orphan", "stale", "unbaselined")):
        return 1
    return 0


def cmd_scaffold() -> int:
    files = managed_files()
    entries, _ = parse_index()
    indexed, _ = resolve_entries(entries, files)
    missing = [f for f in files if f not in indexed]
    if not missing:
        print("索引已覆盖全部受管文件")
        return 0
    print("# 按真实源码补写后合入 aoci.code.txt")
    for rel in missing:
        print(f"{Path(rel).name}[GG5S]: F:职责 | R:同读对象 | A:对外契约 | S:这样改最稳    # {rel}")
    print(f"\n共 {len(missing)} 条")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="AOCI 认知索引维护")
    g = ap.add_mutually_exclusive_group(required=True)
    g.add_argument("--fingerprint", action="store_true")
    g.add_argument("--drift", action="store_true")
    g.add_argument("--scaffold", action="store_true")
    ap.add_argument("--strict", action="store_true")
    args = ap.parse_args()
    if args.fingerprint:
        return cmd_fingerprint()
    if args.drift:
        return cmd_drift(args.strict)
    return cmd_scaffold()


if __name__ == "__main__":
    raise SystemExit(main())
