"""把全量几何分片从 .gz 解成裸 .bin，并让 atlas.json 直接指向 .bin。

页面在 WebView 里 fetch 到的就是 assets 里的静态文件，由官方
WebViewAssetLoader 的 AssetsPathHandler 原生分发。整条链路不再依赖
DecompressionStream、Content-Encoding，也不在运行时开解压流。

上游流水线把 dist 的 .gz 铺进 assets 之后跑这一层；.gz 随即移走，
assets/models/ 里只留一种文件，页面和索引说同一套话。

运行：python3 tools/install_atlas_binaries.py
"""

import gzip
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODELS = ROOT / "app/src/main/assets/models"
INDEX = MODELS / "atlas.json"


def main() -> None:
    atlas = json.loads(INDEX.read_text(encoding="utf-8"))
    total_in = 0
    total_out = 0

    for chunk in atlas["chunks"]:
        gz_rel = chunk.get("gzip") or chunk["url"]
        gz_path = MODELS / Path(gz_rel).name
        raw_path = MODELS / Path(chunk["url"]).name

        if gz_path.exists():
            packed = gz_path.read_bytes()
            data = gzip.decompress(packed)
            total_in += len(packed)
        elif raw_path.exists():
            data = raw_path.read_bytes()
        else:
            raise FileNotFoundError(f"找不到分片：{gz_rel}")

        if len(data) != chunk["bytes"]:
            raise ValueError(
                f"{raw_path.name} 解开后 {len(data)} 字节，索引写的是 {chunk['bytes']}"
            )

        raw_path.write_bytes(data)
        total_out += len(data)
        if gz_path.exists() and gz_path != raw_path:
            gz_path.unlink()

        # 页面只读 url 与 bytes；gzip 字段留着会让它再尝试解一次。
        for key in ("gzip", "gzipBytes"):
            chunk.pop(key, None)
        chunk["url"] = f"/models/{raw_path.name}"

    INDEX.write_text(
        json.dumps(atlas, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )
    print(
        f"分片 {len(atlas['chunks'])} 个 · 压缩 {total_in / 1024 / 1024:.1f} MB "
        f"→ 裸文件 {total_out / 1024 / 1024:.1f} MB · 索引已指向 .bin"
    )
    left = sorted(p.name for p in MODELS.iterdir() if p.suffix == ".gz")
    print("剩余 .gz：", left)


if __name__ == "__main__":
    main()
