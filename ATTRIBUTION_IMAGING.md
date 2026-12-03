# 影像资产署名与许可

本文件登记随 APK 分发的影像数据。三维几何与穴位的署名在 [ATTRIBUTION.md](ATTRIBUTION.md)。

## 当前收录

| 项 | 内容 |
|---|---|
| 数据 | Visible Human Project 男性轴位 CT（冷冻后） |
| 提供机构 | U.S. National Library of Medicine (NLM) |
| 取数页 | https://data.lhncbc.nlm.nih.gov/public/Visible-Human/Male-Images/PNG_format/radiological/frozenCT/index.html |
| 官方说明 | https://www.nlm.nih.gov/research/visible/getting_data.html |
| 现行条款 | https://www.nlm.nih.gov/databases/download/terms_and_conditions.html |
| 条款生效 | 2019 年 7 月起以 Terms and Conditions 取代旧 Data License，FTP 取数无需注册 |
| 逐屏署名 | `Courtesy of the U.S. National Library of Medicine` |
| 收录层数 | 96 层，源层号 1006–2882，每约 19.5mm 抽一层 |
| 原始规格 | 512 × 512、12bit 灰度、1mm 层距、全身 1871 层 |
| 本 App 的改编 | 12bit 灰度按 0..3000 全局窗与 gamma .75 映射为 8bit PNG；切层高度换算进 `manifest.json` |
| 复现 | `python3 tools/pack_imaging/fetch_vhp_ct.py`，产物校验见 `imaging/SHA256SUMS.txt` |

阅片页左下角常驻 NLM 指定的署名原文；右下角常驻「教学示意，不作诊断依据 / For educational use only」；右侧「来源」圆钮打开的信息卡列出数据名、条款、署名与改编说明，断网也能看。App 内的「影像来源与许可」页与 GitHub 仓库本文件写同一套内容。

## 阅片代码

渲染、窗宽窗位、缩放平移与切层手势由 `app/src/main/assets/viewer/vendor/` 里五个 MIT 库承担，版本与官方地址逐条记在 `vendor/VERSION.txt`：cornerstone-core 2.6.1、cornerstone-math 0.1.10、hammerjs 2.0.8、cornerstone-tools 6.0.9、cornerstone-web-image-loader 2.1.1。`viewer/imaging.js` 是层见自己写的适配层，把静态 PNG 序列喂给官方 image loader，并把当前层号报给 Android 侧联动三轴剖面。

## 用途表述

这套影像用于解剖层面对照与自学：滑到某一层 CT，三轴剖面同步切到同一高度。页脚、首进说明卡与 GitHub 主页统一写「教学示意，不作诊断依据」，并说明数据已去标识化、与真实就诊记录无关。引用 NLM 仅作来源致谢。

## 扩展登记流程

后续每加一套影像，按同一格式在本文件追加一行：数据全称、提供机构、许可原文链接、署名串、抽层与调窗的改编说明、构建脚本路径、SHA256 清单路径。构建脚本把原始包放在 `.cache/`，仓库只收抽层后的 PNG 与清单。`tools/check_imaging.py` 会逐层核对新序列的世界高度与 `section.js` 的横断切面公式。
