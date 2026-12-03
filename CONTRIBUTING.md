# 开发做法

动一块代码，先联网找这一块的成熟实现。打开它的 README 和源码，看清它怎么组织、依赖什么、License 是什么，再在自己工程里接一个适配层。上游的接口收进 SceneContract 或 UseCase，功能界面只跟契约打交道。

写之前先把这一块的源码读完，写完回头核一遍依赖和版本。Gradle 坐标集中在 gradle/libs.versions.toml，改动一并登记 ATTRIBUTION.md 的署名与版本。模型类资产进 assets 前跑一遍 tools/check_assets_license.py，清单由 tools/gen_manifest.py 生成。

界面改完跑一次 `python3 tools/draw_review_screens.py /data/workspace/层见界面评审`，按当前源码重画一套带手机外壳的示意图，交给第三方研究员看图看代码提意见。研究员说看不到图就如实记下来，意见自己权衡，采纳的才动代码。色值集中在 `AnatomyForgeTheme.kt`，页面里读 `MaterialTheme.colorScheme`；绘图脚本的配色跟着主题一起改，图和代码说同一套话。

端上日志写进 `logs/app/`，云端构建记录写进 `logs/build/`；上传失败记 HTTP 码、重试次数与网络类型，错误正文先脱敏。崩溃处理器记完最后页面就交还系统。

离线全量查看器走两条流水线。上游 human-atlas 更新时，手动触发 `.github/workflows/atlas-assets.yml`：取源码、`tools/localize_atlas.py` 按字典翻界面、`npm run build`、`tools/install_atlas_assets.py` 把产物铺进 assets 根目录并写回仓库。字典逐条对账，上游改了哪句会当场报出来，跟着更新那一句即可。结构名与 FMA 编号保留标准英文术语。

每次发版用 `signing/debug.keystore` 这一张证书，`app/build.gradle.kts` 的 signingConfigs 指向它，CI 里 apksigner 打出的 SHA-256 跟 `signing/certificate.sha256` 对齐才发 Release。换证书要单独安排一次迁移，老用户那边重新装一次。

改完源码跑 tools/aoci_index.py --drift，把索引整篇按现在的样子重写，再跑 --fingerprint 刷新基线。索引和源码放在同一次提交里，换会话的人读一遍就能接上。

文档写做法，写清楚这一步怎么走、结果落在哪个文件。文件里不留作废标记，旧内容直接换成新的。

提交信息写改了哪块、借鉴了谁。每轮收尾重写根目录的「项目记忆.md」，让那一页始终等于项目现在的样子。
