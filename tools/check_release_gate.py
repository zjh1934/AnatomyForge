#!/usr/bin/env python3
"""层见发布闸口：把许可、资产、署名、包体与签名合成一次校验。

本地跑：python3 tools/check_release_gate.py
云端跑：python3 tools/check_release_gate.py path/to/AnatomyForge-vX.Y.Z.apk
全部通过打印逐项结果并返回 0；任一项不成立就列出原因并返回 1。
"""
from __future__ import annotations

import hashlib
import json
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
ATLAS = ASSETS / "models/atlas.json"
IMAGING_HTML = ASSETS / "viewer/imaging.html"
CERT = ROOT / "signing/certificate.sha256"
MAX_APK_BYTES = 82 * 1024 * 1024
CREDIT = "Courtesy of the U.S. National Library of Medicine"

results: list[tuple[str, bool, str]] = []


def check(name: str, ok: bool, detail: str) -> None:
    results.append((name, ok, detail))


def source_checks() -> None:
    gz = sorted(str(p.relative_to(ROOT)) for p in ASSETS.rglob("*.gz"))
    check("资产里没有压缩分片", not gz, "，".join(gz[:5]) or "0 个 .gz")

    data = json.loads(ATLAS.read_text(encoding="utf-8"))
    chunks = data.get("chunks", [])
    urls = [c.get("url", "") for c in chunks]
    bad_urls = [u for u in urls if not u.endswith(".bin")]
    gz_keys = [i for i, c in enumerate(chunks) if "gzip" in c or "gzipBytes" in c]
    check(
        "索引只指向裸 .bin",
        len(chunks) == 15 and not bad_urls and not gz_keys,
        f"{len(chunks)} 条分片，异常地址 {len(bad_urls)}，带 gzip 字段 {len(gz_keys)}",
    )

    mismatch = []
    for c in chunks:
        p = ASSETS / c["url"].lstrip("/")
        if not p.exists() or p.stat().st_size != c.get("bytes"):
            mismatch.append(c["url"])
    check("分片字节与索引一致", not mismatch, "，".join(mismatch[:5]) or "15/15 一致")

    html = IMAGING_HTML.read_text(encoding="utf-8")
    check("影像页逐屏署名", CREDIT in html, CREDIT)
    check("影像页教学声明", "educational use only" in html.lower(), "教学用途常驻页面")

    check("固定签名指纹在仓库里", CERT.exists(), str(CERT.relative_to(ROOT)))

    # 诊断日志仓规矩：只有用户主动上传，没有定时器、没有后台上报、路径写死。
    log_dir = ROOT / "logging/src/main/kotlin/com/anatomyforge/logging"
    legacy = [
        "logging/src/main/kotlin/com/anatomyforge/logging/GithubLogUploader.kt",
        "logging/src/main/kotlin/com/anatomyforge/logging/LogScheduler.kt",
        "logging/src/main/kotlin/com/anatomyforge/logging/LogUploadWorker.kt",
        "logging/src/main/kotlin/com/anatomyforge/logging/TokenStore.kt",
        "logging/src/main/kotlin/com/anatomyforge/logging/MarkdownExporter.kt",
        "app/src/main/kotlin/com/anatomyforge/app/FirstRunScreen.kt",
    ]
    present = [x for x in legacy if (ROOT / x).exists()]
    check("自动周期上报旧件已清空", not present, "、".join(present) or "0 个残留")

    for name in ("VaultConfig.kt", "VaultPrefs.kt", "Sanitizer.kt", "VaultUploader.kt",
                 "LogExporter.kt", "FileLogTree.kt", "AppLog.kt"):
        check("日志新件 " + name, (log_dir / name).exists(), name)

    ui = ROOT / "feature/settings/src/main/kotlin/com/anatomyforge/feature/settings/DiagnosticScreen.kt"
    check(
        "三级页主动上传入口",
        ui.exists() and "我已知晓，上传" in ui.read_text(encoding="utf-8"),
        "DiagnosticScreen.kt",
    )
    uploader = (log_dir / "VaultUploader.kt").read_text(encoding="utf-8")
    check("会话由用户主动触发", 'put("trigger", "user_manual")' in uploader, "trigger=user_manual")
    config = (log_dir / "VaultConfig.kt").read_text(encoding="utf-8")
    check("路径首段编译期写死", 'const val APP_ID = "anatomyforge"' in config, "APP_ID")
    whole = "\n".join(
        f.read_text(encoding="utf-8", errors="ignore") for f in log_dir.glob("*.kt")
    )
    check(
        "不再有定时自动上报",
        "uploadIntervalMinutes" not in whole and "EncryptedSharedPreferences" not in whole,
        "0 处旧写法",
    )

    # RULES v1.1：会话附图。配额与会话上限不扩，图压到 600KB / 3 张落进原 8MiB。
    encoder = (log_dir / "PhotoEncoder.kt").read_text(encoding="utf-8")
    check(
        "附图在手机端重编码丢 EXIF",
        (log_dir / "PhotoEncoder.kt").exists()
        and "ExifInterface" in encoder
        and "Bitmap.CompressFormat.JPEG" in encoder
        and "openInputStream" in encoder,
        "PhotoEncoder.kt",
    )
    check(
        "附图参数写死且落在原配额里",
        'IMAGE_MAX_PER_SESSION = 3' in config
        and 'IMAGE_MAX_SINGLE_BYTES = 600 * 1024' in config
        and 'SCHEMA_VERSION = 2' in config
        and 'session_mb' not in config,
        "3 张 / 600KB / schema 2",
    )
    ui_text = ui.read_text(encoding="utf-8")
    check(
        "选图走系统 Photo Picker",
        "PickMultipleVisualMedia" in ui_text
        and "READ_MEDIA_IMAGES" not in ui_text
        and "READ_EXTERNAL_STORAGE" not in ui_text,
        "免全量相册权限",
    )
    check(
        "上传完成给完整回执",
        "上传完成" in ui_text and "r.repoPath" in ui_text and "r.fileNames" in ui_text,
        "会话号 / 目录 / 逐文件清单",
    )
    check(
        "附图按 RULES v1.1 落仓",
        'shot%02d' in uploader
        and 'put("image_count"' in uploader
        and 'put("exif_stripped", true)' in uploader
        and 'put("sanitize_pass", rule)' in uploader,
        "shot01–03 / image_count / exif_stripped",
    )


def apk_checks(apk: Path) -> None:
    check("安装包存在", apk.is_file(), str(apk))
    if not apk.is_file():
        return
    size = apk.stat().st_size
    check(
        "包体在 82MB 以内",
        size <= MAX_APK_BYTES,
        f"{size} 字节 / {size / 1024 / 1024:.2f} MB",
    )
    with zipfile.ZipFile(apk) as z:
        names = z.namelist()
        stray = [n for n in names if n.endswith(".bin.gz")]
        check("包里没有 .bin.gz", not stray, "，".join(stray[:5]) or "0 条")
        slices = [n for n in names if n.startswith("assets/imaging/ct/") and n.endswith(".png")]
        check("96 层影像随包自带", len(slices) == 96, f"{len(slices)} 张")
        has_index = any(n.endswith("assets/models/atlas.json") for n in names)
        check("全量几何索引在包里", has_index, "assets/models/atlas.json")
        bad = z.testzip()
        check("zip 结构完整", bad is None, bad or "OK")


def main() -> int:
    source_checks()
    if len(sys.argv) > 1:
        apk_checks(Path(sys.argv[1]))
    else:
        print("（未传 APK，只跑源码侧检查）")
    print()
    for name, ok, detail in results:
        print(f"{'通过' if ok else '失败'}  {name}：{detail}")
    failed = [n for n, ok, _ in results if not ok]
    if failed:
        print(f"\n发布闸口拦下 {len(failed)} 项：{'、'.join(failed)}")
        return 1
    print(f"\n发布闸口全绿，{len(results)} 项通过；源码指纹 {hashlib.sha256(ATLAS.read_bytes()).hexdigest()[:12]}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
