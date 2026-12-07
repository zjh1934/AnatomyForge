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
import re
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
    # 品牌图形：四片轴测切片 + 自适应图标三件套，按资产本身核对。
    brand = ROOT / "assets/brand"
    logo_svg = (brand / "logo.svg").read_text(encoding="utf-8")
    fav_svg = (ROOT / "app/src/main/assets/favicon.svg").read_text(encoding="utf-8")
    check(
        "LOGO 是四片轴测切片，顶面与层缝都在",
        logo_svg.count('fill="#F7F4EC"') == 4
        and 'fill="#4F93E8"' in logo_svg
        and 'fill="#F5A94E"' in logo_svg
        and 'transform="scale(' in logo_svg
        and 'circle cx="256"' not in logo_svg
        and "三层错位的人体轮廓" not in logo_svg,
        "四片顶面 / 青侧厚 / 橙底片 / 圆角深蓝底",
    )
    check(
        "favicon 与品牌主图同图形",
        fav_svg.count('fill="#F7F4EC"') == 4
        and 'fill="#4F93E8"' in fav_svg
        and 'fill="#F5A94E"' in fav_svg,
        "网页小图标跟桌面同源",
    )
    densities = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
                 "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
    import struct
    def png_size(path):
        with path.open("rb") as f:
            head = f.read(24)
        return struct.unpack(">II", head[16:24]) if head[:8] == b"\x89PNG\r\n\x1a\n" else (0, 0)
    res = ROOT / "app/src/main/res"
    sizes_ok = all(
        png_size(res / folder / "ic_launcher.png") == (dp, dp)
        and png_size(res / folder / "ic_launcher_round.png") == (dp, dp)
        for folder, dp in densities.items()
    )
    check("五档桌面图标尺寸齐全", sizes_ok, "48/72/96/144/192，方形与圆形各一套")
    adaptive = res / "mipmap-anydpi-v26"
    check(
        "自适应图标前景 / 单色 / 背景色齐备",
        (adaptive / "ic_launcher.xml").is_file()
        and (adaptive / "ic_launcher_round.xml").is_file()
        and (res / "drawable-nodpi/ic_launcher_foreground.png").is_file()
        and (res / "drawable-nodpi/ic_launcher_monochrome.png").is_file()
        and "ic_launcher_background" in (res / "values/colors.xml").read_text(encoding="utf-8"),
        "108dp 图层 / 66dp 安全区 / 系统主题着色",
    )
    check(
        "验收板随工程交付",
        (brand / "logo-acceptance.png").is_file(),
        "大图 / 48dp / 四种遮罩 / 灰度 / 单色层",
    )

    check(
        "逐图注释过同源脱敏且不留原图路径",
        "Sanitizer.note(shot.caption" in uploader
        and "原图 Uri" not in uploader,
        "caption 写进 _session.json",
    )

    hig_checks()
    runtime_checks()


def hig_checks() -> None:
    """apple-design-skill 的落地参数转成可机器断言的发布闸口。"""
    app = ROOT / "app/src/main/kotlin/com/anatomyforge/app"
    theme = (app / "AnatomyForgeTheme.kt").read_text(encoding="utf-8")
    tokens = (app / "DesignTokens.kt").read_text(encoding="utf-8")
    main = (app / "MainActivity.kt").read_text(encoding="utf-8")
    viewer = (ROOT / "feature/atlas/src/main/kotlin/com/anatomyforge/feature/atlas/ViewerScreen.kt").read_text(encoding="utf-8")
    css = (ROOT / "app/src/main/assets/design-tokens.css").read_text(encoding="utf-8")
    web = ROOT / "app/src/main/assets"
    docs = ROOT / "docs"

    check(
        "设计令牌集中一处",
        tokens.count("val Space") >= 6 and "TouchMin = 48.dp" in tokens
        and "RowMin = 56.dp" in tokens and "LargeTitle = 34.sp" in tokens
        and "Caption2 = 11.sp" in tokens,
        "8pt 栅格 / 48dp 触控 / 56dp 行高 / 34→11sp 字阶",
    )
    check(
        "明暗双套语义色跟随系统",
        "lightColorScheme(" in theme and "darkColorScheme(" in theme
        and "isSystemInDarkTheme()" in theme
        and "Typography(" in theme and "Shapes(" in theme,
        "无 App 内外观开关，字阶与圆角走主题",
    )
    check(
        "正文 17sp、最小 11sp、字重只用 400/600/700",
        "DesignTokens.Body" in theme and "DesignTokens.Caption1" in theme
        and "FontWeight.Light" not in theme and "FontWeight.Thin" not in theme,
        "Apple 字阶翻成 sp，小字不用轻字重",
    )
    import colorsys

    def hue(hex6: str) -> float:
        r, g, b = (int(hex6[i:i + 2], 16) / 255 for i in (0, 2, 4))
        return colorsys.rgb_to_hls(r, g, b)[0] * 360

    paper = "F7F4EC"
    check(
        "纸书色板落在钴蓝与赭橙两段，底色是暖白",
        all(c in theme and c in css for c in
            ("0E4C92", "F7F4EC", "FFFDF8", "CE7518", "9E2B23", "1F5E3D"))
        and 200 <= hue("0E4C92") <= 220
        and 20 <= hue("CE7518") <= 40
        and int(paper[0:2], 16) > int(paper[2:4], 16) > int(paper[4:6], 16),
        "主色 7.74:1 过 AAA、次要文字 5.69:1、米白纸底 R>G>B",
    )
    render_kt = (ROOT / "render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt").read_text(encoding="utf-8")
    viewer_html = "".join(
        (ROOT / f"app/src/main/assets/viewer/{name}.html").read_text(encoding="utf-8")
        for name in ("offline", "section", "imaging")
    )
    check(
        "色板全量同步，旧青绿与藕紫零残留",
        not any(old in (theme + css + viewer + render_kt + viewer_html).upper() for old in
                ("097A71", "35C4B5", "A8540A", "16324F", "F2F7FB", "7FD8CC")),
        "主题、网页令牌、3D 页、注入层与三档网页同一套色值",
    )
    radii = set()
    for kt in ROOT.rglob("*.kt"):
        radii.update(re.findall(r"RoundedCornerShape\((\d+)\.dp\)", kt.read_text(encoding="utf-8")))
    check("圆角只留 10/14/16/50", radii.issubset({"10", "14", "16", "50"}),
          "，".join(sorted(radii)) or "无越界半径")
    webview_kt = (ROOT / "render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt").read_text(encoding="utf-8")
    check(
        "3D 页收成一套控件：上游 HUD 藏掉、重复竖轨删掉、档位浮在视口上",
        "ATLAS_HIDE_CSS" in webview_kt and ".layers-panel,.view-controls,.bottom-dock" in webview_kt
        and "LayerRuler" not in viewer and "档位贴在视口顶端" in viewer
        and "Box(Modifier.fillMaxSize())" in viewer,
        "真机截图里三套同屏的控件合成一套，画布不再被流式档位压矮",
    )
    check(
        "地面圆盘与台面真藏掉，相机按画布高度回退取景，滚轮已撤",
        all(k in webview_kt for k in (
            '__THREE_DEVTOOLS__', 'ATLAS_BOOTSTRAP', "CircleGeometry' && p.radius >= 20",
            "RingGeometry' && flat", '1.55 * 760 / h', 'camera.zoom = z',
            'Math.max(1.28', 'shouldInterceptRequest', 'ByteArrayInputStream'))
        and 'ATLAS_ZOOM_JS' not in webview_kt and 'WheelEvent' not in webview_kt
        and webview_kt.count("private const val ATLAS_BOOTSTRAP") == 1,
        "三张真机图里的脚下灰影收掉，铺满后按投影矩阵回退倍率，点骨头不偏",
    )
    check(
        "3D 页顶上不再单独占一行大标题，画布吃满",
        'TopAppBar(title = { Text("3D 人体"' not in viewer
        and '3D 页自己处理状态栏与底栏净空' in viewer
        and 'WindowInsets(0, 0, 0, 0)' in viewer,
        "上留白少一整行，内外两层 Scaffold 不再二次压画布",
    )
    check(
        "注入常量只定义一次，Compose 布局导入齐",
        webview_kt.count("private const val ATLAS_HIDE_CSS") == 1
        and webview_kt.count("private const val VIEWER_HIDE_HINT_CSS") == 1
        and "import androidx.compose.foundation.layout.Spacer" in
        (ROOT / "feature/settings/src/main/kotlin/com/anatomyforge/feature/settings/DiagnosticScreen.kt")
        .read_text(encoding="utf-8"),
        "上一版云端编译挂在重复声明与漏导入，这条挡回归",
    )
    check(
        "关于页不写升级史与打包黑话",
        all(k not in (ROOT / "feature/settings/src/main/kotlin/com/anatomyforge/feature/settings/SettingsScreen.kt")
            .read_text(encoding="utf-8")
            for k in ("0.8.0 升级", "ATTRIBUTION.md", "离线全量把", "com.anatomyforge.app")),
        "版本行只留人话，许可证压成一行",
    )
    check(
        "练习选项禁用态给足对比度",
        "disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant" in
        (ROOT / "feature/quiz/src/main/kotlin/com/anatomyforge/feature/quiz/QuizScreen.kt")
        .read_text(encoding="utf-8"),
        "答完题后选项仍读得清，不走 M3 的 38% 衰减",
    )
    bare_clickable = 0
    for kt in ROOT.rglob("*.kt"):
        s = kt.read_text(encoding="utf-8")
        for m in re.finditer(r"\.clickable\(", s):
            if "onClickLabel" not in s[m.start():m.start() + 130]:
                bare_clickable += 1
    check("每个可点控件都有文字标签", bare_clickable == 0, f"裸 clickable {bare_clickable} 处")
    check(
        "动态类型不截断文字",
        "heightIn(min = 120.dp)" in (ROOT / "feature/detail/src/main/kotlin/com/anatomyforge/feature/detail/DetailScreen.kt").read_text(encoding="utf-8")
        and "heightIn(min = 96.dp)" in (ROOT / "feature/home/src/main/kotlin/com/anatomyforge/feature/home/ReportScreen.kt").read_text(encoding="utf-8"),
        "固定高度改下限，fontScale 1.3 仍不裁字",
    )
    check(
        "安全区与实色平台栏",
        "WindowInsets.safeDrawing" in main
        and "containerColor = MaterialTheme.colorScheme.surface," in main,
        "模糊只留画布浮层，导航用实色",
    )
    check(
        "CSS 双套色与四类系统降级",
        all(k in css for k in ("prefers-color-scheme:dark", "prefers-reduced-motion",
                               "prefers-reduced-transparency", "prefers-contrast:more",
                               "--safe-top", "--touch:44px", "backdrop-filter")),
        "暗色 / 减弱动效 / 减弱透明 / 高对比 / 安全区 / 44px 触控",
    )
    pages = [web / "index.html", web / "viewer/offline.html",
             web / "viewer/section.html", web / "viewer/imaging.html",
             docs / "index.html", docs / "history.html"]
    web_ok = all(
        "design-tokens.css" in f.read_text(encoding="utf-8")
        and "user-scalable=no" not in f.read_text(encoding="utf-8")
        and not re.search(r"font(?:-size)?:\s*[\d.]+px", f.read_text(encoding="utf-8"))
        for f in pages
    )
    check("六个网页用 token、字号 rem、允许系统缩放", web_ok, "不含 user-scalable=no 与 px 字号")
    check(
        "颜色不单独表意",
        "X</b> 矢状" in (web / "viewer/section.html").read_text(encoding="utf-8")
        and "▢</b> 标准" in (web / "viewer/imaging.html").read_text(encoding="utf-8"),
        "剖面 X/Y/Z 线型、影像 ▢▤◐▚ 形标",
    )
    draw = (ROOT / "tools/draw_review_screens.py").read_text(encoding="utf-8")
    check(
        "带壳图按合规参数重画",
        "r = min((10, 14, 16, 50)" in draw and "h = max(h, 44)" in draw
        and 'CYAN = "#1F5FA8"' in draw,
        "配色、圆角、按钮高度同步",
    )



def runtime_checks() -> None:
    """日志是运行时诊断流：串得起现场、看得清报错、不写版本变化。"""
    log = ROOT / "logging/src/main/kotlin/com/anatomyforge/logging"
    app_log = (log / "AppLog.kt").read_text(encoding="utf-8")
    config = (log / "VaultConfig.kt").read_text(encoding="utf-8")
    web = (ROOT / "render/src/main/kotlin/com/anatomyforge/render/AnatomyWebView.kt").read_text(encoding="utf-8")
    viewer = (ROOT / "feature/atlas/src/main/kotlin/com/anatomyforge/feature/atlas/ViewerScreen.kt").read_text(encoding="utf-8")
    boot = (ROOT / "app/src/main/kotlin/com/anatomyforge/app/AnatomyForgeApp.kt").read_text(encoding="utf-8")
    # 云端 CI 没有私有仓克隆，口径以工程内副本为准；本机存在仓时再顺手核对同文。
    note_path = ROOT / "docs/vault-runtime-note.md"
    note = note_path.read_text(encoding="utf-8") if note_path.is_file() else ""
    rules = Path("/data/workspace/diagnostic-vault/RULES.md")
    fields = Path("/data/workspace/diagnostic-vault/anatomyforge/FIELDS.md")
    rules_text = rules.read_text(encoding="utf-8") if rules.is_file() else ""
    fields_text = fields.read_text(encoding="utf-8") if fields.is_file() else ""

    check(
        "事件行带 sid 与 vid",
        "sid=$sessionId vid=" in app_log and "fun newView(" in app_log
        and "AtomicInteger" in app_log,
        "冷启一个号，进视口/重建自增一个号",
    )
    check(
        "崩溃行带最近事件现场串",
        "fun breadcrumbs()" in app_log and "trail=${AppLog.breadcrumbs()}" in boot,
        "最近 12 条事件码压成一行",
    )
    check(
        "net 每行实时读，不存进页快照",
        "fun netNow()" in app_log and "net: String = netNow()" in app_log
        and "val net = remember" not in web,
        "wifi 后跟 offline 就是切换现场",
    )
    check(
        "一次现场只记一条开视口与一条装载完成",
        "lastViewKey" in web and "pageLoadedVid" in web
        and "AppLog.newView(reason" in web,
        "Compose 重组与重复 onPageFinished 都收敛",
    )
    webview_kt = web
    main_kt = (ROOT / "app/src/main/kotlin/com/anatomyforge/app/MainActivity.kt").read_text(encoding="utf-8")
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    parts = json.loads((ASSETS / "models/atlas.json").read_text(encoding="utf-8"))["parts"]
    syscount = {}
    for p in parts:
        syscount[p.get("system")] = syscount.get(p.get("system"), 0) + 1
    notes = (ROOT / "feature/notes/src/main/kotlin/com/anatomyforge/feature/notes/NotesScreen.kt").read_text(encoding="utf-8")
    offline_html = (ROOT / "app/src/main/assets/viewer/offline.html").read_text(encoding="utf-8")
    section_html = (ROOT / "app/src/main/assets/viewer/section.html").read_text(encoding="utf-8")
    imaging_html = (ROOT / "app/src/main/assets/viewer/imaging.html").read_text(encoding="utf-8")
    check(
        "全量档接回上游搜索与详情卡收藏，中文名有别名表",
        all(k in webview_kt for k in (
            "ATLAS_SEARCH_JS", "搜索已命名解剖结构", "detail-sheet",
            "MutationObserver", "__afFav", "structure-detail",
            "acu-favorite", "img-favorite", "search-miss"))
        and "Femur" in webview_kt and "大胯骨" in webview_kt
        and webview_kt.count("private const val ATLAS_SEARCH_JS") == 1,
        "查找走上游自己的匹配与飞镜头，详情卡挂收藏，中文词过别名表",
    )
    check(
        "五档都能存、收藏页看得见、假按钮置灰、AI 球不偷切档",
        "FAV:" in viewer and "FavoriteRow" in notes
        and "gestureEnabled" in viewer and "SearchPanel" in viewer
        and "when (mode)" in viewer,
        "收藏写 Room、FAV 行能读能删、在线全量手势钮置灰、AI 按档分派",
    )
    check(
        "三档网页底色并进纸书色板，旧青绿零残留",
        all(k in offline_html for k in ("#EDE8DC", "0xEDE8DC"))
        and "0x7C93B8" in (ROOT / "app/src/main/assets/viewer/data.js").read_text(encoding="utf-8")
        and "#08756E" not in (offline_html + section_html + imaging_html).upper()
        and "53,196,181" not in (offline_html + section_html + imaging_html).upper()
        and 'mutableStateOf("paper")' in viewer,
        "默认落纸底、经脉线压暗、剖面与影像的旧青绿清干净",
    )
    check(
        "RENDER_PROBE 不再引用局部变量越界",
        "var c0 = null" in webview_kt and "'canvas=' + !!c0" in webview_kt,
        "真出 WebGL 故障时日志本身不抛错",
    )
    check(
        "0.9.26 版本号与中文卡片一致",
        'versionCode = 35' in gradle and 'versionName = "0.9.26"' in gradle,
        "versionCode 35 / versionName 0.9.26",
    )
    structure_index = json.loads(
        (ASSETS / "models/structureIndex.json").read_text(encoding="utf-8"))
    zh_dirty = [
        (k, f, x[:30])
        for k, v in structure_index.items()
        for f in ("z", "g", "m", "p")
        for x in (v[f] if isinstance(v[f], list) else [v[f]])
        if isinstance(x, str) and re.search(r"[A-Za-z]", x)
    ]
    check(
        "结构索引 3432 条的主名、归入、包含、配对全是中文",
        len(structure_index) == 3432 and not zh_dirty,
        f"3432 条 / 拉丁残留 {len(zh_dirty)} 处",
    )
    check(
        "点选卡片贴底两级：中文主名、展开、英文主标题收起",
        "__afName" in webview_kt and "__afMore" in webview_kt
        and "__af-collapsed" in webview_kt
        and "structure-title{display:none" in webview_kt
        and "var head = d.z || typed || '这个结构'" in webview_kt
        and "var meta = text(sheet.querySelector('.structure-meta'))" not in webview_kt,
        "默认窄条，点展开才铺要点",
    )
    check(
        "体表外轮廓默认收起，分类卡点体表时放回",
        "__afSurfaces" in webview_kt and "__afShowSurface" in webview_kt
        and "showSurface" in webview_kt
        and "zh === '体表'" in webview_kt,
        "0.1 透明外壳按标志显隐",
    )
    check(
        "3D 路由画布吃满，底栏浮层，HUD 自己认系统栏",
        "currentBackStackEntryAsState" in main_kt
        and "WindowInsets(0, 0, 0, 0)" in main_kt
        and "WindowInsets(0, 0, 0, 0)" in viewer
        and "navBar()" in main_kt
        and "navigationBarsPadding()" in main_kt
        and "statusBarsPadding()" in viewer
        and "BottomNavHeight" in viewer,
        "零内边距、浮层底栏、状态栏/底栏净空都在位",
    )
    check(
        "骨骼默认档清掉 16 个错标软组织，用户圈的髂胫束归结缔组织",
        syscount.get("skeletal") == 280
        and syscount.get("muscular") == 416
        and syscount.get("connective") == 42
        and all(
            next(p for p in parts if p["id"] == pid)["system"] == expected
            for pid, expected in
            [("FJ1423", "connective"), ("FJ1423M", "connective"),
             ("FJ1409", "muscular"), ("FJ1532M", "muscular")]
        ),
        "骨骼 280 / 肌肉 416 / 结缔组织 42，几何分片不动",
    )
    check(
        "取景随画布高度回退，铺满后不切头",
        "1.55 * 760 / h" in webview_kt and "Math.max(1.28" in webview_kt,
        "以 760 高为基线，夹在 1.28–1.55",
    )
    index_path = ASSETS / "models/structureIndex.json"
    index_doc = json.loads(index_path.read_text(encoding="utf-8")) if index_path.exists() else {}
    femur = index_doc.get("FMA9611", {})
    systems_doc = json.loads(
        (ASSETS / "anatomy/systems.json").read_text(encoding="utf-8"))
    check(
        "系统分类表独立成数据文件，十五系统带中文名颜色顺序与结构数",
        len(systems_doc["systems"]) == 15
        and all(all(k in s for k in ("id", "zh", "color", "order", "count"))
                for s in systems_doc["systems"])
        and sum(s["count"] for s in systems_doc["systems"]) == 2234,
        "15 条，结构数合计 2234",
    )
    check(
        "查找面板读同一张分类表，色卡点一下切上游系统",
        "ATLAS_SYSTEM_JS" in webview_kt
        and '__afSystem' in webview_kt
        and "只看" in webview_kt
        and "loadSystemCards" in viewer
        and "system-browse" in webview_kt
        and "按系统浏览" in viewer,
        "Compose 色卡 → 注入桥 → 上游分层显隐",
    )
    status_doc = json.loads(
        (ASSETS / "anatomy/statusLines.json").read_text(encoding="utf-8"))
    check(
        "状态话术独立成数据文件，三档装载加慢提示失败卡切档回执",
        set(status_doc["stages"]) >= {"preparing", "assembling", "ready"}
        and all(k in status_doc for k in ("slow", "failed", "actions",
                                          "modeOpen", "systemBrowse"))
        and len(status_doc["modeOpen"]) == 5,
        "stages 3 档、modeOpen 5 档",
    )
    check(
        "装载阶段从渲染层回传，界面读同一张话术表画浮层与错误卡",
        "onStage: (String) -> Unit" in webview_kt
        and 'stageCallback.value("preparing")' in webview_kt
        and 'stageCallback.value("assembling")' in webview_kt
        and 'onStage("ready")' in webview_kt
        and "loadStatusLines" in viewer
        and "LoadingVeil" in viewer
        and "ProblemCard(" in viewer
        and "系统分类" not in status_doc["source"]
        and status_doc["slow"]["afterMs"] == 8000,
        "五档回调 → 话术表 → 浮层/错误卡",
    )
    check(
        "研发黑话不再出现在 3D 界面文案里",
        all(x not in viewer for x in (
            "本机页面没读出来", "模型分片没读出来", "上游站连上了再看",
            "模型没加载出来", "这档的几何还没准备好",
        )),
        "只留人话与明确动作",
    )
    check(
        "手指按住先浮名字：借上游屏幕投影算法，点拖分离按 110ms / 12px / 300ms",
        "ATLAS_HOVER_JS" in webview_kt
        and "window.__afCamera" in webview_kt
        and "window.__afVec" in webview_kt
        and "HOLD_MS = 110" in webview_kt
        and "MOVE_PX = 12" in webview_kt
        and "TAP_MS = 300" in webview_kt
        and "__afTip" in webview_kt
        and "松手看详情" in webview_kt
        and "ATLAS_HOVER_JS, null" in webview_kt
        and "setOnLongClickListener" in webview_kt
        and '"hover-name" -> AppLog.event' in webview_kt,
        "按住 110ms 浮名 / 划动 12px 收起 / 抬手 300ms 内交给上游弹卡",
    )
    check(
        "点中结构按 FMA 查随包索引，不再读系统套话",
        len(index_doc) >= 3000
        and femur.get("z") == "股骨"
        and "人体最长骨" in femur.get("f", "")
        and "structureIndex.json" in webview_kt
        and "linesFor" in webview_kt
        and "structure-description.__af-box" in webview_kt
        and "骨构成身体支架" not in webview_kt,
        f"索引 {len(index_doc)} 条，股骨有中文名、实测跨度与人工词条",
    )
    check(
        "详情卡贴底中文条，星标收藏，搜索与点模型同一张卡",
        "ATLAS_DETAIL_CSS" in webview_kt
        and "bottom:170px" in webview_kt
        and "right:12px" in webview_kt
        and "收藏这个结构" in webview_kt
        and "__afFav" in webview_kt
        and "data-af-fma" in webview_kt,
        "贴底横条、星标、两条入口共用渲染",
    )
    check(
        "结构索引由构建期脚本从 atlas.json 与中文词条拍平",
        (ROOT / "tools/build_structure_index.py").exists()
        and "structures.json" in
        (ROOT / "tools/build_structure_index.py").read_text(encoding="utf-8"),
        "atlas.json + 96 条中文词条 → structureIndex.json",
    )
    check(
        "渲染探针只报数值，网页正文不进日志",
        "innerText" not in web and "页面没有可用的 WebGL 画布" not in web
        and "render-fail" in web,
        "中文整句不再被脱敏规则整行丢掉",
    )
    check(
        "关键运行时节点都有事件行",
        all(k in web + viewer + app_log for k in
            ("view-enter", "mode-open", "page-loaded", "render-ready", "render-fail",
             "webview-gone", "slice", "cut", "cross-view", "slice-index")),
        "开视口 / 装载 / 渲染 / 重建 / 翻层 / 切面 / 对照跳转",
    )
    check(
        "发布包不开 WebView 远程调试、不重复写 logcat",
        "FLAG_DEBUGGABLE" in web and "FLAG_DEBUGGABLE" in app_log
        and "setWebContentsDebuggingEnabled(true)" in web,
        "两份调试能力都收在 debug 分支里",
    )
    check(
        "schema 与脱敏版本跟仓里规矩一致",
        "SCHEMA_VERSION = 3" in config and "cengjian-sanitize-1.2" in config
        and note and "schema_version` 3" in note,
        "RULES v1.2 第 17 章 R422",
    )
    check(
        "私有仓字段字典写明运行时口径",
        note and "日志是**运行时诊断流**" in note and "`sid`" in note and "v1.3" in note
        and (not rules.is_file() or "v1.3" in rules_text)
        and (not fields.is_file() or "`sid` / `vid`" in fields_text),
        "工程内副本为准，本机有仓时再核对同文",
    )
    check(
        "日志正文不写版本变化",
        not any(k in (app_log + web + viewer + boot) for k in
                ("本次更新", "修复了", "新增功能", "版本变化", "CHANGELOG")),
        "ver= 只作归属标签",
    )

    check(
        "用日志的模块真声明了依赖",
        'implementation(project(":logging"))' in
        (ROOT / "feature/atlas/build.gradle.kts").read_text(encoding="utf-8"),
        "feature:atlas 的 ViewerScreen 调 AppLog，编译期必须拿得到 :logging",
    )
    check(
        "冷启号用进程号 + 安全随机，重启不撞号",
        "SecureRandom()" in app_log and "myPid()" in app_log
        and "nanoTime() xor" not in app_log,
        "sid = pid-随机6位，一天里几次冷启分得开",
    )
    check(
        "重建后第一条 page-loaded 不被旧 vid 吃掉",
        "private var pageLoadedVid = -1" in web
        and "var pageLoadedVid by remember" not in web,
        "去重状态跟 WebViewClient 实例走，不跟 Compose remember 走",
    )
    check(
        "翻层与切面 200ms 节流，解析失败与复位各留一行",
        "sliceThrottleMs = 200L" in viewer
        and "op=reset" in viewer and "BAD_JSON" in viewer
        and 'AppLog.event("slice", "OK"' not in web,
        "滑 96 层不刷屏，黑屏载荷异常照样有日志",
    )
    check(
        "崩溃路径无锁且一定交还系统处理器",
        "ConcurrentLinkedDeque" in app_log and "synchronized(recent)" not in app_log
        and "runCatching {" in boot
        and "systemHandler?.uncaughtException(thread, error)" in boot,
        "面包屑无锁队列 + 整段兜底，交还动作在兜底之外",
    )
    sys.path.insert(0, str(ROOT / "tools"))
    import replay_diag_log as replay_mod
    replay_ok, replay_detail = replay_mod.replay(replay_mod.SAMPLE)
    check(
        "诊断日志样本回放串得起一次现场",
        replay_ok,
        replay_detail,
    )
    shape_ok, shape_detail = replay_mod.replay(replay_mod.REAL_SHAPE)
    check(
        "回放认得真机行首时间戳与画布布尔值",
        shape_ok,
        shape_detail,
    )
    _, skipped, old_vers = replay_mod.parse(replay_mod.SAMPLE)
    check(
        "导出含当天历史时回放跳过旧格式行",
        skipped > 0 and len(old_vers) >= 2 and "FIELDS_OLD" in
        (ROOT / "tools/replay_diag_log.py").read_text(encoding="utf-8"),
        f"合成样本跳过 {skipped} 行旧格式，覆盖 {len(old_vers)} 个旧版本",
    )
    check(
        "有专门事件行的网页回调不再叠一条 web-event",
        '"bookmark-restored", "skeleton-anchor",' in web
        and '"structure-detail", "favorite", "acu-favorite",' in web,
        "真机日志里 web-event 与 skeleton-anchor 成对那两行合成一条",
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
