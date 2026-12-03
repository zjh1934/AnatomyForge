# 层见 · AnatomyForge

<p align="center"><img src="assets/brand/logo-512.png" width="140" alt="层见"><br><b>一层层看清楚人体</b></p>

开源代码缝出来的 Android 3D 解剖学习 App，对着 3DBody 的功能广度做，给人日常用。

| 项 | 值 |
|---|---|
| 软件名 | **层见**（英文 AnatomyForge） |
| 包名 | `com.anatomyforge.app` |
| 当前版本 | 0.9.3 |
| LOGO | 三层错位人体 + 剖切线，深蓝配青橙白，SVG 源在 `assets/brand/logo.svg` |
| 主页 | https://zjh1934.github.io/AnatomyForge/ |
| 历史版本 / APK | https://zjh1934.github.io/AnatomyForge/history.html |
| 仓库 | https://github.com/zjh1934/AnatomyForge |

## 下载与升级

推一个 `v` 开头的标签，GitHub Actions 就装 JDK 与 Android SDK、编出 APK、核对签名指纹、发到 [Releases](https://github.com/zjh1934/AnatomyForge/releases)，并把版本同步进[历史版本页](https://zjh1934.github.io/AnatomyForge/history.html)。沙盒只改源码，安装包在云端出。

0.9.0 起每个包都用 `signing/debug.keystore` 这一张证书签名，云端出包时 `apksigner verify --print-certs` 会跟 `signing/certificate.sha256` 对一次，指纹一致才发版。以后下载新版直接点覆盖安装，收藏、笔记、错题都留着。手上装的是 0.8.0 的话，这一版先卸一次旧版：老包是临时 runner 生成的证书，私钥随机器走了。升级前在「我的」里导出一次备份，装好再恢复，数据照样完整。

0.8.0 把 33 MB 几何数据装进安装包，APK 约 51 MB；0.9.1 让六个页签都带文字、日志记页面轨迹；0.9.2 把品牌配色、上传分级与崩溃记录补齐；0.9.3 添了第四档三轴剖面，复用同一份几何，体积基本一样。

## 现在能用的

打开 App 走完首启引导，底部六个页签都能点：

- **今天**：四张统计卡、每天换一个的结构卡、随堂十题与错题重练入口、十二个系统的「按系统练」、最近看过的条目、学习报告入口。数字全部来自本机学习流水。
- **图谱**：十二系统 96 个结构，点开看中英名称、FMA 编号、部位、功能与临床联系；网格底下还有一张「经络穴位」入口。
- **经络穴位**：124 个常用穴按 WHO 标准十四经分组，经脉名滚到顶上会停住；输穴名、国际代码、经脉名或部位即时筛选；点开看归经与定位，也能收藏写笔记。
- **3D**：顶上三档随点随换。**在线全量**接 human-atlas 演示站；**离线全量**把 2234 个可点结构、十五个系统层、3432 个可搜术语、搜索、隔离、爆炸滑杆与视角按钮全装进安装包，界面已是中文，断网照样点结构、切系统、把人体拆开看；**离线穴位**把 CC0 人体、十四经连线与 124 个常用穴装在包里，点穴出中文名、代码、归经与定位，左右同名穴一起亮，一键收起穴位。手机没网自动落到离线全量那一档。
- **练习**：随堂十题、按系统练、错题重练三种模式。判分看解析，答错进错题本，答对自动移出，重练按题号还原原题。
- **收藏**：详情页点星星收藏，笔记和收藏一起存本机。
- **我的**：换机备份的导出与恢复、令牌、日志上传、导出完整日志、版本与署名。

从「今天」点进**学习报告**：最近 30 天热力格子、十二系统各看了几个的进度条、累计看过的条目与答过的题、连续学习天数。

从「我的」做**换机备份**：收藏、笔记、错题、学习记录打成一个 JSON，新手机选文件就恢复，按主键合并、流水去重。

顶层还有中英混搜，解剖结构与穴位一起搜。启动直接进今天页，六个页签随点随用。内容用于医学教育，不构成诊疗建议。

## 断网也能点 2234 个结构，怎么做到的

先联网把 ashemag/human-atlas 整套源码读透：Vite 静态站，按站点根路径发布，页面在 `/index.html`，脚本样式在 `/assets/`，索引与十五个 gzip 几何分片在 `/models/`。按 Vite 官方文档用 `npm run build` 出 `dist/`，再用仓库里那条云端流水线把产物铺进 `app/src/main/assets/` 根目录。

Android 侧按 Android Developers「加载应用内的内容」的写法，用 `WebViewAssetLoader` 把整个 assets 映射成同源 HTTPS 站点：`/index.html` 回到页面，`/assets/xxx.js` 回到脚本，`/models/atlas.json` 与 `/models/body-*.bin.gz` 回到几何分片，路径天然对齐。页面里 `DecompressionStream('gzip')` 把分片解压还原，Android System WebView 从 Chrome 80 起就支持。安装包只带 33 MB 的 `.gz`。

流水线在 `.github/workflows/atlas-assets.yml`，手动触发一次就走完 setup-node 22、取上游源码、`tools/localize_atlas.py` 翻界面、`npm ci`、`npm run build`、`tools/install_atlas_assets.py` 铺资产、把产物写回仓库。上游的 `public/ATTRIBUTION.md` 随包分发，BodyParts3D 4.0 的 CC BY 4.0 署名、来源链接与改动说明都在里面。

## 品牌配色与界面反馈

`AnatomyForgeTheme.kt` 按官方 `lightColorScheme` 一次配齐整套语义色：深蓝 `#0F2742` 作主色，青 `#0B8C84` 作次要色，橙 `#B75D1F` 留给出错与提示，浅蓝浅青作卡片底色。功能界面继续读 `MaterialTheme.colorScheme`，页面里不写死色值；3D 页自带的深蓝画布和主题连成一片。

按源码画出十六张带壳界面图请研究员看图之后，几处反馈也跟着落地：在线全量档断网时给一条橙色提示并指路离线全量；三档说明开头分别点明「需联网」「装包自带」「穴位专用」；收藏空态多一个「逛逛图谱」按钮，搜索空态点明快捷词可点，报告全零时给一句下一步；练习答完立刻写一句对错并展开解析，详情小标题用主色拉开层级；关于卡片版本改从系统 `PackageInfo.versionName` 读，出新版不用手抄。

## 模型显示不出来，这轮怎么修的

真机反馈「线上的模型还是本地的模型都显示不出来」。先在桌面 Chromium 里把三套本机页都跑一遍：canvas 有内容、WebGL 可用、控制台零错误，说明页面和资产本身没问题，问题在在线站可达性与 WebView 侧。查出来三处：

1. **在线演示站返回 403**（`Request denied / No policy rule matched the request`），真机连不上，在线档一进去就是白的。
2. **安装包里只有 15 个 `.bin.gz`，没有裸 `.bin`**。上游页面在 `DecompressionStream` 不可用时，会回退去请求 `chunk.url` 也就是 `/models/body-0.bin`，`WebViewAssetLoader` 找不到这个文件就放行成一次真联网请求，结果 404，几何分片装不进来 —— 这是本地模型白屏的确凿根因。
3. **Compose 的 `AndroidView` 里 WebView 没显式给 `MATCH_PARENT` 布局尺寸**，部分机型量出 0 高，页面加载完也是一片空白。

对应改法：

- `AnatomyWebView.shouldInterceptRequest` 把 `/models/*.bin` 和 `/models/*.bin.gz` 两条路径都映射到同一份 gzip，用 `GZIPInputStream` 解开后以 `application/octet-stream` 返回。页面拿到的始终是解压后的字节，`atlas.json` 里的 `bytes` 校验天然通过，跟 WebView 支不支持 `DecompressionStream`、服务器带不带 `Content-Encoding` 全无关。
- 3D 页默认落到**离线全量**（装包里那份永远能开）。在线档主帧遇到 4xx、网络错误或证书问题，自动切回离线全量并给一条橙色说明，用户不用手动找开关。
- WebView 显式设 `layoutParams = MATCH_PARENT`，Manifest 写明 `hardwareAccelerated="true"`，补全 `domStorage` / `database` / `loadsImagesAutomatically` 等设置。
- 按 Android Developers「拦截 JavaScript 控制台消息」接 `onConsoleMessage`，再把 `onPageStarted` / `onPageFinished` / `onReceivedError` / `onReceivedHttpError` 全部写进运行日志。页面装载完成后注入一段渲染探针，隔几秒回看画布，把 `canvas / gl / 宽高 / 状态文字` 经 `__diag` 回传日志 —— 以后真机上看不到模型，翻日志就知道卡在哪一步。
- 自写的两套页面在 `WebGLRenderer` 创建失败时显示中文错误条并回报日志，不再默默白屏。

验证：`tools/check_gzip_bridge.py` 把 `DecompressionStream` 置空、模拟 Android 侧解压，三套页面全部零 404、canvas 有内容；`tools/check_all_viewers.py` 在同一台 Chromium 里逐页实测，三页控制台零错误。装上新包后，日志里应能看到 `网页 · 离线全量 · render-ready · canvas=true gl=true …` 与 `ready · 2234 个结构 · 15 个分片` 这样的行。

## 三轴剖面怎么切的

3D 页第四档「三轴剖面」复用装包里同一份 2234 结构几何：`viewer/section.js` 把十五个 gzip 分片按 `atlas.json` 的字节偏移读出来，按系统配解剖色合并成一整块几何；三个 `THREE.Plane` 常挂材质，横断面从上往下、矢状面从右往左、冠状面从前往后，滑杆推回 0 就把该平面的 `constant` 推远收起，只改数值不重编着色器。

切口按 Three.js 官方 `webgl_clipping_stencil` 补成实心断面：每个切面一组背面递增、正面递减的模板网格，再用 `NotEqualStencilFunc` 在切面位置渲染暖橙封盖平面，渲染完清一次模板；封盖用其余切面裁剪，三面同切也对齐。横断面是水平面，「俯视」一键把相机转到上方并拉近，「侧视」看矢状面，「透视」让皮肤半透露出内部器官。点断面上的结构，用 `faceIndex` 反查到具体结构，按 `conceptId` 对齐中文词表，卡片给中文名与系统，三维里用橙色包围盒同步框出位置。

静止时跳过整帧渲染，模板那几遍几何不白跑。`tools/check_section_view.py` 用 Chromium 起本地服务实测：十五个分片全命中、2234 结构装好、切面百分比与俯视断面都对、控制台零错误。

## 中文界面怎么接的

按 Vite 构建期静态替换的成熟做法，自己手写一份逐条对账的文案字典：`tools/localize_atlas.py` 把上游 `app/page.tsx`、`app/anatomy.ts`、`app/scene.tsx`、`app/model-download.ts` 与 `web/index.html` 里的 117 处界面文案换成中文，十五个系统名、系统说明、九个常见结构说明、搜索面板、详情面板、关于面板、加载与报错提示都覆盖，上游哪句改了脚本会当场报出来。结构名与 FMA 编号保留解剖学标准英文术语，检索与在线全量同一套叫法。产物是原生中文页面，React 怎么重渲染都不会把中文冲掉。实测过：本地静态服务器加无头浏览器跑一遍，十五个 gzip 分片全部命中，页面渲染出完整人体、`2,229 个结构可见`、十五个中文系统开关、`展开人体` 滑杆、中文搜索框与「来源与署名」，控制台没有加载错误。

## 离线那一块还有穴位

`assets/viewer/` 是另一套自带脚本的 HTML：Three.js 0.133.1、`GLTFLoader`、`OrbitControls`、`human-base.glb`，加上上游 `acupoints3D` 的 `data.js` 与 `model-utils.js`，合起来 1.4 MB，同样走根路径同源映射。姿态工具把 T 姿摆成解剖姿、把蒙皮网格烘焙成静态几何，再用三角形重心半径预筛把每个坐标吸到皮肤表面；十四经连线用曲线加管道几何画出来，手机点选用隐形命中球配射线投射。自录词表 `ACU:LU1` 对齐上游 `LU-1`，只画 124 个常用穴，卡片出中文名与教学定位，左右同名穴一起高亮。抽六个穴实测过，贴面偏差 1.5 到 12.8 毫米。

## 日志

- 运行事件落到按天分片的本地 Markdown，「我的」里一键导出完整日志。
- 每次进入页面按官方 `NavController` 的集中监听记一行路由名，日志里能还原「今天 → 图谱 → 详情」这样的路径；只写路由名，不写搜索词与结构编号。
- 上传失败按 HTTP 码分级：记下 `code`、WorkManager 重试次数、网络类型（`WIFI` / `移动网络`），401 与 403 直接判令牌失效并提示去「我的」换一个；成功记字节数。错误正文先抹掉 `ghp_` 开头的令牌与请求头再落盘。
- 全局未捕获异常先记一行「崩溃 · 最后页面＝某某」，再原样交还系统处理器；最后页面由导航监听同步更新。
- 首次打开可填 GitHub 令牌，之后每 15 分钟自动把当天日志经 GitHub Contents API 送到仓库 `logs/app/` 目录。跳过也照常记本地日志；令牌存在系统加密存储里，日志正文只记运行事件与设备信息。
- 端上日志头部写「来源：APP · 层见客户端」，云端构建记录首行写 `source=CI`，两者分处 `logs/app/` 与 `logs/build/`，翻目录一眼分清；构建记录成功留 80 行，失败留 300 行。

相关代码在 `logging/`，界面在 `feature/settings/`。

## 代码怎么来的

每动一块先联网读成熟实现，再接自己的适配层：

| 这块 | 借鉴 |
|---|---|
| 六个页签与页面跳转 | Android Developers 的 NavigationBar + Scaffold、Navigation Compose 2.8 类型安全路由，`NavigationBarItem` 官方默认让六项都带文字标签 |
| 页面轨迹日志 | Android Developers `NavController` 的 `addOnDestinationChangedListener` 集中监听与 `removeOnDestinationChangedListener` 注销，配 `DisposableEffect` |
| 品牌主题 | Android Developers `MaterialTheme` + `lightColorScheme` 语义色写法，功能界面只读 `MaterialTheme.colorScheme` |
| 崩溃与上传分级 | `Thread.setDefaultUncaughtExceptionHandler` 先留原处理器再交还，WorkManager `WorkerParameters.getRunAttemptCount`，`PackageInfo.versionName` 读版本 |
| 界面评审图 | `tools/draw_review_screens.py` 用 PIL 按源码画带壳示意图，改了界面就重画 |
| 三轴剖面与实心封盖 | Three.js 官方 `webgl_clipping_stencil`（模板缓冲）与 `webgl_clipping`（`Plane` + `localClippingEnabled`），几何复用 human-atlas 的分片字节布局，功能口径参考 3DBody 公开断层资料 |
| 剖面页浏览器实测 | `tools/check_section_view.py` 起本地静态服务，Playwright 驱动系统 Chromium 等分片装完、拖切面、切俯视 |
| 模型显示的 WebView 修复 | Android Developers「在 Compose 中封装 WebView」「加载应用内的内容」「拦截 JavaScript 控制台消息」；`GZIPInputStream` 在 Android 侧解开几何分片，`.bin` 与 `.bin.gz` 双路径兜底 |
| 三套页面与 gzip 桥自检 | `tools/check_all_viewers.py`、`tools/check_gzip_bridge.py`，Playwright 驱动系统 Chromium |
| 今天首页与学习报告 | Now in Android 的 ForYou 卡片流、TimeImprint 与 Compose-HeatMap 的格子思路、Canvas 自绘 |
| 换机备份 | Room-DB-Export-Import 的 CreateDocument / OpenDocument 写法，RideLogApp 的 JSON 合并恢复 |
| 经络穴位词表 | WHO《Standard Acupuncture Nomenclature》第二版的十四经代码、FHIR 中医穴位代码系统、Compose 官方 `stickyHeader` |
| 三档 3D | ashemag/human-atlas 静态站，官方「在 Compose 中封装 WebView」用 `AndroidView` 接入，官方「加载应用内的内容」的 `WebViewAssetLoader` 根路径映射 |
| 全量几何刷新与汉化 | actions/setup-node 与 Vite 官方 `npm run build`，构建期静态文案替换的成熟做法，`tools/install_atlas_assets.py` 把产物铺进 assets |
| 固定签名 | Android 签名文档与社区「提交固定 debug keystore」的做法，Gradle `signingConfigs` 指向同一张证书，CI 用 `apksigner verify --print-certs` 比对指纹 |
| 离线人体与穴位 | Three.js 官方 `GLTFLoader` / `OrbitControls` / `TubeGeometry` / `Raycaster`，Mesh2Motion 的 CC0 人体网格，`acupoints3D` 的 361 穴坐标、姿态烘焙与贴面算法 |
| 三种练习 | compose-quiz 的章节 / 收藏 / 每日练习三分法，AnkiDroid 的筛选牌组思路 |
| 本机数据 | Room 官方 `@Entity` / `@Dao` / `@Insert` / `@Upsert` / `Flow` 与 `Migration(1,2)`，Hilt `@Provides` / `@Binds` |
| 日志分片与上传 | `SmartMoveSystems/androidfilelogger`、GitHub Contents API 的 PUT 写法、`WorkManager`、`androidx.security` |
| 云端打包 | `setup-java`、`setup-gradle`、`softprops/action-gh-release` |

分层：`domain` 放纯 Kotlin 契约，`data` 放两份只读词表、Room 与备份格式，`render` 放 WebView 三档来源与 Filament 渲染边界，`logging` 管日志，六个 `feature` 放已经能用的页面，`app` 装配导航。解剖结构与穴位共用一张 Structure 表和同一个仓库，收藏、笔记、学习流水零改动就一起覆盖。渲染统一走 `SceneContract`。全部第三方资产登记在 [ATTRIBUTION.md](ATTRIBUTION.md)。

## 接手

每次开工读根目录 [项目记忆.md](项目记忆.md)，那一页讲完整个项目；每次交付前重写那一页。`aoci.code.txt` 是逐文件的认知索引，改完源码跑 `python3 tools/aoci_index.py --fingerprint` 与 `--drift` 刷新。开发做法写在 [CONTRIBUTING.md](CONTRIBUTING.md)。`python3 tools/draw_review_screens.py /data/workspace/层见界面评审` 按当前源码重画一套带手机外壳的界面示意图，改了界面就重画一次，给评审看图用。

## 下一步

做三轴剖面与模板封盖，接着影像对照、动画动作库、专科内容与 AI 定位。每推一步重写项目记忆。

---

本产品用于医学教育，不构成诊疗建议。
