# 层见 · AnatomyForge

<p align="center"><img src="assets/brand/logo-512.png" width="140" alt="层见"><br><b>一层层看清楚人体</b></p>

开源代码缝出来的 Android 3D 解剖学习 App，对着 3DBody 的功能广度做，给人日常用。

| 项 | 值 |
|---|---|
| 软件名 | **层见**（英文 AnatomyForge） |
| 包名 | `com.anatomyforge.app` |
| 当前版本 | 0.7.0 |
| LOGO | 三层错位人体 + 剖切线，深蓝配青橙白，SVG 源在 `assets/brand/logo.svg` |
| 主页 | https://zjh1934.github.io/AnatomyForge/ |
| 历史版本 / APK | https://zjh1934.github.io/AnatomyForge/history.html |
| 仓库 | https://github.com/zjh1934/AnatomyForge |

## 下载

推一个 `v` 开头的标签，GitHub Actions 就装 JDK 与 Android SDK、编出 APK、发到 [Releases](https://github.com/zjh1934/AnatomyForge/releases)，并把版本同步进[历史版本页](https://zjh1934.github.io/AnatomyForge/history.html)。沙盒只改源码，安装包在云端出。从 0.2.0 升级会完整保留收藏、笔记与错题，一路升到 0.7.0 数据都在。

## 现在能用的

打开 App 走完首启引导，底部六个页签都能点：

- **今天**：四张统计卡、每天换一个的结构卡、随堂十题与错题重练入口、十二个系统的「按系统练」、最近看过的条目、学习报告入口。数字全部来自本机学习流水。
- **图谱**：十二系统 96 个结构，点开看中英名称、FMA 编号、部位、功能与临床联系；网格底下还有一张「经络穴位」入口。
- **经络穴位**：124 个常用穴按 WHO 标准十四经分组，经脉名滚到顶上会停住；输穴名、国际代码、经脉名或部位即时筛选；点开看归经与定位，也能收藏写笔记。
- **3D**：顶部两个来源随时换。**在线全量**接 human-atlas，2234 个可点结构、十五个系统层、按 FMA 检索；**离线本机**把人体网格、Three.js、十四经连线与 124 个常用穴一起装进安装包，断网照样转、缩放、平移、切半透明、自动旋转、复位，还能一键收起穴位。点亮人体上的小点，底下就浮出中文穴名、代码、归经与教学定位，左右两侧同名穴一起亮。手机没网时自动落到离线那一档。
- **练习**：随堂十题、按系统练、错题重练三种模式。判分看解析，答错进错题本，答对自动移出，重练按题号还原原题。
- **收藏**：详情页点星星收藏，笔记和收藏一起存本机。
- **我的**：换机备份的导出与恢复、令牌、日志上传、导出完整日志、版本与署名。

从「今天」点进**学习报告**：最近 30 天热力格子、十二系统各看了几个的进度条、累计看过的条目与答过的题、连续学习天数。

从「我的」做**换机备份**：收藏、笔记、错题、学习记录打成一个 JSON，新手机选文件就恢复，按主键合并、流水去重。

顶层还有中英混搜，解剖结构与穴位一起搜。启动直接进今天页，六个页签随点随用。内容用于医学教育，不构成诊疗建议。

## 离线那一块怎么做的

离线页是 `assets/viewer/` 里一个自带脚本的 HTML：Three.js 0.133.1、`GLTFLoader`、`OrbitControls`、`human-base.glb`，加上上游 `acupoints3D` 的 `data.js` 与 `model-utils.js`，全部随 APK 分发，合起来 1.35 MB。

按 Android Developers「加载应用内的内容」的写法，用 `WebViewAssetLoader` 把整个 assets 映射成同源 HTTPS 站点，页面用 fetch 读本机词表和 glb，页面、脚本、模型、数据一个来源。上层四个操作用 `evaluateJavascript` 单向调页面里的小函数。

穴位这一步先联网把 `newearthmartin/acupoints3D` 整套源码拉下来读透：`AcuModel.prepare` 把 T 姿摆成解剖姿、把蒙皮网格烘焙成静态几何，`createSnapper` 用三角形重心半径预筛，把每个坐标吸到真实皮肤表面；`buildMeridians` 用 `CatmullRomCurve3` 加 `TubeGeometry` 画十四经连线，用隐形命中球配 `Raycaster` 做手机点选。本工程在这套成熟实现上接自己的适配层：自录词表 `ACU:LU1` 对齐上游 `LU-1`，只画 124 个常用穴，卡片显示中文名与教学定位，左右同名穴一起高亮，再补一个穴位显隐开关。

实测过：烘焙后人体从脚底 y=0 到头顶 y=1.829，与上游坐标注释吻合；抽了中府、合谷、足三里、睛明、水沟、关元六个穴，全部吸到皮肤表面，偏差 1.5 到 12.8 毫米。离线这档是教学用基础人体，器官级点选由在线全量查看器提供。

## 日志

- 运行事件落到按天分片的本地 Markdown，「我的」里一键导出完整日志。
- 首次打开可填 GitHub 令牌，之后每 15 分钟自动把当天日志经 GitHub Contents API 送到仓库 `logs/` 目录。
- 跳过也照常记本地日志；令牌存在系统加密存储里，日志正文只记运行事件与设备信息。
- 云端每次构建都把编译记录刷新到 `logs/build/latest.md`，成功留 80 行，失败留 300 行。

相关代码在 `logging/`，界面在 `feature/settings/`。

## 代码怎么来的

每动一块先联网读成熟实现，再接自己的适配层：

| 这块 | 借鉴 |
|---|---|
| 六个页签与页面跳转 | Android Developers 的 NavigationBar + Scaffold、Navigation Compose 2.8 类型安全路由 |
| 今天首页与学习报告 | Now in Android 的 ForYou 卡片流、TimeImprint 与 Compose-HeatMap 的格子思路、Canvas 自绘 |
| 换机备份 | Room-DB-Export-Import 的 CreateDocument / OpenDocument 写法，RideLogApp 的 JSON 合并恢复 |
| 经络穴位词表 | WHO《Standard Acupuncture Nomenclature》第二版的十四经代码、FHIR 中医穴位代码系统、Compose 官方 `stickyHeader` |
| 在线 3D | ashemag/human-atlas 演示站，按官方「在 Compose 中封装 WebView」用 `AndroidView` 接入 |
| 离线人体与穴位 | 官方「加载应用内的内容」的 `WebViewAssetLoader`，Three.js 官方 `GLTFLoader` / `OrbitControls` / `TubeGeometry` / `Raycaster`，Mesh2Motion 的 CC0 人体网格，`acupoints3D` 的 361 穴坐标、姿态烘焙与贴面算法 |
| 三种练习 | compose-quiz 的章节 / 收藏 / 每日练习三分法，AnkiDroid 的筛选牌组思路 |
| 本机数据 | Room 官方 `@Entity` / `@Dao` / `@Insert` / `@Upsert` / `Flow` 与 `Migration(1,2)`，Hilt `@Provides` / `@Binds` |
| 日志分片与上传 | `SmartMoveSystems/androidfilelogger`、GitHub Contents API 的 PUT 写法、`WorkManager`、`androidx.security` |
| 云端打包 | `setup-java`、`setup-gradle`、`softprops/action-gh-release` |

分层：`domain` 放纯 Kotlin 契约，`data` 放两份只读词表、Room 与备份格式，`render` 放 WebView 两个来源与 Filament 渲染边界，`logging` 管日志，六个 `feature` 放已经能用的页面，`app` 装配导航。解剖结构与穴位共用一张 Structure 表和同一个仓库，收藏、笔记、学习流水零改动就一起覆盖。渲染统一走 `SceneContract`。全部第三方资产登记在 [ATTRIBUTION.md](ATTRIBUTION.md)。

## 接手

每次开工读根目录 [项目记忆.md](项目记忆.md)，那一页讲完整个项目；每次交付前重写那一页。`aoci.code.txt` 是逐文件的认知索引，改完源码跑 `python3 tools/aoci_index.py --fingerprint` 与 `--drift` 刷新。开发做法写在 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 下一步

把离线全量解剖网格按系统分包合进来，让 2234 个结构断网也能点；接着做剖面、影像对照、动画题库、专科与 AI。每推一步重写项目记忆。

---

本产品用于医学教育，不构成诊疗建议。
