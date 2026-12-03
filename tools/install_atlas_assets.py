"""把 human-atlas 构建出的静态站铺进 Android assets 根目录。

上游按站点根路径发布：页面在 /index.html，脚本样式在 /assets/，
索引与 gzip 几何分片在 /models/。Android 侧用 WebViewAssetLoader 把
整个 assets 目录映射成同一个 HTTPS 站点，三处路径原样对齐，源码一行不动。
未压缩的 .bin 由 .bin.gz 在页面里解压还原，安装包只带小的那一份。
"""

import shutil
import sys
from pathlib import Path


def install(dist: Path, assets: Path) -> None:
    shutil.copy(dist / "index.html", assets / "index.html")

    favicon = dist / "favicon.svg"
    if favicon.exists():
        shutil.copy(favicon, assets / favicon.name)

    # 上游把 CC BY 4.0 的完整署名放在站点根目录，随安装包一起分发。
    shutil.copy(dist / "ATTRIBUTION.md", assets / "ATTRIBUTION.md")

    scripts = assets / "assets"
    if scripts.exists():
        shutil.rmtree(scripts)
    scripts.mkdir(parents=True)
    for item in sorted((dist / "assets").iterdir()):
        shutil.copy(item, scripts / item.name)

    models = assets / "models"
    if models.exists():
        shutil.rmtree(models)
    models.mkdir(parents=True)
    shutil.copy(dist / "models" / "atlas.json", models / "atlas.json")
    shards = sorted((dist / "models").glob("*.bin.gz"))
    for shard in shards:
        shutil.copy(shard, models / shard.name)

    sizes = {p.name: p.stat().st_size for p in models.iterdir()}
    print(f"页面 {assets / 'index.html'}")
    print(f"脚本样式 {sum(p.stat().st_size for p in scripts.iterdir()) // 1024} KB")
    print(f"几何分片 {len(shards)} 个，合计 {sum(sizes.values()) // 1024} KB")
    print(f"atlas.json {sizes['atlas.json'] // 1024} KB")


if __name__ == "__main__":
    install(Path(sys.argv[1]), Path(sys.argv[2]))
