# 层见 · AnatomyForge

<p align="center"><img src="assets/brand/logo-512.png" width="140" alt="层见"><br><b>一层层看清楚人体</b></p>

开源代码缝出来的 Android 3D 解剖学习 App，对着 3DBody 的功能广度做，给人日常用。

| 项 | 值 |
|---|---|
| 软件名 | **层见**（英文 AnatomyForge） |
| 包名 | `com.anatomyforge.app` |
| 当前版本 | 0.9.6 |
| LOGO | 四片轴测切片逐层掀开，顶面近白、侧厚青、最底一片橙，深蓝作底与层缝；主体锁在自适应图标 66dp 安全区，SVG 源在 `assets/brand/logo.svg`，全套资产由 `tools/gen_brand.py` 生成 |
| UI 规范 | `DesignTokens.kt` 一处定义 8pt 栅格、48dp 触控、56dp 行高、34→11sp 字阶与 10/14/16/50 四档圆角；明暗双套语义色跟随系统，字阶与形状走主题，页面只读 `MaterialTheme`；网页侧 `design-tokens.css` 同套数值，字号用 rem、触控 44px、玻璃只给画布浮层。数值来自 `dickwu/apple-design-skill` 的 HIG 落地参数 |
| 主页 | https://zjh1934.github.io/AnatomyForge/ |
| 历史版本 / APK | https://zjh1934.github.io/AnatomyForge/history.html |
| 仓库 | https://github.com/zjh1934/AnatomyForge |

## 下载与升级

推一个 `v` 开头的标签，GitHub Actions 就装 JDK 与 Android SDK、编出 APK、核对签名指纹、发到 [Releases](https://github.com/zjh1934/AnatomyForge/releases)，并把版本同步进[历史版本页](https://zjh1934.github.io/AnatomyForge/history.html)。沙盒只改源码，安装包在云端出。

0.9.0 起每个包都用 `signing/debug.keystore` 这一张证书签名，云端出包时 `apksigner verify --print-certs` 会跟 `signing/certificate.sha256` 对一次，指纹一致才发版。下载新版直接点覆盖安装，收藏、笔记、错题都留着。

0.8.0 把几何数据装进安装包；0.9.1 让六个页签都带文字、日志记页面轨迹；0.9.2 补齐品牌配色与上传分级；0.9.3 添了第四档三轴剖面；0.9.4 把几何分片在构建期解成裸文件、重排了 3D 页的视觉层级；0.9.5 补齐默认骨骼锚、右侧圆钮与 AI 球壳、画布三段底色、单滑块切面与 30/60fps 自动；0.9.6 装上第五档影像对照，96 层公开教学 CT 随包自带，滑到哪层剖面切到哪层。0.9.4 的 APK 比前一版大一圈，换来的是模型一定装得出来。

## 现在能用的

打开 App 走完首启引导，底部六个页签都能点：

- **今天**：四张统计卡、每天换一个的结构卡、随堂十题与错题重练入口、十二个系统的「按系统练」、最近看过的条目、学习报告入口。数字全部来自本机学习流水。
- **图谱**：十二系统 96 个结构，点开看中英名称、FMA 编号、部位、功能与临床联系；网格底下还有一张「经络穴位」入口。
- **经络穴位**：124 个常用穴按 WHO 标准十四经分组，经脉名滚到顶上会停住；输穴名、国际代码、经脉名或部位即时筛选；点开看归经与定位，也能收藏写笔记。
- **3D**：顶上五档等宽分段随点随换。**在线**接 human-atlas 演示站；**全量**把 2234 个可点结构、十五个系统层、搜索、隔离、爆炸滑杆装进安装包，界面已是中文，断网照样点；**穴位**把 CC0 人体、十四经连线与 124 个常用穴装在包里；**剖面**复用同一份几何，横矢冠三根切面切出实心断面；**影像**装了 NLM 公开教学 CT 的 96 层横断面，窗位、切层与十字线都在页内，点「对照 3D」就把剖面切到同一高度。一进来先落在装包里的全量，在线站连不上自动切回来。
- **练习**：随堂十题、按系统练、错题重练三种模式。判分看解析，答错进错题本，答对自动移出，重练按题号还原原题。
- **收藏**：详情页点星星收藏，笔记和收藏一起存本机。
- **我的**：换机备份的导出与恢复、导出诊断日志、三级页主动上传入口、版本与署名。

从「今天」点进**学习报告**：最近 30 天热力格子、十二系统各看了几个的进度条、累计看过的条目与答过的题、连续学习天数。从「我的」做**换机备份**：收藏、笔记、错题、学习记录打成一个 JSON，新手机选文件就恢复，按主键合并、流水去重。顶层还有中英混搜，解剖结构与穴位一起搜。启动直接进今天页，六个页签随点随用。内容用于医学教育，不构成诊疗建议。

## 3D 页怎么摆的

0.9.4 把三张真机截图和两位研究员的意见摊开看过，重排成商用解剖 App 的三段式：顶部一行等宽分段导航、中间恒定尺寸的沉浸视口、工具收在视口下缘一条半透明窄带。视口净高约占屏幕七成，报错时模型也不会跟着缩一圈。0.9.5 在这套壳上补了圆钮列、AI 球、骨骼锚与画布控制；0.9.6 把分段从四档扩成五档，新档沿用同一套沉浸视口与浮层，视口矩形还是不动。

- 五档改等宽分段，末项不再被屏幕边缘裁掉；档位说明压成一行小字。
- 同一时刻全页只有一处承载状态：加载中一条胶囊，成功两秒淡出，失败只出一张卡，写「模型没加载出来」，给「重新加载」和「用离线穴位」两个出路，不出现英文异常名。
- 画布内文字统一走半透明胶囊背板，手势提示四秒淡出；网页里的角标、署名、重复的切片百分比全部收走，署名在「我的」里查。
- 三轴剖面改成「横断 | 矢状 | 冠状」文字标签加一根滑杆，三轴数值都留着、切轴不丢位置；视角收进「视角」面板，都是点开才浮出来；工具带只留四个胶囊。
- 选中的结构详情贴视口下缘，不居中弹窗，按住就能边看边读。
- 顶部胶囊带「不再提醒」，首次进 3D 的技巧卡教「双击任意结构，即可将它设为旋转中心」并带 ✕，两者点过就记住；网页里双击真的把 `controls.target` 挪到射线首命中点，浏览器自检会前后比对一次。
- 工具带选中态改成实色填充加反色文字；六 tab 与画布之间改半透明软过渡。档位说明从流式行收进画布，提示与说明同屏只留一条，视口矩形报错时也不动。
- 0.9.5 右侧四枚圆钮：复位、自转、全屏、底色。全屏一键收走 3D 页自己的 HUD；右下 56dp 橙色 AI 球常驻，点开画布面板时暂时收起避免遮挡。真机是六枚无字钮，六 tab 体系下减到这个数才不挤。
- 离线全量档进页默认落在骨骼锚：WebView 装载完成后注入一层控制桥，等 React 把系统按钮挂出来，先「全部隐藏」再只看骨骼；工具带给「骨骼 / +肌肉 / +血管 / 全部」的递增加法。上游页面源码一行不动。注入脚本的语义在浏览器里验过：14 个系统收敛到 1 个，+肌肉 回到 2 个，全部回到 15 个。
- 画布三段底色（中性墨 `#212121` / 灰 `#4A4A4A` / 纸 `#F2F0EB`）与「自动 / 30 / 60」帧率，落在剖面与穴位两档；纸底时 HUD 文字跟着反色。在线与全量档沿用上游底色，面板里如实说明。`tools/check_canvas_controls.py` 逐档读 `getState()` 核对。

### 十张 3DBody 真机图把推断校准了一次

第一版按官方帮助文档与机构手册落地，研究员当时明确写了「未能取得可逐帧核验的官方真机截图原图」，3DBody 章节全部标 C/D 级。后来拿到用户在真机上截的十张原图，第三份报告拿像素剖面重测，直接推翻两条：右侧不是常驻竖排系统列表占 18–22% 屏宽，而是一列无文字圆钮、本体约占 8%，模型按全宽居中；3D 视口页也没有底部 tab，上一版把首页五宫格误安到了这里。画布实测净高 **73.1%**，上轮两份报告一个写 60–65%、一个写 70–75%，真机仲裁后统一按 ≥72% 验收。截图里的红色圆点是系统触摸可视化，橙色 AI 球是 App 控件，都单独辨认过。

结构差异也认了：3DBody 是「首页宫格 → 部位十二宫格 → 独立全屏视口」的模态推进，层见是「底部六 tab + 3D 一档」。它的左侧 76px 竖排工具条搬过来会三面围合、把模型挤左偏，所以只取可关闭引导、默认骨骼锚、选中态三通道与一键全屏；0.9.5 把右侧圆钮落成四枚（复位 / 自转 / 全屏 / 底色），比研究员建议的三枚多一枚，是因为底色三切得有入口，仍远少于真机的六钮。双侧竖排留着不搬。三家都没有用底部抽屉盖住模型——腹、盆、膝正好在下半屏，这条照着做了。

## 模型显示不出来，怎么修好的

0.9.3 装上后真机反馈「线上和本地模型都显示不出来」。先在浏览器里把三套本机页逐页跑通，确认页面和几何资产本身完好；查出三处：上游在线站返回 403；安装包只存 15 个 `.bin.gz`，页面在 WebView 缺 `DecompressionStream` 时回退请求裸 `.bin`，几何分片因此缺位；Compose 里 WebView 没显式给足布局尺寸。

0.9.4 换了个更笨也更稳的做法，把中间那层运行时解压整个拆掉：

- `tools/install_atlas_binaries.py` 在构建期把 15 个 `.gz` 解成裸 `.bin`，改写 `atlas.json` 让 `chunks` 只指向 `.bin`，`.gz` 随即移走。页面 `fetch` 到的就是 assets 里的静态字节，由官方 `WebViewAssetLoader.AssetsPathHandler` 原生分发，跟 WebView 版本、`Content-Encoding`、`DecompressionStream` 全无关。
- 上游资产流水线 `.github/workflows/atlas-assets.yml` 在铺完产物后接着跑这一步，每次刷新幂等。
- WebView 显式设 `layoutParams = MATCH_PARENT`，Manifest 写明 `hardwareAccelerated="true"`，补全 `domStorage` / `database` / `loadsImagesAutomatically`。
- 3D 页默认落离线全量；在线档主帧遇 4xx、网络错误或证书问题自动切回并给一条三秒胶囊。
- 按 Android Developers「拦截 JavaScript 控制台消息」接 `onConsoleMessage`，把 `onPageStarted` / `onPageFinished` / `onReceivedError` / `onReceivedHttpError` 全写进运行日志；装载完成后注入渲染探针，回传 `canvas / gl / 宽高 / 状态文字`。控制台出现 fetch 或模型相关的错误，界面层那张卡就给出路。
- 自写的两套页面在 `WebGLRenderer` 创建失败时显示中文提示并回报日志。

验证：`tools/check_all_viewers.py` 把 `DecompressionStream` 置空模拟旧 WebView，三套页面零 404、canvas 有内容、控制台零错误；`tools/check_section_view.py` 实测十五个分片全命中、切面百分比与俯视断面都对；`tools/check_imaging.py` 逐层比对 96 层世界高度与剖面公式，影像页断网零外部请求。装上新包后，日志里应能看到 `网页 · 离线全量 · render-ready · canvas=true gl=true …` 与 `ready · 2234 个结构 · 15 个分片` 这样的行。

## 断网也能点 2234 个结构

先联网把 ashemag/human-atlas 整套源码读透：Vite 静态站，按站点根路径发布，页面在 `/index.html`，脚本样式在 `/assets/`，索引与十五个几何分片在 `/models/`。按 Vite 官方文档用 `npm run build` 出 `dist/`，再用仓库里那条云端流水线把产物铺进 `app/src/main/assets/` 根目录。

Android 侧按 Android Developers「加载应用内的内容」的写法，用 `WebViewAssetLoader` 把整个 assets 映射成同源 HTTPS 站点：`/index.html` 回到页面，`/assets/xxx.js` 回到脚本，`/models/atlas.json` 与 `/models/body-*.bin` 回到几何分片，路径天然对齐。安装包带 56.8 MB 裸分片，aapt 会再压一层。上游的 `public/ATTRIBUTION.md` 随包分发，BodyParts3D 4.0 的 CC BY 4.0 署名、来源链接与改动说明都在里面。

流水线手动触发一次就走完 setup-node 22、取上游源码、`tools/localize_atlas.py` 翻界面、`npm ci`、`npm run build`、`tools/install_atlas_assets.py` 铺资产、`tools/install_atlas_binaries.py` 解成裸分片、把产物写回仓库。

## 三轴剖面怎么切的

3D 页第四档复用装包里同一份 2234 结构几何：`viewer/section.js` 把十五个裸分片按 `atlas.json` 的字节偏移读出来，按系统配解剖色合并成一整块几何；三个 `THREE.Plane` 常挂材质，横断面从上往下、矢状面从右往左、冠状面从前往后，滑杆推回 0 就把该平面的 `constant` 推远收起，只改数值不重编着色器。

切口按 Three.js 官方 `webgl_clipping_stencil` 补成实心断面：每个切面一组背面递增、正面递减的模板网格，再用 `NotEqualStencilFunc` 在切面位置渲染暖橙封盖平面，渲染完清一次模板；封盖用其余切面裁剪，三面同切也对齐。「俯视」一键把相机转到上方并拉近，「侧视」看矢状面，「透视」让皮肤半透露出内部器官。点断面上的结构，用 `faceIndex` 反查到具体结构，按 `conceptId` 对齐中文词表，卡片给中文名与系统，三维里用橙色包围盒同步框出位置。静止时跳过整帧渲染，模板那几遍几何不白跑。

## 中文界面怎么接的

按 Vite 构建期静态替换的成熟做法，自己手写一份逐条对账的文案字典：`tools/localize_atlas.py` 把上游五个文件里的 117 处界面文案换成中文，十五个系统名、系统说明、九个常见结构说明、搜索面板、详情面板、关于面板、加载与报错提示都覆盖，上游哪句改了脚本会当场报出来。结构名与 FMA 编号保留解剖学标准英文术语，检索与在线全量同一套叫法。产物是原生中文页面，React 怎么重渲染都不会把中文冲掉。

## 离线那一块还有穴位

`assets/viewer/` 是另一套自带脚本的 HTML：Three.js 0.133.1、`GLTFLoader`、`OrbitControls`、`human-base.glb`，加上上游 `acupoints3D` 的 `data.js` 与 `model-utils.js`，合起来 1.4 MB，同样走根路径同源映射。姿态工具把 T 姿摆成解剖姿、把蒙皮网格烘焙成静态几何，再用三角形重心半径预筛把每个坐标吸到皮肤表面；十四经连线用曲线加管道几何画出来，手机点选用隐形命中球配射线投射。自录词表 `ACU:LU1` 对齐上游 `LU-1`，只画 124 个常用穴，卡片出中文名与教学定位，左右同名穴一起高亮。抽六个穴实测过，贴面偏差 1.5 到 12.8 毫米。

## 日志

日志记的是运行时现场：哪一档、哪一步、出了什么事，翻一遍就能还原一次故障、定位 bug。`sid` 是冷启会话号，`vid` 每进一次 3D 视口或重建一次 WebView 自增，同一对号码把开视口、装载、渲染、翻层、切面、报错串成一次；每行 `ver=` 只作包归属标签，日志正文不写版本变化。

- 运行事件落到按天分片的本机纯文本 `.log`，只留最近 24 小时；「我的」里一键导出诊断日志。
- 每次进入页面按官方 `NavController` 的集中监听记一行路由名，日志里能还原「今天 → 图谱 → 详情」这样的路径；只写路由名，不写搜索词与结构编号。
- 事件行只记枚举、数值、档位、域名与当时的网络；版本只作归属标签。收藏笔记、搜索词、说名字定位的输入、断面书签留言和用户目录路径一律不进日志。
- `net` 每行实时读，不存进页快照；`trail=` 把最近 12 条事件码压进崩溃行。渲染探针只回传 `canvas / gl / 宽高` 数值，网页正文不进日志，避免中文整句被脱敏规则整行丢掉、最该看的报错反而消失。
- 全局未捕获异常先记一行「崩溃 · 最后页面＝某某」，再原样交还系统处理器；开机回读上次进程退出原因码。
- 只有用户在三级页「我的 → 关于层见 → 上传诊断日志」亲手点上传，脱敏后的日志才经 GitHub Contents API 写进本人私有仓 `diagnostic-vault` 的 `anatomyforge/` 目录。同一页可写一句留言，从系统 Photo Picker 选图——App 不拦张数，上限交给系统的 `MediaStore.getPickImagesMaxLimit()`（自定义超大数会被官方 contract 直接判非法并闪退，0.9.11 已修）；一排一张图：左边缩略图、右边写这张图要说的话，加一张续下一排。
- 一次上传一个会话目录：根目录文本、`attachments/img_{nn}_{sha8}.jpg` 逐张图、`_session.json` 最后传并以其成功为准；成功后才覆盖 manifest、配额里自己那一行与 README 的最近上传行，界面给一张完整回执（会话号、时间、逐文件清单、每张图的注释、体积、仓内目录）。一次 16 MiB 装不下的图留在列表里，再点一次接着传。失败按固定中文模板提示。
- 令牌是只勾这一个私有仓的 fine-grained PAT，校验通过后用系统 Keystore 的 AES/GCM 加密落盘；备份规则排除令牌偏好与本机日志。零令牌时把 `.log` 导出到本机，由机主在电脑上自行上传。
- 相册 Uri 只开一次流、有界读取（原图 32 MiB 封顶，超了给一句人话，不让超大图把进程 OOM 掉），官方 `ExifInterface` 读旋转角度、`Bitmap` 解码、长边 1080、JPEG q82 重编码，EXIF/GPS 随编码丢掉，单张目标 320 KB、压不下也收下；读不出来的那排在 App 里原地留红字。张数不设上限，会话 16 MiB 按体积续传，31–90 天瘦身时 `attachments/` 随会话删掉。逐图注释过同源脱敏后写进 `_session.json` 的 `attachments[].caption`。仓规矩见 `diagnostic-vault` 的 RULES v1.2 与第 17 章 R422。
- 3D 页额外记网页控制台、HTTP 错误、资源出错与渲染探针结果，真机上看不到模型时翻日志就能定位。

相关代码在 `logging/`，界面在 `feature/settings/`。

## 代码怎么来的

每动一块先联网读成熟实现，再接自己的适配层：

| 这块 | 借鉴 |
|---|---|
| 六个页签与页面跳转 | Android Developers 的 NavigationBar + Scaffold、Navigation Compose 2.8 类型安全路由，`NavigationBarItem` 官方默认让六项都带文字标签 |
| 页面轨迹日志 | Android Developers `NavController` 的 `addOnDestinationChangedListener` 集中监听与 `removeOnDestinationChangedListener` 注销，配 `DisposableEffect` |
| 品牌主题 | Android Developers `MaterialTheme` + `lightColorScheme` 语义色写法，功能界面只读 `MaterialTheme.colorScheme` |
| 崩溃兜底与版本 | `Thread.setDefaultUncaughtExceptionHandler` 先留原处理器再交还，`PackageInfo.versionName` 读版本，开机回读 `ActivityManager` 退出原因 |
| 界面评审图 | `tools/draw_review_screens.py` 用 PIL 按源码画带壳示意图，改了界面就重画 |
| 3D 页三段式布局 | Complete Anatomy 官方中文教程与 Elsevier 演讲模式更新说明、Visible Body 官方帮助中心底部菜单栏、3DICOM 切片器知识库；研究员报告按 A/B/C/D 标了可核实等级 |
| 三轴剖面与实心封盖 | Three.js 官方 `webgl_clipping_stencil`（模板缓冲）与 `webgl_clipping`（`Plane` + `localClippingEnabled`），几何复用 human-atlas 的分片字节布局，功能口径参考 3DBody 公开断层资料 |
| 剖面页浏览器实测 | `tools/check_section_view.py` 起本地静态服务，Playwright 驱动系统 Chromium 等分片装完、拖切面、切俯视 |
| 模型一定显示 | Android Developers「在 Compose 中封装 WebView」「加载应用内的内容」「拦截 JavaScript 控制台消息」「使用 JavaScript 控制台日志进行调试」；构建期用 `gzip` 解开分片，运行时只剩官方 `AssetsPathHandler` |
| 三套页面自检 | `tools/check_all_viewers.py` 把 `DecompressionStream` 置空模拟旧 WebView，Playwright 驱动系统 Chromium 逐页核对 canvas、WebGL 与控制台 |
| 今天首页与学习报告 | Now in Android 的 ForYou 卡片流、TimeImprint 与 Compose-HeatMap 的格子思路、Canvas 自绘 |
| 换机备份 | Room-DB-Export-Import 的 CreateDocument / OpenDocument 写法，RideLogApp 的 JSON 合并恢复 |
| 经络穴位词表 | WHO《Standard Acupuncture Nomenclature》第二版的十四经代码、FHIR 中医穴位代码系统、Compose 官方 `stickyHeader` |
| 四档 3D | ashemag/human-atlas 静态站，官方「在 Compose 中封装 WebView」用 `AndroidView` 接入，官方「加载应用内的内容」的 `WebViewAssetLoader` 根路径映射 |
| 全量几何刷新与汉化 | actions/setup-node 与 Vite 官方 `npm run build`，构建期静态文案替换的成熟做法，`tools/install_atlas_assets.py` 铺产物、`tools/install_atlas_binaries.py` 解分片 |
| 固定签名 | Android 签名文档与社区「提交固定 debug keystore」的做法，Gradle `signingConfigs` 指向同一张证书，CI 用 `apksigner verify --print-certs` 比对指纹 |
| 离线人体与穴位 | Three.js 官方 `GLTFLoader` / `OrbitControls` / `TubeGeometry` / `Raycaster`，Mesh2Motion 的 CC0 人体网格，`acupoints3D` 的 361 穴坐标、姿态烘焙与贴面算法 |
| 三种练习 | compose-quiz 的章节 / 收藏 / 每日练习三分法，AnkiDroid 的筛选牌组思路 |
| 本机数据 | Room 官方 `@Entity` / `@Dao` / `@Insert` / `@Upsert` / `Flow` 与 `Migration(1,2)`，Hilt `@Provides` / `@Binds` |
| 诊断日志与附图 | `SmartMoveSystems/androidfilelogger` 的滚动分片、GitHub 官方 Contents API 的 PUT 写法、AndroidKeystore AES/GCM、五步脱敏流水线、Android Developers 的 Photo Picker 单次读取 Uri、`ExifInterface` / `Bitmap` 重编码与 `rememberSaveable` 逐行状态 |
| 云端打包 | `setup-java`、`setup-gradle`、`softprops/action-gh-release` |

分层：`domain` 放纯 Kotlin 契约，`data` 放两份只读词表、Room 与备份格式，`render` 放 WebView 四档来源与 Filament 渲染边界，`logging` 管日志，六个 `feature` 放已经能用的页面，`app` 装配导航。解剖结构与穴位共用一张 Structure 表和同一个仓库，收藏、笔记、学习流水零改动就一起覆盖。渲染统一走 `SceneContract`。全部第三方资产登记在 [ATTRIBUTION.md](ATTRIBUTION.md)。

## 接手

每次开工读根目录 [项目记忆.md](项目记忆.md)，那一页讲完整个项目；每次交付前重写那一页。`aoci.code.txt` 是逐文件的认知索引，改完源码跑 `python3 tools/aoci_index.py --fingerprint` 与 `--drift` 刷新。开发做法写在 [CONTRIBUTING.md](CONTRIBUTING.md)。改了 WebView 就跑 `python3 tools/check_all_viewers.py /data/workspace/层见界面评审` 与 `python3 tools/check_canvas_controls.py /data/workspace/层见界面评审`，改了剖面跑 `check_section_view.py`，改了界面就用 `python3 tools/draw_review_screens.py /data/workspace/层见界面评审` 重画一套带手机外壳的示意图给评审看图。

## 下一步

影像阅片与切片对照，接着剖面深化（断面上收藏写笔记）、动画动作库、专科内容与 AI 定位。真机报告里点名的默认骨骼锚、右侧圆钮与 AI 球壳、画布底色墨灰纸三切、剖面单滑块、30/60fps 自动在 0.9.5 全部落地；剩下模型包下载页、把帧率与底色放进设置页、三栏超声对照，以及 `feature/` 里那几个空模块（imaging / animation / specialty / rehab）排在后面。每推一步重写项目记忆。

---

本产品用于医学教育，不构成诊疗建议。
