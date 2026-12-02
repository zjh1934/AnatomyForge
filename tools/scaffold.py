#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""AnatomyForge 骨架生成器（仅骨架阶段运行，不触发任何 Gradle 构建）

用法:
    python3 tools/scaffold.py --apply     # 写出模块与契约文件
    python3 tools/scaffold.py --list      # 只列出将生成的文件

生成后必须执行:
    python3 tools/aoci_index.py --drift
把新增文件补进 aoci.code.txt 的 FRAS 条目。
"""
from __future__ import annotations

import argparse
import os
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# 15 个功能模块：名称 / 职责 / 计划缝合的上游
MODULES: dict[str, tuple[str, str, str]] = {
    "atlas":     ("3D 图谱主视图", "男女双套全身模型、即指即显、旋转/平移/无级缩放/双击聚焦", "android-anatomy-insight 基线 + BodyParts3D 4.0"),
    "layer":     ("分层与可见性", "十二大系统分层、显示/隐藏/独显、透明度 0-100、拆分爆炸、X 光风格", "human-atlas 交互范式参考（仅参考，不进依赖）"),
    "section":   ("剖面与断层", "水平/矢状/冠状三轴剖切、模板缓冲封盖、断层图集叠加、实物断层", "three/examples clipping_stencil 算法移植 + Filament 自定义材质"),
    "search":    ("搜索与术语", "中英拉多语搜索、纠错、FMA 定位、解剖英汉互译", "FMA / Uberon / Wikidata 术语映射（构建期生成）"),
    "detail":    ("结构详情", "起止点/肌肉附着点、神经支配、血供、临床意义、骨性标志", "Gray's Anatomy 1918 公有领域 + MedlinePlus 快照"),
    "quiz":      ("题库与考试", "选择题/开放题、限时模拟考、错题本、Anki apkg 导出", "EnkrateiaLucca/quiz-app 字段格式（License 待核）"),
    "animation": ("动画与动作库", "肌肉动作解析、关节运动、肺通气、瑜伽体式、关键帧参与肌高亮", "Filament gltfio Animator + Khronos glTF-Sample-Models 校验"),
    "meridian":  ("中医经络", "十四经 361/362 经穴、彩色分段连线、取穴、针/灸/砭石/指压/刮痧/火罐", "newearthmartin/acupoints3D（CC0）+ 中医 3D 项目（待核）"),
    "imaging":   ("影像对照", "CT/X 光/麻醉超声、影像病例、断层与 3D 共屏、切片同步", "OHIF/Viewers MPL-2.0（只配置不改源码）；dwv GPL-3.0 禁内联"),
    "rehab":     ("康复与运动", "肌筋膜链、触发点、牵伸、脊柱侧弯、运动医学与训练建议", "预渲染图集 + 内容包；运动处方更名「训练建议」以避医疗类目误判"),
    "specialty": ("专科内容包", "口腔解剖生理/牙周缝合、孕产妇科、动物医学(v2)、医患沟通演示", "公开教学素材（逐项核许可）；动物医学为 v2 弹性项"),
    "notes":     ("笔记与收藏", "4K 截图、画笔标注、结构收藏、浏览历史、三维讲义连播", "Compose Canvas 手写 + Filament readPixels"),
    "ai":        ("AI 助手", "默认关闭的可配置后端问答、Function Calling 定位与剖开", "aallam/openai-kotlin + 自写 BM25 本地 RAG（待核）"),
    "media":     ("课程与发音", "视频课程、图文、中英术语发音与音标显示", "AndroidX Media3 + 系统 TextToSpeech + tts_override.json"),
    "settings":  ("设置与离线", "12 系统离线包、中英日韩西五语、图形质量、开源许可、教育免责", "OkDownload/FileDownloader（待核）+ AppCompatDelegate 语言切换"),
}

MODULE_GRADLE = """// AnatomyForge · feature:{name} （骨架阶段，不执行构建）
// 依赖铁律：仅依赖 :domain；禁止导入 filament / WebView / Room（CI dependency-guard 校验）
plugins {{
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}}

android {{
    namespace = "com.anatomyforge.feature.{name}"
    compileSdk = 35
}}

dependencies {{
    implementation(project(":domain"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.serialization.json)
}}
"""

CONTRACT_KT = """package com.anatomyforge.feature.{name}

/**
 * {title} · 模块对外契约（骨架占位，非最终实现）
 *
 * 职责：{duty}
 * 计划缝合上游：{upstream}
 *
 * 硬约束：
 *  - 仅依赖 :domain，不得出现 filament / WebView / Room 导入
 *  - 渲染能力一律经 SceneContract / UseCase，模块不知道谁在画
 *  - 导航一律发 NavCommand，不引其他模块 UI
 *  - 原 3DBody 会员墙功能在本模块全部默认开放，禁止任何权限判断
 *  - 上游接入前须完成 CONTRIBUTING.md 的缝合五步与 ATTRIBUTION 登记
 */
interface {class_name}Contract {{
    /** 模块入口能力集合，具体实现由 :app 经 Hilt 装配 */
    val featureId: String
        get() = "{name}"

    /** 由 NavCommand 驱动的能力调用入口；返回是否消费 */
    fun onCommand(command: String, payload: String = ""): Boolean
}}
"""

LIB_GRADLE = """// AnatomyForge · :{name} （骨架阶段，不执行构建）
plugins {{
    alias(libs.plugins.{plugin})
    alias(libs.plugins.kotlin.android)
}}

android {{
    namespace = "com.anatomyforge.{name}"
    compileSdk = 35
}}

dependencies {{
{deps}
}}
"""

APP_GRADLE = """// AnatomyForge · :app（骨架阶段；anatomyforge.buildApk=false 禁止打包）
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.anatomyforge.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anatomyforge.app"
        minSdk = 27
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-skeleton"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    // 国内版：Filament + WebView；出海版换 Play Asset Delivery，接口不变
    flavorDimensions += "distribution"
    productFlavors {
        create("domestic") { dimension = "distribution" }
        create("overseas") { dimension = "distribution" }
    }

    buildFeatures { compose = true }
    packaging { jniLibs { useLegacyPackaging = false } }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":render"))
    MODULE_PLACEHOLDER
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.navigation)
    implementation(libs.compose.activity)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
"""

MANIFEST = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- 仅离线资源包下载与可选 AI 使用；无账号/订阅/埋点相关权限 -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

    <application
        android:name=".AnatomyForgeApp"
        android:allowBackup="true"
        android:extractNativeLibs="false"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.AnatomyForge">

        <!-- 启动即进主页：无登录页、无鉴权、无付费墙 -->
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|screenLayout|keyboardHidden">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
"""

STRINGS = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">AnatomyForge</string>
    <!-- 合规硬约束：全站固定，AI 回答强制追加同句 -->
    <string name="disclaimer_education">本产品用于医学教育，不构成诊疗建议</string>
    <string name="attribution_title">开源许可与模型署名</string>
    <string name="no_paywall">全部功能默认开放，无会员与付费入口</string>
    <string name="offline_pack_clear">清理已下载内容</string>
</resources>
"""

THEMES = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.AnatomyForge" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
"""

APP_KT = """package com.anatomyforge.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** 不初始化任何账号 / 订阅 / 埋点 SDK —— 商业运营体系已整块删除 */
@HiltAndroidApp
class AnatomyForgeApp : Application()
"""

MAIN_KT = """package com.anatomyforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import dagger.hilt.android.AndroidEntryPoint

/**
 * 单一 Activity 宿主。启动即进主页，无登录页 / 无鉴权 / 无付费墙判断。
 * 渲染生命周期（Filament Choreographer、WebView pauseTimers、EGL 丢失重建）
 * 统一由 DisposableEffect 托管，禁止各页面自己写。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DisposableEffect(Unit) {
                // TODO(P1): 绑定 SceneContract 生命周期，onPause 停 / onResume 起
                onDispose { /* 释放 EGL 上下文 */ }
            }
            Text("AnatomyForge · 骨架阶段（未构建、未打包）")
        }
    }
}
"""

INTEGRATION_README = """# integration/ · 上游缝合适配层

所有第三方开源代码**必须**经本层适配器接入，feature 模块禁止直连上游 API。

## 五步流程（详见 CONTRIBUTING.md）
1. 核验：`gh repo view <owner/repo> --json license,stargazerCount,pushedAt` 回填 `docs/缝合清单.md`
2. 定接入方式：N / S / B / W / A / X
3. 写适配器：上游 API → `SceneContract` / UseCase / `SceneEvent`
4. 收口契约：feature 层不知道谁在画
5. 登记：`ATTRIBUTION.md` + `aoci.code.txt` + CI 白名单

## 许可头模板（源码复制 S 时必须带）
```
// Origin: <owner/repo>@<commit>
// License: <SPDX>
// Adapted: <改动说明>
// See ATTRIBUTION.md entry A<n>
```

## 接入红线
- dwv（GPL-3.0）、AnkiDroid / genanki（GPL-3.0）：禁止内联，只能文件格式 interoperate
- Z-Anatomy / BodyParts3D 旧版（CC BY-SA）：独立成包、不加密、同许可开放
- OpenStax A&P 2e（CC BY-NC-SA）、Mixamo 免费资产：永久拉黑
- Unity：一票否决
"""

DOMAIN_FILES = {
    "domain/src/main/kotlin/com/anatomyforge/domain/SceneContract.kt": """package com.anatomyforge.domain

import kotlinx.coroutines.flow.Flow

/** 可见性模式：显示 / 隐藏 / X 光 / 独显 */
enum class VisMode { SHOW, HIDE, XRAY, ISOLATE }
enum class Plane { SAGITTAL, CORONAL, AXIAL }
data class SnapSpec(val width: Int, val height: Int, val withAnnotation: Boolean = false)

/**
 * 唯一渲染契约。Filament 与 WebView 两套后端同签名实现。
 * 铁律：渲染后端不持有业务状态；状态唯一源在 ViewModel；同一时刻单后端可见。
 * 剖切位置、AI Function Calling、DICOM 切片同步共用本接口。
 */
interface SceneBackend {
    fun load(manifestRef: String)
    fun select(fma: String, focus: Boolean = true)
    fun setVisibility(fma: String, mode: VisMode)
    fun setClip(plane: Plane, mm: Float, cap: Boolean = true)
    fun playMotion(id: String, t: Float)
    fun snapshot(spec: SnapSpec): String
    val events: Flow<SceneEvent>
}
""",
    "domain/src/main/kotlin/com/anatomyforge/domain/Structure.kt": """package com.anatomyforge.domain

/** 主键统一 FMA ID；中文名以《人体解剖学名词（第二版）》为准自录 */
data class Structure(
    val fma: String,
    val zhCn: String,
    val en: String,
    val system: String,
    val parentFma: String? = null,
    val meshRef: String? = null,
)
""",
    "domain/src/main/kotlin/com/anatomyforge/domain/SceneEvent.kt": """package com.anatomyforge.domain

import kotlinx.serialization.Serializable

/** 跨引擎消息一律走本密封类序列化 JSON；WebView 侧 window.__bridge.post */
@Serializable
sealed interface SceneEvent {
    @Serializable data class Tap(val fma: String, val worldX: Float, val worldY: Float, val worldZ: Float) : SceneEvent
    @Serializable data class Slice(val mm: Float, val plane: String) : SceneEvent
    @Serializable data object Ready : SceneEvent
    @Serializable data class Fps(val value: Int) : SceneEvent
}
""",
    "domain/src/main/kotlin/com/anatomyforge/domain/NavCommand.kt": """package com.anatomyforge.domain

import kotlinx.serialization.Serializable

/** 题库「在 3D 中查看」与 AI「定位甲状腺」走同一条路；模块间不互引 UI */
@Serializable
sealed interface NavCommand {
    @Serializable data class To(val fma: String) : NavCommand
    @Serializable data class Quiz(val chapter: String) : NavCommand
    @Serializable data class Section(val plane: String, val mm: Float) : NavCommand
}
""",
    "domain/src/main/kotlin/com/anatomyforge/domain/RepositoryContracts.kt": """package com.anatomyforge.domain

/** 资产来源倒置：离线包 / APK 内 / CDN / AI 生成四种来源可替换 */
interface StructureRepository { fun findByFma(fma: String): Structure?; fun search(q: String): List<Structure> }
interface QuizRepository { fun randomByChapter(chapter: String, n: Int): List<String> }
interface AssetRepository { fun verifySha256(ref: String): Boolean }
""",
    "domain/src/main/kotlin/com/anatomyforge/domain/UseCases.kt": """package com.anatomyforge.domain

/** 能力用例：feature 层永远不知道谁在画 */
interface ClipUseCase { operator fun invoke(plane: Plane, mm: Float) }
interface FocusUseCase { operator fun invoke(fma: String) }
interface SnapshotUseCase { operator fun invoke(spec: SnapSpec): String }
""",
}

DATA_FILES = {
    "data/src/main/kotlin/com/anatomyforge/data/AssetProvider.kt": """package com.anatomyforge.data

import com.anatomyforge.domain.AssetRepository

/** 抽象资产来源；运行时零网络，构建期工具不得成为运行时依赖 */
interface AssetProvider : AssetRepository {
    fun get(fma: String): String?
    fun listPacks(): List<String>
}
""",
    "data/src/main/kotlin/com/anatomyforge/data/AssetPackManager.kt": """package com.anatomyforge.data

/** 首启 22MB 可玩；全量约 590MB；低内存机强制 LOD2；Doze 下需前台服务 */
interface AssetPackManager {
    fun download(packId: String)
    fun pause(packId: String)
    fun resume(packId: String)
    fun verify(packId: String): Boolean
    fun clear(packId: String)
}
""",
    "data/src/main/kotlin/com/anatomyforge/data/RoomContracts.kt": """package com.anatomyforge.data

/** Room 实体与预置 anatomy.db；表级 FRAS 见 aoci.database.txt
 *  表结构变更必须同步 aoci.database.txt 与 aoci.code.txt */
object RoomContracts {
    const val DB_NAME = "anatomy.db"
    const val DB_VERSION = 1
    val TABLES = listOf(
        "structure", "structure_alias", "mesh_asset", "asset_pack",
        "question", "exam_paper", "wrong_book", "bookmark",
        "annotation", "history", "motion", "acupoint", "imaging_slice",
    )
}
""",
}

RENDER_FILES = {
    "render/src/main/kotlin/com/anatomyforge/render/FilamentBackendContract.kt": """package com.anatomyforge.render

/** Filament 后端边界：裁剪平面 / 图层 / X 光材质 / 截图 / Draco 注册
 *  onPause 停 Choreographer，onResume 起；EGL 丢失须重建场景；排除 sceneform 遗留符号 */
interface FilamentBackendContract {
    fun registerDracoDecoder()
    fun applyClip(plane: String, mm: Float)
    fun readPixels(width: Int, height: Int): String
}
""",
    "render/src/main/kotlin/com/anatomyforge/render/WebBackendContract.kt": """package com.anatomyforge.render

/** WebView 兜底域：DICOM / 经络 / 离线页
 *  同一时刻只允许一个后端可见；鸿蒙 WebGL 降级时切图片序列模式；后台 pauseTimers() */
interface WebBackendContract {
    fun loadOfflinePage(assetPath: String)
    fun pauseTimers()
    fun resumeTimers()
}
""",
    "render/src/main/kotlin/com/anatomyforge/render/JsBridge.kt": """package com.anatomyforge.render

/** 白名单消息桥；禁用 addJavascriptInterface 裸暴露
 *  DICOM 切片同步、经络取穴、AI Function Calling 共用本协议 */
object JsBridge {
    const val CHANNEL = "__bridge"
    val ALLOWED_TYPES = setOf("slice", "tap", "ready", "fps", "focus", "quiz")
    fun encode(type: String, payload: String): String = "{\\"type\\":\\"$type\\",\\"payload\\":$payload}"
}
""",
}

SCHEMA_FILES = {
    "assets/schemas/fma_map.csv": """source_id,source_repo,fma_id,zh_cn,en,en_alt,system,parent_fma
# 全工程最重要的单一数据源；改动须 PR 评审
# 对齐策略：同名拉丁词自动匹配 -> bbox IoU + 拓扑哈希候选 -> 人工审校约 300 条
# 左右轴：X 取反修正后必须重算 bbox，成对骨 X 均值符号单测断言
""",
    "assets/schemas/manifest.schema.json": """{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "AnatomyForge asset manifest",
  "type": "object",
  "required": ["version", "items"],
  "properties": {
    "version": { "type": "integer" },
    "items": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["fma_id", "file", "license", "sha256"],
        "properties": {
          "fma_id": { "type": "string" },
          "zh_cn": { "type": "string" },
          "en": { "type": "string" },
          "system": { "type": "string" },
          "file": { "type": "string" },
          "license": { "enum": ["CC-BY-4.0", "CC-BY-SA-4.0", "CC-BY-SA-2.1-JP", "CC0-1.0", "MIT", "Apache-2.0"] },
          "source": { "type": "string" },
          "no_encryption": { "type": "boolean" },
          "size": { "type": "integer" },
          "sha256": { "type": "string" }
        }
      }
    }
  }
}
""",
    "assets/schemas/acupoints.schema.json": """{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "AnatomyForge acupoint",
  "type": "object",
  "required": ["id", "name_zh", "meridian", "reviewed"],
  "properties": {
    "id": { "type": "string" },
    "name_zh": { "type": "string" },
    "name_en": { "type": "string" },
    "meridian": { "type": "integer", "minimum": 1, "maximum": 14 },
    "position_3d": { "type": "array", "items": { "type": "number" }, "minItems": 3, "maxItems": 3 },
    "reviewed": { "type": "boolean" },
    "source": { "type": "string" },
    "note": { "const": "教学交互预览，未完成专业医学审校；不含经外奇穴/耳穴/头针体系" }
  }
}
""",
    "assets/schemas/quiz.schema.json": """{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "AnatomyForge quiz question",
  "type": "object",
  "required": ["id", "question", "type", "chapter"],
  "properties": {
    "id": { "type": "string" },
    "question": { "type": "string" },
    "type": { "enum": ["single", "multiple", "open"] },
    "options": { "type": "array", "items": { "type": "string" } },
    "answer": { "type": "string" },
    "analysis": { "type": "string" },
    "chapter": { "type": "string" },
    "fma_refs": { "type": "array", "items": { "type": "string" } },
    "license_note": { "const": "自编题目；禁止搬运竞品题库或 OpenStax A&P 2e 原文（CC BY-NC-SA）" }
  }
}
""",
    "assets/schemas/motion.schema.json": """{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "AnatomyForge motion",
  "type": "object",
  "required": ["motion_id", "glb_file", "frames"],
  "properties": {
    "motion_id": { "type": "string" },
    "glb_file": { "type": "string" },
    "frames": {
      "type": "array",
      "items": {
        "type": "object",
        "properties": {
          "frame": { "type": "integer" },
          "highlight": { "type": "array", "items": { "type": "string" } }
        }
      }
    },
    "license_note": { "const": "动作库自产或购断；禁止 Mixamo 免费资产（ToS 限非商业）" }
  }
}
""",
}


def build_files() -> dict[str, str]:
    files: dict[str, str] = {}

    for name, (title, duty, upstream) in MODULES.items():
        cls = "".join(p.capitalize() for p in name.split("_"))
        files[f"feature/{name}/build.gradle.kts"] = MODULE_GRADLE.format(name=name)
        files[f"feature/{name}/src/main/kotlin/com/anatomyforge/feature/{name}/Contract.kt"] = (
            CONTRACT_KT.format(name=name, title=title, duty=duty, upstream=upstream, class_name=cls)
        )

    for name, plugin, deps in [
        ("domain", "android.library", "    implementation(libs.kotlinx.serialization.json)"),
        ("data", "android.library", "    implementation(project(\":domain\"))\n    implementation(libs.room.runtime)\n    implementation(libs.room.ktx)"),
        ("render", "android.library", "    implementation(project(\":domain\"))\n    implementation(libs.filament.android)\n    implementation(libs.filament.gltfio)"),
    ]:
        files[f"{name}/build.gradle.kts"] = LIB_GRADLE.format(name=name, plugin=plugin, deps=deps)

    feature_deps = "\n".join(f'    implementation(project(":feature:{n}"))' for n in MODULES)
    files["app/build.gradle.kts"] = APP_GRADLE.replace("    MODULE_PLACEHOLDER", feature_deps)
    files["app/src/main/AndroidManifest.xml"] = MANIFEST
    files["app/src/main/res/values/strings.xml"] = STRINGS
    files["app/src/main/res/values/themes.xml"] = THEMES
    files["app/src/main/kotlin/com/anatomyforge/app/AnatomyForgeApp.kt"] = APP_KT
    files["app/src/main/kotlin/com/anatomyforge/app/MainActivity.kt"] = MAIN_KT
    files["integration/README.md"] = INTEGRATION_README
    files["assets/models/.gitkeep"] = ""
    files["assets/packs/.gitkeep"] = ""

    files.update(DOMAIN_FILES)
    files.update(DATA_FILES)
    files.update(RENDER_FILES)
    files.update(SCHEMA_FILES)
    return files


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true", help="写出文件")
    ap.add_argument("--list", action="store_true", help="只列出文件")
    args = ap.parse_args()
    files = build_files()
    print(f"将生成 {len(files)} 个骨架文件：")
    for p in sorted(files):
        print("  ", p)
    if args.apply:
        for rel, content in files.items():
            path = ROOT / rel
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content, encoding="utf-8")
        print(f"\n已写出 {len(files)} 个文件。")
        print("下一步：python3 tools/aoci_index.py --drift   # 补齐 FRAS 条目")
    elif not args.list:
        print("\n（未加 --apply，仅预览。加 --apply 才写文件）")


if __name__ == "__main__":
    main()
