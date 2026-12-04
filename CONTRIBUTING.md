# 开发做法

动一块代码，先联网找这一块的成熟实现。打开它的 README 和源码，看清它怎么组织、依赖什么、License 是什么，再在自己工程里接一个适配层。上游的接口收进 SceneContract 或 UseCase，功能界面只跟契约打交道。

写之前先把这一块的源码读完，写完回头核一遍依赖和版本。Gradle 坐标集中在 gradle/libs.versions.toml，改动一并登记 ATTRIBUTION.md 的署名与版本。模型类资产进 assets 前跑一遍 tools/check_assets_license.py，清单由 tools/gen_manifest.py 生成。

界面改完跑一次 `python3 tools/draw_review_screens.py /data/workspace/层见界面评审`，按当前源码重画一套带手机外壳的示意图，交给第三方研究员看图看代码提意见。研究员说看不到图就如实记下来，意见自己权衡，采纳的才动代码。色值集中在 `AnatomyForgeTheme.kt`，页面里读 `MaterialTheme.colorScheme`；绘图脚本的配色跟着主题一起改，图和代码说同一套话。

界面按 `DesignTokens.kt` 与 `design-tokens.css` 的双套令牌写：颜色只读语义色，字号走主题字阶，可点控件带文字标签与 48dp 触控，固定高度改 `heightIn`，网页字号用 rem 并支持系统缩放、暗色、减弱动效与高对比。改界面先跑 `tools/check_release_gate.py` 的 HIG 断言，再用 `tools/draw_review_screens.py` 重画带壳图。

诊断日志记运行时现场、用来查 bug，不写版本变化：`AppLog.event` 每行带 `sid`（冷启）与 `vid`（进视口/重建自增），`net` 实时读，崩溃行带 `trail=` 最近 12 条事件码；渲染与网页正文只报枚举与数值。加新交互时顺手在成败两条路径各落一行事件，翻日志就能还原走到哪一步。

诊断日志按私有仓 `diagnostic-vault` 的 RULES 落地：运行时口径读第 8 章与第 16 章 v1.3 变更行，附图与 `schema_version` 3 读 v1.2 第 17 章 R422；两者不互相替代。本机按天写纯文本 `.log`，只有用户在三级页亲手点上传才经 Contents API 写进仓里；上传前跑五步脱敏流水线，命中黑名单即中止。附图走系统 Photo Picker，用官方默认构造把张数上限交给系统（App 自己不拦，也绝不塞自定义超大数），一个 Uri 只开一次流且有界读取，按 `ExifInterface` 与 `Bitmap` 重编码丢掉 EXIF/GPS，进 `attachments/img_{nn}_{sha8}.jpg`；App 里一排一张图，左缩略图右注释，选完先出占位、逐张原地换图，失败那排留红字。注释写进 `attachments[].caption`，传完给带逐图注释的完整回执。失败提示用固定模板，服务端原文不进界面。令牌用系统 Keystore 加密，备份排除令牌偏好与本机日志；云端构建记录照旧写进 `logs/build/`。

剖面页是 `app/src/main/assets/viewer/section.html` 与 `section.js`，三个 `THREE.Plane` 常挂材质、收起时把 `constant` 推远，模板组与封盖平面按官方示例成对增减。改完跑 `python3 tools/check_section_view.py /data/workspace/层见界面评审`：起本地静态服务，用 Chromium 等十五个分片装完，拖切面、切俯视、开透视、双击设旋转中心，核对控制台与断面像素，留下实测图。

几何分片在 `assets/models/` 里只存裸 `.bin`。上游流水线铺完产物后，`tools/install_atlas_binaries.py` 把 15 个 `.gz` 解开、改写 `atlas.json` 让 `chunks` 只指向 `.bin`、再把 `.gz` 移走。页面 fetch 到的就是静态字节，由官方 `AssetsPathHandler` 分发，运行时不做解压；这样 WebView 缺不缺 `DecompressionStream` 都一样。改这块跑 `python3 tools/check_all_viewers.py /data/workspace/层见界面评审`，脚本会把 `DecompressionStream` 置空模拟旧 WebView，三套本机页都要零 404、canvas 有内容。影像档另跑 `python3 tools/check_imaging.py /data/workspace/层见界面评审`，逐层核对 96 层世界高度与剖面公式。影像序列由 `tools/pack_imaging/fetch_vhp_ct.py` 从 NLM 公开教学 CT 抽层，产物与 SHA256 清单随包自带，来源与署名写在 `ATTRIBUTION_IMAGING.md`。WebView 的控制台、HTTP 错误与渲染探针都进运行日志，真机排障先翻日志。

3D 页是 `feature/atlas/ViewerScreen.kt` 与 `render/AnatomyWebView.kt` 两层。界面按三段式摆：顶部等宽分段、中间 `weight(1f)` 的恒定视口、视口下缘一条半透明工具带；档位说明、提示、错误、技巧卡、切面与视角面板都是 `Box` 里的浮层，不占流式高度。网页错误经 `onProblem` 回调收口到界面层那张卡，同一时刻全页只有一处承载状态；提示与档位说明互斥，顶部只留一条胶囊。`ViewerPrefs` 把「不再提醒」与技巧卡 ✕ 记进本机偏好，老用户不再被打扰。右上角「全屏」收走 3D 页自己的 HUD，六 tab 由 `MainActivity.kt` 管，保持半透明软过渡。

两张网页里 `dblclick` 会把 `controls.target` 挪到射线首命中点，实现「双击任意结构设为旋转中心」；`tools/check_section_view.py` 会前后各取一次 `getTarget()` 比对，改手势就跟着改这条断言。

`render/AnatomyWebView.kt` 里的 `ATLAS_CONTROL_JS` 是离线全量档的注入控制桥：上游页面源码一行不动，等 React 挂出系统按钮后先「全部隐藏」再只看骨骼。注意那些系统按钮的语义是「只看这一系统」、会互斥，所以叠加系统要直接勾对应的 `input[type=checkbox]`，`addSystem()` 就是这么写的。`tools/check_canvas_controls.py` 从 Kotlin 常量里提取同一段 JS 注入浏览器，验 14→1→2→15，改桥就跟着改这条断言。

剖面页与穴位页共用 `setBackground` / `setFrameRate` / `setSpin` / `getState` 四个接口，纸底靠 `html[data-bg="paper"]` 让 HUD 反色。底色与帧率由 `applyCanvasPrefs` 在页面挂载后带回，切档不丢偏好。改 3D 页就重画带壳图，让图与代码说同一套话。

离线全量查看器走一条流水线。上游 human-atlas 更新时，手动触发 `.github/workflows/atlas-assets.yml`：取源码、`tools/localize_atlas.py` 按字典翻界面、`npm run build`、`tools/install_atlas_assets.py` 把产物铺进 assets 根目录、`tools/install_atlas_binaries.py` 解成裸分片、写回仓库。字典逐条对账，上游改了哪句会当场报出来，跟着更新那一句即可。结构名与 FMA 编号保留标准英文术语。

每次发版用 `signing/debug.keystore` 这一张证书，`app/build.gradle.kts` 的 signingConfigs 指向它，CI 里 apksigner 打出的 SHA-256 跟 `signing/certificate.sha256` 对齐才发 Release。换证书要单独安排一次迁移，老用户那边重新装一次。

改完源码跑 tools/aoci_index.py --drift，把索引整篇按现在的样子重写，再跑 --fingerprint 刷新基线。索引和源码放在同一次提交里，换会话的人读一遍就能接上。

文档写做法，写清楚这一步怎么走、结果落在哪个文件。文件里不留作废标记，旧内容直接换成新的。

提交信息写改了哪块、借鉴了谁。每轮收尾重写根目录的「项目记忆.md」，让那一页始终等于项目现在的样子。
