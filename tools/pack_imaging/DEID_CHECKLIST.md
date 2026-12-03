# 抽层流水线每一步

`fetch_vhp_ct.py` 每次重跑都按这个顺序走，产物可复现、可审计。

1. 读 NLM 官方镜像的 `index.html`，取全部 `cvmNNNNf.png` 层号并排序。
2. 从 1877 层里均匀取 96 层，步长约 19.5mm，覆盖头顶到下肢。
3. 逐层下载原始 16bit PNG 到 `.cache/vhp_ct_raw/`，原始包留在本地缓存。
4. 把 12bit 灰度按 0..3000 全局窗与 gamma .75 映射成 8bit，写成 `ct/slice_NNN.png`；这一步同时把像素重编码一遍，原始 DICOM 头信息不进入 APK。
5. 逐层写部位标签（头颈 / 胸 / 腹 / 盆 / 下肢）、源层号、`t` 与 `worldY`。`worldY = 1.84 − t × 1.82`，与 `viewer/section.js` 横断切面的 hi/lo 同一个公式。
6. 写出 `manifest.json` 与 `SHA256SUMS.txt`，仓库只收这两份文本与 96 张 PNG。
7. 跑 `python3 tools/check_imaging.py <输出目录>`：逐层比对世界高度与剖面公式，浏览器里验装载、切层、窗位、署名与断网请求，留两张实测图。

## 影像内容核对

- 源数据是 NLM 公开教学数据集，本体为去标识化的尸体断层影像。
- 每层 PNG 只保留灰度像素，四角无烧入的姓名、编号、日期或机构水印；抽层脚本不写任何元信息。
- 头颈段按原始轴位呈现，本模块不做面部三维重建，也不提供影像上传入口。
- 阅片页固定保留 NLM 署名与教学用途声明，右侧「来源」圆钮可随时查。

## 发版前复看

对照 `ATTRIBUTION_IMAGING.md` 的当前收录表，确认署名串、条款链接、层数与 `manifest.json` 一致；确认 `SHA256SUMS.txt` 条目数等于 `sliceCount`。
