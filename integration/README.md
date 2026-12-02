# integration/ · 上游缝合适配层

所有第三方开源代码**必须**经本层适配器接入，feature 模块禁止直连上游 API。

## 五步流程（详见 CONTRIBUTING.md）
1. 核验：`gh repo view <owner/repo> --json license,stargazerCount,pushedAt` 回填 `docs/缝合清单.md`
2. 定接入方式：N / S / B / W / A / X
3. 写适配器：上游 API → `SceneContract` / UseCase / `SceneEvent`
4. 收口契约：feature 层不知道谁在画
5. 登记：`ATTRIBUTION.md` + `aoci.code.txt` + CI 白名单

## 许可头模板（源码复制 S 时必须带）
```
// Origin: <owner/repo>@<commit>
// License: <SPDX>
// Adapted: <改动说明>
// See ATTRIBUTION.md entry A<n>
```

## 接入红线
- dwv（GPL-3.0）、AnkiDroid / genanki（GPL-3.0）：禁止内联，只能文件格式 interoperate
- Z-Anatomy / BodyParts3D 旧版（CC BY-SA）：独立成包、不加密、同许可开放
- OpenStax A&P 2e（CC BY-NC-SA）、Mixamo 免费资产：永久拉黑
- Unity：一票否决
