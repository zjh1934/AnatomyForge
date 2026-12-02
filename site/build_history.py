#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""读 GitHub Releases，生成 docs/releases.json 给历史版本页用。
列表接口偶尔晚一步才收录刚发布的版本，这时按当前标签单取一条补进列表。"""
import json
import os
import time
import urllib.request
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "releases.json")
REPO = os.environ.get("GITHUB_REPOSITORY", "zjh1934/AnatomyForge")
TOKEN = os.environ.get("GH_TOKEN", "")
REF = os.environ.get("GITHUB_REF_NAME", "")


def headers():
    return {
        "Accept": "application/vnd.github+json",
        "User-Agent": "AnatomyForge-History",
        **({"Authorization": f"Bearer {TOKEN}"} if TOKEN else {}),
    }


def get(url):
    req = urllib.request.Request(url, headers=headers())
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8"))


def fetch_list():
    return get(f"https://api.github.com/repos/{REPO}/releases?per_page=50")


def fetch_tag(tag):
    return get(f"https://api.github.com/repos/{REPO}/releases/tags/{tag}")


def current_in(releases):
    return not REF.startswith("v") or any(r.get("tag_name") == REF for r in releases)


def load_existing():
    try:
        with open(OUT, encoding="utf-8") as f:
            return json.load(f).get("releases", [])
    except (OSError, ValueError):
        return []


def main():
    releases = []
    for _ in range(3):
        try:
            releases = fetch_list()
        except Exception as exc:
            print("读取 Release 稍后再试:", exc)
            time.sleep(2)
            continue
        if current_in(releases):
            break
        time.sleep(2)

    if REF.startswith("v") and not current_in(releases):
        try:
            one = fetch_tag(REF)
            releases = [one] + [r for r in releases if r.get("tag_name") != REF]
        except Exception as exc:
            print("按标签补取这一版留待下一轮:", exc)

    if releases:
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
    else:
        print("这一轮沿用页面已有的版本列表")
        items = load_existing()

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
