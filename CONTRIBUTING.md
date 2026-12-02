# 开发做法

动一块代码，先联网找这一块的成熟实现。打开它的 README 和源码，看清它怎么组织、依赖什么、License 是什么，再在自己工程里接一个适配层。上游的接口收进 SceneContract 或 UseCase，功能界面只跟契约打交道。

写之前先把这一块的源码读完，写完回头核一遍依赖和版本。Gradle 坐标集中在 gradle/libs.versions.toml，改动一并登记 ATTRIBUTION.md 的署名与版本。模型类资产进 assets 前跑一遍 tools/check_assets_license.py，清单由 tools/gen_manifest.py 生成。

改完源码跑 tools/aoci_index.py --drift，把受影响的那几行索引按现在的样子重写，再跑 --fingerprint 刷新基线。索引和源码放在同一次提交里，换会话的人读一遍就能接上。

文档写做法，写清楚这一步怎么走、结果落在哪个文件。文件里不留作废标记，旧内容直接换成新的。

提交信息写改了哪块、借鉴了谁。PR 里贴上契约影响和署名登记的位置。每轮收尾重写根目录的「项目记忆.md」，让那一页始终等于项目现在的样子。
