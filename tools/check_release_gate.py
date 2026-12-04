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

    # RULES v1.2 / 第 17 章 R422：附图不设张数、逐图注释、attachments/ 子目录。
    encoder = (log_dir / "PhotoEncoder.kt").read_text(encoding="utf-8")
    check(
        "相册 Uri 只读一次流",
        (log_dir / "PhotoEncoder.kt").exists()
        and "openInputStream(uri)?.use { input ->" in encoder
        and "ByteArrayOutputStream()" in encoder
        and "BitmapFactory.decodeByteArray(source" in encoder
        and "ExifInterface(ByteArrayInputStream(source))" in encoder
        and encoder.count("openInputStream") == 1,
        "一份字节同时喂给 Bitmap 与 ExifInterface",
    )
    check(
        "压不下上限也收下，绝不静默丢图",
        "throw IllegalStateException(\"这张图是空的\")" in encoder
        and "这张图压不到上限" not in encoder
        and "IMAGE_TARGET_BYTES" in encoder,
        "PhotoEncoder.kt",
    )
    config_text = config
    check(
        "张数不设上限，按会话体积续传",
        "IMAGE_MAX_PER_SESSION" not in config_text
        and "SHOT_CAPTION_MAX_CHARS = 200" in config_text
        and "SESSION_MAX_BYTES = 16 * 1024 * 1024" in config_text
        and "SCHEMA_VERSION = 3" in config_text,
        "16 MiB / 200 字 / schema 3",
    )
    ui_text = ui.read_text(encoding="utf-8")
    check(
        "选图走系统 Photo Picker 且不传张数上限",
        "PickMultipleVisualMedia()" in ui_text
        and "PickMultipleVisualMedia(Int.MAX_VALUE)" not in ui_text
        and "READ_MEDIA_IMAGES" not in ui_text
        and "READ_EXTERNAL_STORAGE" not in ui_text
        and "一次最多带" not in ui_text,
        "免全量相册权限、无 3 张硬拦",
    )
    check(
        "一排一张图：左缩略图右注释",
        "PhotoThumb(" in ui_text
        and "这张图想说什么（可不写）" in ui_text
        and "rows.forEachIndexed" in ui_text
        and "PhotoRow(" in ui_text,
        "竖排列表，加一张续一排",
    )
    check(
        "选完立刻有反馈",
        "正在处理 0/" in ui_text
        and "相册已取消" in ui_text
        and "正在放进列表" in ui_text
        and "这张读不出来" in ui_text
        and "rememberSaveable" in ui_text,
        "占位 / 取消 / 逐张完成 / 失败留红字 / 状态可保存",
    )
    check(
        "上传完成给完整回执与逐图注释",
        "上传完成" in ui_text and "r.repoPath" in ui_text
        and "这张要说" in ui_text and "r.captions" in ui_text,
        "会话号 / 目录 / 逐文件 / 每张图的话",
    )
    check(
        "附图按 R422 落 attachments/",
        '"img_%02d_%s.jpg"' in uploader
        and '"$dirPath/attachments/' in uploader
        and 'put("attachments", attArr)' in uploader
        and 'put("action_id", actionId)' in uploader
        and 'put("attachment_consent", consent)' in uploader
        and 'put("ocr_skipped", true)' in uploader,
        "img_nn_sha8 / attachments[] / action_id / consent",
    )
    check(
        "选图入口不会因 maxItems 越界闪退",
        "PickMultipleVisualMedia()" in ui_text
        and "getPickImagesMaxLimit" in ui_text
        and "Int.MAX_VALUE" not in ui_text
        and "PickMultipleVisualMedia(Int.MAX_VALUE)" not in ui_text
        and "runCatching {" in ui_text
        and "LOG_PICK_OPEN" in ui_text,
        "默认构造取系统上限 + 启动兜底记日志",
    )
    check(
        "原图有界读取，不让超大图 OOM 掉整进程",
        "IMAGE_SOURCE_MAX_BYTES" in encoder
        and "it.readBytes()" not in encoder
        and "openInputStream" in encoder,
        "32 MiB 上限，超了给一句人话",
    )
    check(
        "逐图注释过同源脱敏且不留原图路径",
        "Sanitizer.note(shot.caption" in uploader
        and "原图 Uri" not in uploader,
        "caption 写进 _session.json",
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
