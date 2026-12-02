# 层见 · AnatomyForge

<p align="center"><img src="assets/brand/logo-512.png" width="140" alt="层见"><br><b>一层层看清楚人体</b></p>

开源代码缝出来的 Android 3D 解剖学习 App，对着 3DBody 的功能广度做，给人日常用。

| 项 | 值 |
|---|---|
| 软件名 | **层见**（英文 AnatomyForge） |
| 包名 | `com.anatomyforge.app` |
| 当前版本 | 0.2.0 |
| LOGO | 三层错位人体 + 剖切线，深蓝配青橙白，SVG 源在 `assets/brand/logo.svg` |
| 主页 | https://zjh1934.github.io/AnatomyForge/ |
| 历史版本 / APK | https://zjh1934.github.io/AnatomyForge/history.html |
| 仓库 | https://github.com/zjh1934/AnatomyForge |

## 下载

推一个 `v` 开头的标签，GitHub Actions 就装 JDK 与 Android SDK、编出 APK、发到 [Releases](https://github.com/zjh1934/AnatomyForge/releases)，并把版本同步进[历史版本页](https://zjh1934.github.io/AnatomyForge/history.html)。沙盒只改源码，安装包在云端出。

## 现在能用的

打开 App 走完首启引导，底部五个页签都能点：

- **图谱**：十二系统卡片，点进去是 96 个结构的列表，再点开是详情页——中英名称、FMA 编号、所属系统、部位、功能、临床联系。
- **3D**：在线 3D 人体查看器，能转、能点选结构、能切系统层、能按 FMA 检索。来自开源 human-atlas，联网即可用。
- **练习**：一次十道题，按结构词表自动出题，答完判分、看解析、直接跳到对应结构；答错的进错题本，答对一次自动移出。
- **收藏**：详情页点星星收藏，顺手写的笔记和收藏一起存本机，列表里能改能删。
- **我的**：填令牌开启日志自动上传、导出完整日志、清除令牌、看版本与署名。

顶层还有中英混搜，输中文名、英文名、FMA 编号、部位或系统名都能找到。内容用于医学教育，账号、订阅、支付、社区这些运营环节从产品里拿掉，启动直接进主页。

## 日志

- 运行事件落到按天分片的本地 Markdown，「我的」里一键导出完整日志。
- 首次打开可填 GitHub 令牌，之后每 15 分钟自动把当天日志经 GitHub Contents API 送到仓库 `logs/` 目录，随时翻看、查问题、安排后续改动。
- 跳过也照常记本地日志；令牌存在系统加密存储里，日志正文只记运行事件与设备信息。
- 云端编译出问题时，构建记录自动归档到 `logs/build/latest.md`。
- 相关代码在 `logging/`，界面在 `feature/settings/`。

## 代码怎么来的

每动一块先联网读成熟实现，再接自己的适配层：

| 这块 | 借鉴 |
|---|---|
| 五个页签与页面跳转 | Android Developers 的 NavigationBar + Scaffold、Navigation Compose 2.8 类型安全路由 |
| 界面状态 | Hilt 的 `@HiltViewModel` + `hiltViewModel()`，Room Flow 走 `collectAsStateWithLifecycle` |
| 本机的收藏、笔记、错题 | Room 官方 `@Entity` / `@Dao` / `@Upsert`，Hilt `@Provides` / `@Binds` 装配 |
| 3D 查看器 | ashemag/human-atlas 在线查看器，按官方「在 Compose 中封装 WebView」用 `AndroidView` 接入 |
| 日志分片滚动 | `SmartMoveSystems/androidfilelogger` 的 LoggerConfig |
| 上传与历史页写回 | GitHub REST「创建或更新文件内容」端点的 PUT 写法 |
| 周期任务 | `WorkManager` 的 15 分钟 `PeriodicWorkRequest` |
| 令牌存储 | `androidx.security` 的 `EncryptedSharedPreferences` |
| 导出 md | `ACTION_CREATE_DOCUMENT` |
| 云端打包 | `setup-java`、`setup-gradle`、`softprops/action-gh-release` |

分层：`domain` 放纯 Kotlin 契约，`data` 放词表加载与 Room，`render` 放 WebView 与 Filament 两套渲染边界，`logging` 管日志，六个 `feature` 放已经能用的页面，`app` 装配导航。渲染统一走 `SceneContract`。

## 接手

每次开工读根目录 [项目记忆.md](项目记忆.md)，那一页讲完整个项目；每次交付前重写那一页。`aoci.code.txt` 是逐文件的认知索引，改完源码跑 `python3 tools/aoci_index.py --drift` 刷新。开发做法写在 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 下一步

把上游 BodyParts3D 4.0 模型合进离线包，让 3D 页断网也能转；再按 [docs/开发路线图.md](docs/开发路线图.md) 接剖面、影像、经络、动画题库、专科与 AI。每推一步重写项目记忆。

---

本产品用于医学教育，不构成诊疗建议。
