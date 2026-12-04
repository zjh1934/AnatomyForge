# ATTRIBUTION · 第三方资产与代码署名登记

每条资产写清作品、权利人、来源、许可、取得版本、改动、边界与免责。
`tools/check_assets_license.py` 拿这份登记比对 `assets/manifest.json`。

## 单条记录字段

| # | 字段 | 说明 |
|---|---|---|
| 1 | 作品名称 | 含具体部件与范围 |
| 2 | 著作权人 | 原始权利人 |
| 3 | 来源 URL | 可追溯的仓库或数据集地址 |
| 4 | 许可证 | 全称与版本 |
| 5 | 许可全文 | legalcode 链接 |
| 6 | 取得版本 | 版本号、提交哈希或下载日期 |
| 7 | 修改说明 | 转格式、合批、补映射等 |
| 8 | 既往修改继承 | 上游已有的改编标记 |
| 9 | 边界声明 | 代码与资产各自的分发范围 |
| 10 | 免责 | 按「原样」提供，不含担保 |

代码类另记 Gradle 坐标与版本。

---

## A1 · 主基线工程
- 作品名称：`android-anatomy-insight` 的 Compose 导航与 Filament 场景封装
- 著作权人：Shaikh Mohammad Talha
- 来源：https://github.com/shaikhmohammadtalha/android-anatomy-insight
- 许可：Apache License 2.0
- 全文：https://www.apache.org/licenses/LICENSE-2.0
- 版本：按接入时的上游主分支整理
- 修改说明：拆成多模块，渲染层接口化，启动直接进主页
- 既往修改继承：沿用上游对 Z-Anatomy 与 BodyParts3D 的改编标记
- 边界声明：Kotlin 与 Compose 代码在本工程，三维模型作品单列
- 免责：按「原样」提供，不含担保

## A2 · BodyParts3D 4.0
- 作品名称：BodyParts3D 4.0 成人男性参考解剖数据，2234 个源网格、3432 个 FMA 概念
- 著作权人：Database Center for Life Science / Mitsuhashi et al. 2009
- 来源：https://dbarchive.biosciencedbc.jp/en/bodyparts3d/download.html
- 许可：CC BY 4.0
- 全文：https://creativecommons.org/licenses/by/4.0/legalcode
- 版本：4.0，`isa_BP3D_4.0_obj_99.zip` 及 IS-A / PART-OF 概念表
- 修改说明：上游已把官方 OBJ 做减面、批合并与坐标归一，压成十五个 gzip 几何分片；本工程在构建期解成裸 `.bin`，随 APK 分发 56.8 MB 几何数据
- 既往修改继承：上游 `public/ATTRIBUTION.md` 记录了轴系转换、meshoptimizer 简化、法线量化、系统分组与配色，原文随安装包放在 `app/src/main/assets/ATTRIBUTION.md`
- 边界声明：数据随在线查看器与离线全量静态站一同分发；原始署名、许可链接、数据集链接与改动说明完整保留；本机离线穴位用 CC0 基础模型
- 免责：按「原样」提供，不含担保；内容用于医学教育，不是诊断或手术工具

## A3 · Z-Anatomy
- 著作权人：Lluis V. / Lluis Vicens Hortelano
- 来源：https://github.com/LluisV/Z-Anatomy
- 许可：CC BY-SA 4.0（模型）
- 全文：https://creativecommons.org/licenses/by-sa/4.0/legalcode
- 版本：按上游仓库发布版本登记
- 修改说明：作为系统层与肌肉层的备选数据源
- 既往修改继承：继承上游对 BodyParts3D 的改编标记
- 边界声明：单独成包、单独署名
- 免责：按「原样」提供，不含担保

## A4 · 旧版补模 BodyParts3D OBJ
- 许可：CC BY-SA 2.1 Japan，单独成包、单独署名

## A5 · 全量 3D 查看器 human-atlas
- 作品名称：Human Atlas 静态查看器，2234 个可选网格、15 个系统层、3432 个 FMA 概念、搜索、隔离与爆炸图
- 著作权人：ashemag 及贡献者
- 来源：https://github.com/ashemag/human-atlas ｜ 演示站 https://human-atlas-seven.vercel.app
- 许可：应用代码 MIT；解剖数据 CC BY 4.0
- 全文：https://opensource.org/licenses/MIT ｜ https://creativecommons.org/licenses/by/4.0/legalcode
- 版本：上游主分支提交 `1c38bf3`，`npm run build` 产出的 `dist/`；索引 `atlas.json` 与十五个 `body-*.bin` 合计 56.8 MB 裸几何
- 修改说明：上游 Vite 静态站按根路径发布，产物铺进 `app/src/main/assets/`，页面在 `/index.html`、脚本样式在 `/assets/`、索引与分片在 `/models/`；`tools/install_atlas_binaries.py` 在构建期把 gzip 分片解成裸 `.bin` 并改写索引，安装包只带裸分片，页面 fetch 到的就是静态字节；Android 侧按官方 `AndroidView` 与 `WebViewAssetLoader` 根路径映射接入，补四档切换、进度条与错误出路；`tools/localize_atlas.py` 在构建期把 117 处界面文案换成中文，十五个系统名、系统说明、常见结构说明、搜索与详情面板、关于面板、加载与报错提示都覆盖，结构名与 FMA 编号保留标准英文术语
- 既往修改继承：上游已对 BodyParts3D 4.0 做减面、批合并、法线量化与系统分组，`public/ATTRIBUTION.md` 原文随包保留
- 边界声明：在线档在远端运行；离线档的页面、脚本、索引与几何分片随 APK 分发；本机离线穴位单列
- 免责：按「原样」提供，不含担保；内容用于医学教育
- 写法借鉴：Vite 官方 `npm run build` 静态部署、构建期静态文案替换的国际化做法、Android Developers「在 Compose 中封装 WebView」与「加载应用内的内容」、MDN `DecompressionStream` 兼容性说明（据此把解压移到构建期）

## A6 · 经络穴位词表与十四经分组
- 作品名称：层见经络教学词表，124 个常用穴、十四经分组、WHO 字母代码
- 著作权人：本项目自录
- 来源：WHO《Standard Acupuncture Nomenclature》第二版、FHIR 中医针灸经络穴位代码系统、腾讯医典常用穴条目
- 许可：WHO 与 FHIR 代码系统作公开标准参考，教学文字由本项目自录
- 版本：1.0，`app/src/main/assets/anatomy/acupoints.json`
- 修改说明：按十四经字母代码整理穴名、归经、部位与教学定位；离线页按 `ACU:LU1` → `LU-1` 对齐上游三维点位
- 既往修改继承：直接自录
- 边界声明：文字词表自产，三维坐标由 A18 的穴位数据提供
- 免责：按「原样」提供，不含担保；取穴与针刺由专业医师演示

## A7 · 题库与 Anki 导出
- `EnkrateiaLucca/quiz-app`、`yshalsager/anki_scripts` 提供字段格式参考
- AnkiDroid 与 genanki 为 GPL-3.0，按 apkg v2 规范走独立文件格式互通

## A8 · 影像阅片
- `ivmartel/dwv` 官方文档 GNU GPL-3.0，走独立文件格式互通
- `OHIF/Viewers` 为 MPL-2.0，只改配置与插件注册
- 影像教学数据用公开集合或自渲染图，隐私条款写明非诊断用途

## A9 · 引擎与基础库
- `google/filament` 1.49.1：Apache-2.0
- `androidx.webkit:webkit` 1.17.1：Apache-2.0，本机离线页用 `WebViewAssetLoader`
- `mrdoob/three.js` 0.133.1：MIT，随离线穴位页装入 APK，含 `GLTFLoader` 与 `OrbitControls`
- human-atlas 构建产物里的 `react` 19.2.6、`react-dom` 19.2.6、`three` 0.159、`@base-ui/react` 1.7.0、`lucide-react` 1.31.0、`recharts` 3.8.0 等 npm 依赖：各自仓库许可，随 `/assets/` 脚本分发；构建期用的 `vite` 8.0.13、`@vitejs/plugin-react` 6.0.2、`tailwindcss` 4.2.1 留在 CI 里
- `newearthmartin/acupoints3D` 的 `data.js` 83909 字节与 `model-utils.js` 8332 字节：随离线页装入 APK，来源与许可见 A18
- AndroidX、Hilt、Room、OkHttp、Coil、Media3、kotlinx：Apache-2.0
- `timber:5.0.1`、`work-runtime-ktx:2.9.1`、`security-crypto:1.1.0-alpha06`、`hilt-navigation-compose:1.2.0`、`lifecycle-runtime-compose:2.8.7`、`navigation-compose:2.8.5`、`room-compiler:2.6.1`、`kotlinx-serialization-json:1.7.3`：Apache-2.0

## A10 · 云端打包、资产流水线与网页
- `actions/checkout@v4`、`actions/setup-java@v4`、`actions/setup-node@v4`、`android-actions/setup-android@v3`、`gradle/actions/setup-gradle@v4`、`actions/upload-artifact@v4`、`softprops/action-gh-release@v2`：各自仓库许可
- `.github/workflows/atlas-assets.yml` 手动触发，装 Node 22.14.0、取上游源码、`tools/localize_atlas.py` 翻界面、`npm ci`、`npm run build`，由 `tools/install_atlas_assets.py` 把产物铺进 `app/src/main/assets/` 并写回仓库
- `signing/debug.keystore` 是本工程自产的开发签名证书，CN=AnatomyForge Debug，有效期至 2056 年，别名 androiddebugkey，口令 android；`signing/certificate.sha256` 存它的 SHA-256 指纹，Gradle `signingConfigs` 指向它，CI 用 `apksigner verify --print-certs` 比对后再发 Release，每个版本都能直接覆盖安装
- GitHub REST Contents API：官方公开文档
- 历史页数据由 `site/build_history.py` 读取本仓库 Releases 生成
- 云端每次构建把编译记录刷新到 `logs/build/latest.md`

## A11 · AOCI-CODE 规范适配
- 来源：https://github.com/aoci-spec/aoci-code ｜ 许可：FSL-1.1 / MIT 双声明
- 修改说明：适配四文件索引格式、FRAS v2、九工具治理环与漂移检测方法，条目全部自撰
- 边界声明：分发其 Go 源码或二进制先取得法务意见
- 免责：按「原样」提供，不含担保

## A12 · 品牌图形
- 作品名称：层见 LOGO，四片轴测切片逐层掀开（顶面近白 / 侧厚青 / 底片橙 / 深蓝底与层缝）
- 图形语言参考 Android Developers 自适应图标规范（108dp 图层、66dp 安全区、flat 无阴影、单色层）与商用解剖 App 的局部切面表达；几何由 `tools/gen_brand.py` 按 2:1 轴测比生成
- 著作权人：本项目自绘
- 来源：`assets/brand/logo.svg`
- 许可：与本项目代码同许可 Apache-2.0
- 修改说明：由 SVG 渲染出多尺寸 PNG 与 Android mipmap
- 边界声明：自产图形，不含第三方素材
- 免责：按「原样」提供

## A13 · 接入前取得授权的来源
- OpenStax《Anatomy and Physiology 2e》：CC BY-NC-SA，商用先取书面授权
- Mixamo 免费资产：按 ToS 用于非商业场景
- 3DBody、Visible Body、Complete Anatomy：模型、图谱、题库、视频、品牌向原权利人取得授权
- `lostdata2/AnatomyAR-Explorer`：按仓库附加条款核对上架与商用范围

## A14 · 自录结构词表
- 作品名称：层见教学词表，96 条结构的中英名、FMA、系统、部位、功能与临床联系
- 著作权人：本项目自录
- 来源：`app/src/main/assets/anatomy/structures.json`
- 许可：与本项目代码同许可 Apache-2.0
- 版本：1.0
- 修改说明：中文名依《人体解剖学名词》自录，题目按词表主键稳定生成
- 既往修改继承：直接自录
- 边界声明：文字内容自产，FMA 编号作跨源对齐主键
- 免责：按「原样」提供，不含担保；内容用于医学教育

## A15 · 界面与学习记录的写法借鉴
- `android/nowinandroid` 的 ForYou 卡片流：Apache-2.0
- `sheng-ri/compose-quiz`：章节、收藏、每日练习三分法
- `r0mai/streak-tracker`、`atoz03/TimeImprint`：Room 流水算连续天数
- `milelee0/zhicuo`：本地优先错题 App 的首页统计卡布局
- Android Developers「编写异步 DAO 查询」「使用 Room DAO 访问数据」：Room `Flow` 与自增流水
- Android Developers `NavigationBarItem` API 说明：导航项默认显示文字标签，`alwaysShowLabel` 让选中项之外也带标签；官方导航栏布局指南建议所有项都显示标签
- Android Developers `NavController` API 说明：`addOnDestinationChangedListener` 集中监听目的地变化，配 `removeOnDestinationChangedListener` 在页面退出时注销
- Android Developers `MaterialTheme` / `lightColorScheme`：品牌语义色一次配齐，功能界面只读 `MaterialTheme.colorScheme`
- Android Developers `PackageInfo.versionName`：关于卡片从系统读版本号
- `Thread.setDefaultUncaughtExceptionHandler` 的成熟写法：先保留系统原处理器，记完崩溃原样交还
- Android Developers `KeyGenParameterSpec` / `Cipher` 与 GitHub 官方「创建或更新文件内容」端点：令牌用系统 Keystore 的 AES/GCM 加密落盘，会话文件经 Contents API 逐个写进私有仓
- `dickwu/apple-design-skill`（MIT，Copyright 2026 Peilin Wu）：HIG 原则、无障碍、颜色、字阶、布局、材质与文案的审查框架与 123 页规范；层见取其原则与基础，转译成 Android/Compose 与 WebView 的令牌、度量与降级写法
- Android Developers `ActivityResultContracts.PickMultipleVisualMedia()`（Photo Picker，androidx.activity 1.9.3）：用默认构造由 `getMaxItems()` 取系统上限，不传自定义 `maxItems`（0.9.11 修掉了自定义超大数导致的 `IllegalArgumentException` 闪退），机主主动选图，不申请全量相册权限，选哪张才读哪张；`ContentResolver.openInputStream` 一次读成字节再喂给 `BitmapFactory` 与 `ExifInterface`，避免云相册 Uri 二次打开失效
- Android Developers `ExifInterface`（androidx.exifinterface 1.3.7，Apache-2.0）与 `BitmapFactory` / `Bitmap.compress`：读旋转角度后重编码成长边 1080 的 JPEG，EXIF/GPS/设备型号随编码丢弃；社区稳态写法见 Stack Overflow「Bitmap 重编码不带 EXIF」与汉华信安的 GPS 剥离实践
- Android Developers「在 Compose 中封装 WebView」：Compose `AndroidView` 里 WebView 显式给 `MATCH_PARENT` 布局尺寸，避免部分机型量出 0 高
- Android Developers「拦截 JavaScript 控制台消息」：`WebChromeClient.onConsoleMessage` 把网页控制台消息转进运行日志
- Android Developers `WebViewAssetLoader` / `AssetsPathHandler`：本机资产按同源 HTTPS 站点分发，几何分片在构建期已解成裸 `.bin`，运行时只做静态分发
- Android Developers「使用 JavaScript 控制台日志进行调试」：页面装载完成后注入渲染探针，回传画布与 WebGL 状态
- Complete Anatomy 官方中文教程与 Elsevier 演讲模式更新说明：「选中即出工具」「顶栏默认隐藏」；Visible Body 官方帮助中心：底部菜单栏双态、内容框贴视口下缘；3DICOM 切片器知识库：三平面文字标签与滑块自愈 —— 3D 页三段式布局按这些公开资料落地，报告里按 A/B/C/D 标了可核实等级
- Three.js 官方 `webgl_clipping_stencil` 示例：背面递增、正面递减写模板，`NotEqualStencilFunc` 在切面位置渲染封盖平面，每个切面单独一组并清一次模板
- Three.js 官方 `webgl_clipping` 示例：`THREE.Plane`、`renderer.localClippingEnabled`、`material.clippingPlanes`，只改 `constant` 即时切且无需重编着色器
- `human-atlas` 上游 `atlas.json` 与 gzip 分片字节布局：`Float32` 顶点、`Int16` 法线、`Uint32` 索引，`DecompressionStream('gzip')` 解开；剖面页只读同一份资产，产物一行不动
- 3DBody 断层功能公开资料：横、矢、冠三个方向拖动虚拟切面，二维断面与三维结构同步定位，作为剖面档的功能口径
- 边界声明：只读实现思路，界面与业务代码在本工程自写

## A16 · 学习报告与换机备份的写法借鉴
- `dessalines/room-db-export-import`：`CreateDocument` 与 `OpenDocument` 成对用法
- `Saucerman-6617/RideLogApp`：JSON 导出、导入合并与冲突策略
- `atoz03/TimeImprint`、`Bamlax/Habitick`：月历热力与统计页的组织方式
- `fleeys/Compose-HeatMap`：GitHub 风格热力格子的取色思路
- Android Developers「从共享存储空间访问文档和其他文件」「进度指标」
- 边界声明：只读实现思路与官方 API 用法

## A17 · 经络穴位的写法借鉴
- WHO Scientific Group《A proposed standard international acupuncture nomenclature》与《Standard Acupuncture Nomenclature》第二版：十四经两字母代码
- 世界针灸学会联合会「针灸命名标准」：1989 年日内瓦会议确定的代码原则
- FHIR TWCM CodeSystem 中醫針灸經絡穴位代碼：核对穴名与代码
- 腾讯医典穴位条目：足三里、合谷、脊中等常用穴的取穴描述
- Android Developers / Compose 官方 `LazyColumn.stickyHeader`：分组列表表头吸顶
- 边界声明：只读标准与官方写法，词表与界面在本工程自写

## A18 · 本机离线人体与十四经穴位
- 作品名称：`human-base.glb` 人体基础网格、`data.js` 361 穴与十四经坐标、`model-utils.js` 姿态烘焙与贴面工具
- 著作权人：Scott Petrovic 及 Mesh2Motion 贡献者提供人体网格；`newearthmartin/acupoints3D` 作者与贡献者整理穴位数据、姿态工具与离线查看页
- 来源：https://mesh2motion.org/ ｜ https://github.com/scottpetrovic/mesh2motion-app ｜ https://github.com/newearthmartin/acupoints3D
- 许可：人体网格 CC0 1.0；上游以开源项目发布，README 标注人体网格 CC0，社区资料把整套素材记为 MIT / CC0，来源与许可说明随本工程完整保留
- 全文：https://creativecommons.org/publicdomain/zero/1.0/legalcode ｜ https://opensource.org/licenses/MIT
- 版本：`acupoints3D` 主分支，仓库最后推送 2026-07-13；`human-base.glb` 534004 字节、glTF 2.0、Blender I/O v5.1.18 导出；`data.js` 83909 字节；`model-utils.js` 8332 字节
- 修改说明：三份文件原样装进 `assets/viewer/`；离线页自写适配层，用 `AcuModel.prepare` 把 T 姿摆成解剖姿并烘焙网格，用 `snap` 把坐标吸到皮肤表面，按自录词表只画 124 个常用穴，十四经连线、点选高亮、中文定位卡片与显隐开关由本工程实现；运行时统一材质、按包围盒居中并适配相机
- 既往修改继承：网格、骨骼、穴位坐标与姿态算法保持上游原样
- 边界声明：三份文件随 APK 分发，来源、版权与许可说明完整保留；Three.js 与 androidx.webkit 各自按 A9 许可；离线页 HTML 与业务代码在本工程自写
- 免责：按「原样」提供，不含担保；这是一具教学用基础人体，点位按 stylized 模型归位，器官级点选由 A5 的全量查看器提供，取穴与针刺由专业医师演示
- 写法借鉴：Android Developers「加载应用内的内容」的 `WebViewAssetLoader` 根路径同源 HTTPS 映射，Three.js 官方 `GLTFLoader`、`OrbitControls`、`TubeGeometry`、`CatmullRomCurve3` 与 `Raycaster` 示例，`acupoints3D` 的 `buildMeridians` 与 `pointerup` 点选写法

---

## 生成与校验

```bash
python3 tools/gen_manifest.py
python3 tools/check_assets_license.py
```
