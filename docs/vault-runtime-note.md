# 诊断仓运行时口径（工程内副本）

私有仓 `diagnostic-vault` 的 RULES v1.3 与 `anatomyforge/FIELDS.md` 里跟本工程直接相关的部分，放在工程内供发布闸口核对；仓侧原文仍以私有仓为准，两边同文。

## 用途

日志是**运行时诊断流**：记「在哪一档、哪一步、出了什么事」，用来还原一次故障、查 bug。`ver=` 只作每行包归属标签，日志正文只写运行时事件。

## 现场关联

- `sid`：一次冷启一个会话号，8 位十六进制。
- `vid`：每进一次 3D 视口、或渲染进程退出后重建 WebView，自增一次。
- 同一对号码把 `view-enter → mode-open → page-loaded → render-ready → 翻层 / 切面 → 报错` 串成一次现场；Compose 重组靠 `lastViewKey` 收敛；重复 `onPageFinished` 由 `WebViewClient` 实例内的 `pageLoadedVid` 挡掉，渲染进程重建后新实例初值 -1，第一条必记。
- `net` 每行实时读，不存进页快照：wifi 后跟 offline 就是切换现场。
- 崩溃行带 `trail=`，把最近 12 条事件码压成一行。

## 导出是当天全文

`LogExporter.fullLog()` 把本机当天所有 `.log` 拼成一份交出去，装过几个版本就会混着旧格式行（只有 `kind= code= net= page= ver=`，没有 `sid/vid`）。这些行仍有排查价值，读的时候按 `ver=` 看包归属、按 `sid` 切冷启、按 `vid` 切现场；`tools/replay_diag_log.py` 会跳过旧格式行并报数，只拿新格式段跑现场判据。

## 事件行

只记枚举、数值、档位、域名与长度。渲染探针只回传 `canvas / gl / 宽高`；网页正文、收藏笔记、搜索词、说名字定位输入、断面书签留言、用户目录路径一律不进日志。中文整句会被脱敏规则整行丢弃，把网页报错文字拼进日志等于把最该看的那行删掉。

## 版本与 schema

`schema_version` 3（RULES v1.2 第 17 章 R422，`attachments/` 独立子目录），`sanitize_pass` `cengjian-sanitize-1.2`。RULES 第 8 章写运行时口径，第 16 章变更记录留 v1.3 一行；`FIELDS.md` 登记 `sid` / `vid` 与新事件名。

## 新事件

事件名字面以代码为准，一律小写连字符：`view-enter` / `mode-open` / `page-loaded` / `render-ready` / `render-fail` / `web-warn` / `slice-index` / `cut` / `cross-view` / `webview-gone` / `ses-start`，图形交互的 `ai-locate` / `ai-miss` / `section-bookmark` 同此。`CRASH` / `EXIT_INFO` / `SES_START` 是历史沿用大写，读日志时按这两套检索。
`slice-index` 与 `cut` 按 200ms 且值变化才落一行，`cut` 的 `detail` 带 `op=drag` 或 `op=reset`；载荷解析失败记 `BAD_JSON` 只带长度。`trail=` 只在 `CRASH` 行出现一次，面包屑队列无锁，崩溃线程不会锁住系统处理器。
