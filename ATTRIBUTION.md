# ATTRIBUTION · 第三方资产与代码署名登记

> 每条资产含 10 个字段；代码类另加 3 项。本文件同时渲染在 App 的「开源许可」页。
> `tools/check_assets_license.py` 会比对 `assets/manifest.json` 与本登记。

## 单条记录字段规范

| # | 字段 | 说明 |
|---|---|---|
| 1 | 作品名称 | 含具体部件/范围 |
| 2 | 著作权人 / 署名主体 | 原始权利人 |
| 3 | 来源 URL | 尽可能给出 |
| 4 | 许可证全称与版本 | 精确版本 |
| 5 | 许可全文链接 | legalcode |
| 6 | 获取版本 / 提交哈希 | 可追溯 |
| 7 | 修改说明 | 转格式、合批、补映射、坐标修正等 |
| 8 | 既往修改继承声明 | 继承上游对源文件既有的改编标记 |
| 9 | 代码/资产边界声明 | 可分离作品的分发边界 |
| 10 | 免责声明 | 按「原样」提供，不含担保 |

代码类追加：LICENSE 路径、NOTICE 快照、Gradle 坐标与版本。

---

## A1 · 主基线工程
- 作品名称：`android-anatomy-insight`（Compose 导航、Filament 场景封装、射线拾取）
- 著作权人：Shaikh Mohammad Talha
- 来源：https://github.com/shaikhmohammadtalha/android-anatomy-insight
- 许可：Apache License 2.0（代码）
- 全文：https://www.apache.org/licenses/LICENSE-2.0
- 版本：接入时以 `git rev-parse HEAD` 回填
- 修改说明：拆为多模块，渲染层接口化，启动直接进入主页
- 既往修改继承：继承上游对 Z-Anatomy / BodyParts3D 的改编标记
- 边界声明：仅 Kotlin/Compose 代码；三维模型作品见 A2/A3
- 免责：按「原样」提供，不含担保

## A2 · 人体模型（主）BodyParts3D 4.0
- 著作权人：Database Center for Life Science (DBCLS) / Mitsuhashi et al. 2009
- 来源：https://dbarchive.biosciencedbc.jp/en/bodyparts3d/download.html
- 许可：**CC BY 4.0**
- 全文：https://creativecommons.org/licenses/by/4.0/legalcode
- 版本：4.0（接入时回填下载日期与校验和）
- 修改说明：OBJ→GLB、Draco 压缩、LOD、按系统合批、X 轴取反修正左右、extras 写入 FMA 与许可
- 既往修改继承：直接源自官方 4.0
- 边界声明：本目录仅为三维模型作品；引擎代码另依 Apache-2.0
- 免责：按「原样」提供，不含担保；仅用于医学教育

## A3 · 人体模型（补）Z-Anatomy
- 著作权人：Lluis V. / Lluis Vicens Hortelano
- 来源：https://github.com/LluisV/Z-Anatomy
- 许可：**CC BY-SA 4.0**（模型）
- 全文：https://creativecommons.org/licenses/by-sa/4.0/legalcode
- 版本：接入时回填 commit hash
- 修改说明：OBJ→GLB、减面、补 FMA 映射，构成 Adapted Material
- 既往修改继承：继承上游对 BodyParts3D 的改编标记
- 边界声明：与 A2 独立成包、单独署名；SA 不传染 Kotlin 代码
- 免责：按「原样」提供，不含担保
- 衍生模型以同许可发布，明文存放并提供源文件下载入口

## A4 · 旧版补模 BodyParts3D OBJ
- 许可：CC BY-SA 2.1 Japan；单独成包、单独署名，与 4.0 各自分发

## A5 · 在线 3D 查看器 human-atlas
- 作品名称：Human Atlas 在线查看器（2234 个 mesh、15 系统层、3432 个 FMA 概念）
- 著作权人：ashemag 及贡献者
- 来源：https://github.com/ashemag/human-atlas ｜ 演示站 https://human-atlas-seven.vercel.app
- 许可：应用代码 **MIT**；解剖数据 BodyParts3D 4.0 **CC BY 4.0**
- 全文：https://opensource.org/licenses/MIT ｜ https://creativecommons.org/licenses/by/4.0/legalcode
- 版本：接入时回填上游 commit hash
- 修改说明：按 Android Developers「在 Compose 中封装 WebView」用 `AndroidView` 嵌入演示站，补进度条与失败重试
- 既往修改继承：上游已对 BodyParts3D 4.0 做减面与批合并，本工程沿用
- 边界声明：查看器在远端运行，本工程只嵌一个 WebView；离线模型包单独成包
- 免责：按「原样」提供，不含担保；联网使用，内容用于医学教育

## A6 · 经络穴位词表与十四经分组
- 作品名称：层见经络教学词表（124 个常用穴、十四经分组、WHO 字母代码）
- 著作权人：本项目自录
- 来源：WHO《Standard Acupuncture Nomenclature》第二版、FHIR 中医针灸经络穴位代码系统、腾讯医典常用穴定位条目
- 许可：WHO 与 FHIR 代码系统作公开标准参考；穴名、归经与教学文字由本项目自录整理
- 版本：1.0，文件 `app/src/main/assets/anatomy/acupoints.json`
- 修改说明：按十四经字母代码整理穴名、归经、部位与教学定位；常用穴写具体定位，其余写部位，统一附教学说明
- 既往修改继承：直接自录，三维点位数据留到离线模型阶段
- 边界声明：文字词表自产；`newearthmartin/acupoints3D`（361 穴、CC0）作三维点位阶段的参考
- 免责：按「原样」提供，不含担保；内容用于医学教育，取穴与针刺由专业医师演示

## A7 · 题库与 Anki 导出
- `EnkrateiaLucca/quiz-app`、`yshalsager/anki_scripts`：字段格式参考（License 待核）
- AnkiDroid / genanki 为 GPL-3.0，按 apkg v2 规范自写写出器，独立文件格式互通

## A8 · 影像阅片
- `ivmartel/dwv` 官方文档为 **GNU GPL-3.0**，走独立文件格式互通
- `OHIF/Viewers`（MPL-2.0，待核）只改配置与插件注册，改动文件按许可开放
- 影像教学数据用公开集合或自渲染图，隐私条款写明非诊断用途

## A9 · 引擎与基础库
- `google/filament`：Apache-2.0；`com.google.android.filament:*` 锁单版本
- AndroidX / Hilt / Room / OkHttp / Coil / Media3 / kotlinx：Apache-2.0
- `com.jakewharton.timber:timber:5.0.1`：Apache-2.0（日志门面）
- `androidx.work:work-runtime-ktx:2.9.1`：Apache-2.0（周期上传）
- `androidx.security:security-crypto:1.1.0-alpha06`：Apache-2.0（令牌加密存储）
- `androidx.hilt:hilt-navigation-compose:1.2.0`：Apache-2.0（页面取 ViewModel）
- `androidx.lifecycle:lifecycle-runtime-compose:2.8.7`：Apache-2.0（生命周期感知收集 Flow）
- `androidx.navigation:navigation-compose:2.8.5`：Apache-2.0（类型安全路由）
- `androidx.room:room-compiler:2.6.1`：Apache-2.0（DAO 实现生成）
- `org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3`：Apache-2.0（词表与路由序列化）
- `mrdoob/three.js`：MIT，仅 WebView 离线页
- `three/examples webgl_clipping_stencil`：MIT，仅移植封盖算法到 Filament 材质

## A10 · 云端打包与网页
- `actions/checkout@v4`、`actions/setup-java@v4`、`android-actions/setup-android@v3`、`gradle/actions/setup-gradle@v4`、`actions/upload-artifact@v4`、`softprops/action-gh-release@v2`：各自仓库许可
- GitHub REST Contents API：官方 public docs
- 历史页数据由 `site/build_history.py` 读取本仓库 Releases 生成
- 云端每次构建都把编译记录刷新到 `logs/build/latest.md`，成功留 80 行，失败留 300 行，与 App 运行日志同在 `logs/` 目录

## A11 · AOCI-CODE 规范适配
- 来源：https://github.com/aoci-spec/aoci-code ｜ 许可：FSL-1.1 / MIT 双声明（源码可见型）
- 修改说明：只适配四文件索引格式、FRAS v2、九工具治理环与漂移检测方法，条目全部自撰
- 边界声明：分发其 Go 源码或二进制需先取得法务意见
- 免责：按「原样」提供，不含担保

## A12 · 品牌图形
- 作品名称：层见 LOGO（三层错位人体 + 剖切线）
- 著作权人：本项目自绘
- 来源：`assets/brand/logo.svg`
- 许可：本项目代码同许可（Apache-2.0）
- 修改说明：由 SVG 渲染出多尺寸 PNG 与 Android mipmap
- 边界声明：自产图形，不含第三方素材
- 免责：按「原样」提供

## A13 · 接入前需取得授权的来源
- OpenStax《Anatomy and Physiology 2e》：CC BY-NC-SA，商用先取书面授权
- Mixamo 免费资产：按 ToS 用于非商业场景
- 3DBody / Visible Body / Complete Anatomy：模型、图谱、题库、视频、品牌向原权利人取得授权
- `lostdata2/AnatomyAR-Explorer`：按仓库附加条款核对上架与商用范围

## A14 · 自录结构词表
- 作品名称：层见教学词表（96 条结构的中文名、英文名、FMA 编号、系统、部位、功能、临床联系）
- 著作权人：本项目自录
- 来源：`app/src/main/assets/anatomy/structures.json`
- 许可：本项目代码同许可（Apache-2.0）
- 版本：1.0
- 修改说明：中文名依《人体解剖学名词》自录，功能与临床联系按通用解剖学教材整理；题目按词表主键稳定生成
- 既往修改继承：直接自录
- 边界声明：文字内容自产，FMA 编号作跨源对齐主键使用；三维模型另依 A2/A5
- 免责：按「原样」提供，不含担保；内容用于医学教育，不构成诊疗建议

## A15 · 界面与学习记录的写法借鉴
- `android/nowinandroid` 的 ForYou 卡片流：Apache-2.0，今天页按卡片流组织，统计数字走 `collectAsStateWithLifecycle`
- `sheng-ri/compose-quiz`：章节习题、收藏习题、每日练习的三分法，练习页按这个分三种模式
- `r0mai/streak-tracker` 与 `atoz03/TimeImprint`：Room 本地流水算连续天数，今天页按日序号往前数
- `milelee0/zhicuo`：本地优先错题 App 的首页统计卡布局
- Android Developers「编写异步 DAO 查询」：Room `Flow` 可观察查询，学习流水一改首页就跟着变
- Android Developers「使用 Room DAO 访问数据」：`@Insert` 与 `@PrimaryKey(autoGenerate = true)` 的自增流水写法
- 边界声明：以上只读实现思路，界面与业务代码在本工程自写，未拷贝源码文件

## A16 · 学习报告与换机备份的写法借鉴
- `dessalines/room-db-export-import`：`ActivityResultContracts.CreateDocument` 与 `OpenDocument` 的成对用法，本机用户数据走系统文件选择器
- `Saucerman-6617/RideLogApp`：JSON 导出、导入合并与冲突策略，备份按主键合并、流水按内容去重
- `atoz03/TimeImprint`、`Bamlax/Habitick`：月历热力与统计页的组织方式，报告页按三十天格子和系统进度条呈现
- `fleeys/Compose-HeatMap`：GitHub 风格热力格子的取色思路，本工程用官方 `Canvas.drawRoundRect` 自绘
- Android Developers「从共享存储空间访问文档和其他文件」：`contentResolver.openOutputStream` / `openInputStream` 读写 Uri
- Android Developers「进度指标」：Material3 `LinearProgressIndicator(progress = { })` 的 lambda 写法
- 边界声明：只读实现思路与官方 API 用法，报告界面、备份格式与合并逻辑在本工程自写

## A16 · 经络穴位的写法借鉴
- WHO Scientific Group《A proposed standard international acupuncture nomenclature》与《Standard Acupuncture Nomenclature》第二版：十四经字母代码 LU/LI/ST/SP/HT/SI/BL/KI/PC/TE/GB/LR/GV/CV，公开标准文档
- 世界针灸学会联合会「针灸命名标准」：1989 年日内瓦会议确定的两字母代码原则
- FHIR TWCM CodeSystem 中醫針灸經絡穴位代碼：依 WHO 标准的 361 经穴代码表，用来核对穴名与代码
- 腾讯医典穴位条目：足三里、合谷、脊中等常用穴的取穴描述，用于教学定位文字
- Android Developers / Compose 官方 `LazyColumn.stickyHeader`：分组列表表头吸顶，经络页按十四经分组
- `newearthmartin/acupoints3D`（361 穴、十四经、CC0）：三维点位阶段的参考，本轮只读文字标准，几何数据留在离线模型阶段
- 边界声明：以上只读标准与写法，词表、界面与业务代码在本工程自写

---

## 生成与校验

```bash
python3 tools/gen_manifest.py
python3 tools/check_assets_license.py
```
