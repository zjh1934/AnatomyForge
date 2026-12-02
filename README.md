# 层见 · AnatomyForge

<p align="center"><img src="assets/brand/logo-512.png" width="140" alt="层见"><br><b>一层层看清楚人体</b></p>

开源代码缝出来的 Android 3D 解剖学习 App，对着 3DBody 的功能广度做，给人日常用。

| 项 | 值 |
|---|---|
| 软件名 | **层见**（英文 AnatomyForge） |
| 包名 | `com.anatomyforge.app` |
| LOGO | 三层错位人体 + 剖切线，深蓝配青橙白，SVG 源在 `assets/brand/logo.svg` |
| 主页 | https://zjh1934.github.io/AnatomyForge/ |
| 历史版本 / APK | https://zjh1934.github.io/AnatomyForge/history.html |
| 仓库 | https://github.com/zjh1934/AnatomyForge |

## 下载

推一个 `v` 开头的标签，GitHub Actions 就装 JDK 与 Android SDK、编出 APK、发到 [Releases](https://github.com/zjh1934/AnatomyForge/releases)，并把版本同步进[历史版本页](https://zjh1934.github.io/AnatomyForge/history.html)。沙盒只改源码，安装包在云端出。

## 功能

23 项铺开：男女双模型、十二系统分层、透明隐藏拆分、X 光、三轴剖面、即指即显、中英术语、结构详情、动作库、经络穴位、影像对照、康复、口腔孕产、题库考试、笔记收藏、视频课程、AI 定位、离线包、多语言。原产品要会员才看的内容，这里打开就能用。账号、订阅、支付、课程下单、社区这些运营环节从产品里拿掉，启动直接进主页。

只用功能与交互范式，模型与文案来自开源或自产，逐条署名在 [ATTRIBUTION.md](ATTRIBUTION.md)。

## 日志

- 运行事件落到按天分片的本地 Markdown，首页一键导出完整日志。
- 首次打开可填 GitHub 令牌，之后每 15 分钟自动把当天日志经 GitHub Contents API 送到仓库 `logs/` 目录，随时翻看、查问题、安排后续改动。
- 跳过也照常记本地日志；令牌存在系统加密存储里，日志正文只记运行事件与设备信息。
- 相关代码在 `logging/`，界面在 `app/`。

## 代码怎么来的

每动一块先联网读成熟实现，再接自己的适配层：

| 这块 | 借鉴 |
|---|---|
| 日志分片滚动 | `SmartMoveSystems/androidfilelogger` 的 LoggerConfig |
| 上传 | GitHub REST「创建或更新文件内容」端点的 PUT 写法 |
| 周期任务 | `WorkManager` 的 15 分钟 `PeriodicWorkRequest` |
| 令牌存储 | `androidx.security` 的 `EncryptedSharedPreferences` |
| 导出 md | `ACTION_CREATE_DOCUMENT` |
| 首启引导 | Compose 的 `rememberSaveable` + `OutlinedTextField` |
| 云端打包 | `setup-java`、`setup-gradle`、`softprops/action-gh-release` |

分层：`domain` 放纯 Kotlin 契约，`data` 放 Room 与离线资产，`render` 放 Filament 与 WebView 两套渲染，`logging` 管日志，15 个 `feature` 各管一块，`app` 装配。渲染统一走 `SceneContract`。

## 接手

每次开工读根目录 [项目记忆.md](项目记忆.md)，那一页讲完整个项目；每次交付前重写那一页。`aoci.code.txt` 是逐文件的认知索引，改完源码跑 `python3 tools/aoci_index.py --drift` 刷新。开发做法写在 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 下一步

让云端编出第一个 APK，再按 [docs/开发路线图.md](docs/开发路线图.md) 的 P0–P5 接上游：合规核对、模型映射、剖面与笔记、离线分包、动画题库、WebView 域、专科内容与 AI。

---

本产品用于医学教育，不构成诊疗建议。
