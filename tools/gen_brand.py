#!/usr/bin/env python3
"""生成层见品牌图形与桌面图标。

图形是四片轴测切片：统一 2:1 斜边把平面读成立体，片间露出深蓝缝隙就是「一层层」。
顶面近白、侧厚青、最底一片侧厚橙，四色各管一件事。主体锁在 108dp 画布中央 66dp
安全区里，系统裁成圆、方、圆角都完整。做法对齐 Android Developers 自适应图标规范
与商用解剖 App 的「局部切面」图形语言。

产物：品牌 SVG、五档 PNG、favicon、各密度桌面图标、自适应前景/单色层、验收板。
"""
import sys
from pathlib import Path

import cairosvg
from PIL import Image, ImageDraw, ImageFont, ImageOps

FONT_PATH = "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc"

ROOT = Path(__file__).resolve().parents[1]
BRAND = ROOT / "assets/brand"
RES = ROOT / "app/src/main/res"
WEB = ROOT / "app/src/main/assets"
DOCS = ROOT / "docs"
REVIEW = Path("/data/workspace/层见界面评审")

NAVY = "#0E4C92"
CYAN = "#4F93E8"
WHITE = "#F7F4EC"
ORANGE = "#F5A94E"

# 108dp 画布按 4px/dp 出图；中央 66dp 安全区 = 84 → 348。
CANVAS = 432
N = 4
SLANT = 24          # 顶面斜边高度，水平位移恒为 48（2:1 轴测）
THICK = 16          # 片的侧厚
GAP = 22            # 层间净隙，透出深蓝
STEP = SLANT + THICK + GAP
HEIGHT = (N - 1) * STEP + SLANT + THICK
Y_TOP = (CANVAS - HEIGHT) / 2
X0 = 108            # 四片整体水平居中
DX = 12             # 每往上一层右移一点，像被逐层掀开


def slices(mono: bool = False) -> str:
    out = []
    for i in range(N):
        y = Y_TOP + i * STEP
        d = i * DX
        xl, xr = X0 + d, X0 + 132 + d
        fl, fr = X0 + 48 + d, X0 + 180 + d
        top = f"M{xl} {y} L{xr} {y} L{fr} {y+SLANT} L{fl} {y+SLANT} Z"
        left = f"M{xl} {y} L{fl} {y+SLANT} L{fl} {y+SLANT+THICK} L{xl} {y+THICK} Z"
        front = f"M{fl} {y+SLANT} L{fr} {y+SLANT} L{fr} {y+SLANT+THICK} L{fl} {y+SLANT+THICK} Z"
        if mono:
            out.append(f'<path d="{top}" fill="#FFFFFF"/>')
            out.append(f'<path d="{left}" fill="#FFFFFF" fill-opacity="0.62"/>')
            out.append(f'<path d="{front}" fill="#FFFFFF" fill-opacity="0.40"/>')
        else:
            side = ORANGE if i == N - 1 else CYAN
            out.append(f'<path d="{top}" fill="{WHITE}"/>')
            out.append(f'<path d="{left}" fill="{side}"/>')
            out.append(f'<path d="{front}" fill="{side}"/>')
            out.append(f'<path d="{front}" fill="{NAVY}" fill-opacity="0.28"/>')
    return "\n    ".join(out)


def foreground(mono: bool = False) -> str:
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {CANVAS} {CANVAS}" '
        f'width="{CANVAS}" height="{CANVAS}">\n  <g>\n    {slices(mono)}\n  </g>\n</svg>\n'
    )


def brand_svg(rx: int = 112, size: int = 512) -> str:
    """品牌主图：深蓝圆角底 + 前景按画布比例铺满。"""
    scale = size / CANVAS
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" '
        f'width="{size}" height="{size}">\n'
        f'  <rect width="{size}" height="{size}" rx="{rx}" fill="{NAVY}"/>\n'
        f'  <g transform="scale({scale:.6f})">\n    {slices()}\n  </g>\n</svg>\n'
    )


def svg_to_png(svg: str, box: int) -> Image.Image:
    raw = cairosvg.svg2png(bytestring=svg.encode("utf-8"),
                           output_width=box, output_height=box)
    import io
    return Image.open(io.BytesIO(raw)).convert("RGBA")


def background_png(box: int, round_mask: bool = False, rx_ratio: float = 0) -> Image.Image:
    img = Image.new("RGBA", (box, box), NAVY + "FF")
    if round_mask or rx_ratio:
        mask = Image.new("L", (box * 4, box * 4), 0)
        d = ImageDraw.Draw(mask)
        if round_mask:
            d.ellipse((0, 0, box * 4, box * 4), fill=255)
        else:
            d.rounded_rectangle((0, 0, box * 4, box * 4),
                                radius=int(box * 4 * rx_ratio), fill=255)
        img.putalpha(mask.resize((box, box), Image.LANCZOS))
    return img


def compose(box: int, round_mask: bool = False, rx_ratio: float = 0,
            mono: bool = False) -> Image.Image:
    fg = svg_to_png(foreground(mono), box)
    base = background_png(box, round_mask, rx_ratio)
    return Image.alpha_composite(base, fg)


def write_png(img: Image.Image, path: Path):
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, optimize=True)
    print("写出", path.relative_to(ROOT), img.size)


def build_brand():
    (BRAND / "logo.svg").write_text(brand_svg(), encoding="utf-8")
    (WEB / "favicon.svg").write_text(brand_svg(rx=96, size=512), encoding="utf-8")
    print("写出 SVG 源")

    big = svg_to_png(brand_svg(), 1024)
    for n in (48, 96, 192, 512, 1024):
        write_png(big.resize((n, n), Image.LANCZOS), BRAND / f"logo-{n}.png")

    fav = svg_to_png(brand_svg(rx=96, size=512), 64)
    write_png(fav, BRAND / "favicon.png")
    write_png(fav, DOCS / "favicon.png")
    write_png(big.resize((192, 192), Image.LANCZOS), DOCS / "logo.png")


def build_launcher():
    for folder, dp in (("mipmap-mdpi", 48), ("mipmap-hdpi", 72),
                       ("mipmap-xhdpi", 96), ("mipmap-xxhdpi", 144),
                       ("mipmap-xxxhdpi", 192)):
        write_png(compose(dp), RES / folder / "ic_launcher.png")
        write_png(compose(dp, round_mask=True), RES / folder / "ic_launcher_round.png")

    # 自适应图标：背景纯色、前景与单色层各一张 108dp @4x 透明 PNG。
    write_png(svg_to_png(foreground(), CANVAS),
              RES / "drawable-nodpi/ic_launcher_foreground.png")
    mono = svg_to_png(foreground(mono=True), CANVAS)
    write_png(mono, RES / "drawable-nodpi/ic_launcher_monochrome.png")

    xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>
</adaptive-icon>
"""
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        p = RES / "mipmap-anydpi-v26" / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(xml, encoding="utf-8")
        print("写出", p.relative_to(ROOT))


def build_acceptance_board():
    """一张图看全：大图 / 48dp / 四种遮罩 / 灰度 / 单色层。"""
    REVIEW.mkdir(parents=True, exist_ok=True)
    W = 1200
    board = Image.new("RGB", (W, 900), "#F7F4EC")
    d = ImageDraw.Draw(board)
    title = ImageFont.truetype(FONT_PATH, 26)
    label_font = ImageFont.truetype(FONT_PATH, 18)
    d.text((40, 22), "层见 LOGO · 四片轴测切片 · 验收板", fill="#0E4C92", font=title)
    cells = [
        ("品牌主图 512", lambda: svg_to_png(brand_svg(), 300)),
        ("桌面 48dp（原始像素放大）", lambda: compose(48).resize((192, 192), Image.LANCZOS)),
        ("圆形遮罩", lambda: compose(220, round_mask=True)),
        ("圆角遮罩", lambda: compose(220, rx_ratio=0.22)),
        ("方形遮罩", lambda: compose(220)),
        ("灰度", lambda: ImageOps.grayscale(compose(220).convert("RGB")).convert("RGB")),
        ("单色主题层", lambda: Image.alpha_composite(
            background_png(220), svg_to_png(foreground(mono=True), 220))),
        ("32dp 文件夹（原始像素放大）", lambda: compose(32).resize((160, 160), Image.LANCZOS)),
    ]
    xs = (40, 340, 640, 940)
    ys = (80, 470)
    paper = Image.new("RGB", (280, 280), "#F7F4EC")
    for i, (label, fn) in enumerate(cells):
        x, y = xs[i % 4], ys[i // 4]
        img = fn().convert("RGBA")
        img.thumbnail((260, 260), Image.LANCZOS)
        tile = paper.copy()
        tile.paste(img, ((280 - img.width) // 2, (280 - img.height) // 2), img)
        board.paste(tile, (x, y + 30))
        d.text((x, y + 315), label, fill="#0E4C92", font=label_font)
    for out in (BRAND / "logo-acceptance.png", REVIEW / "LOGO重设计_验收板.png"):
        out.parent.mkdir(parents=True, exist_ok=True)
        board.save(out, optimize=True)
        print("写出验收板", out)


if __name__ == "__main__":
    build_brand()
    build_launcher()
    build_acceptance_board()
    print("品牌图形全部生成完毕")
