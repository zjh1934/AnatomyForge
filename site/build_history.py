#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""读 GitHub Releases，生成 docs/releases.json 给历史版本页用。
CI 里由 GITHUB_TOKEN 调用，本地也能跑（读公开数据）。"""
import json
import os
import urllib.request
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "releases.json")
REPO = os.environ.get("GITHUB_REPOSITORY", "zjh1934/AnatomyForge")
TOKEN = os.environ.get("GH_TOKEN", "")


def fetch():
    url = f"https://api.github.com/repos/{REPO}/releases?per_page=50"
    req = urllib.request.Request(url, headers={
        "Accept": "application/vnd.github+json",
        "User-Agent": "AnatomyForge-History",
        **({"Authorization": f"Bearer {TOKEN}"} if TOKEN else {}),
    })
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    try:
        releases = fetch()
    except Exception as exc:
        print("读取 Release 留待下一轮:", exc)
        releases = []

    items = []
    for rel in releases:
        apks = [
            {"name": a["name"], "url": a["browser_download_url"], "size": a["size"]}
            for a in rel.get("assets", []) if a["name"].endswith(".apk")
        ]
        items.append({
            "tag": rel.get("tag_name", ""),
            "name": rel.get("name") or rel.get("tag_name", ""),
            "published": rel.get("published_at") or rel.get("created_at", ""),
            "url": rel.get("html_url", ""),
            "notes": (rel.get("body") or "").strip()[:600],
            "apks": apks,
        })

    payload = {
        "app": "层见",
        "repo": f"https://github.com/{REPO}",
        "updated": datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
        "releases": items,
    }
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print(f"历史页数据已更新：{len(items)} 个版本 → {OUT}")


if __name__ == "__main__":
    main()
