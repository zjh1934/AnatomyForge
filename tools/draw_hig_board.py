#!/usr/bin/env python3
"""画一张 HIG 合规验收板：双套色卡、字阶、触控、圆角、动效降级。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc"
OUT = Path("/data/workspace/层见界面评审/HIG合规验收板.png")
OUT2 = Path("/data/workspace/anatomy-forge/assets/brand/hig-board.png")

LIGHT = [("surface", "#F7F4EC"), ("on-surface", "#0E4C92"),
         ("accent", "#0E4C92"), ("signal", "#CE7518"),
         ("danger", "#9E2B23"), ("on-surface-variant", "#5A616B")]
DARK = [("surface", "#12151C"), ("on-surface", "#F7F4EC"),
        ("accent", "#4F93E8"), ("signal", "#F5A94E"),
        ("danger", "#FF9C90"), ("on-surface-variant", "#98A3B3")]
TYPE = [("Large Title", 34), ("Title 1", 28), ("Title 2", 22),
        ("Title 3", 20), ("Body", 17), ("Footnote", 13), ("Caption 2", 11)]

W, H = 1200, 900
img = Image.new("RGB", (W, H), "#F7F4EC")
d = ImageDraw.Draw(img)
f = lambda s: ImageFont.truetype(FONT, s)
d.text((40, 24), "层见 UI · HIG 合规验收板", fill="#0E4C92", font=f(28))
d.text((40, 62), "apple-design-skill · 原则与基础落地到 Android / WebView", fill="#5A616B", font=f(16))


def panel(x, y, w, h, title):
    d.rounded_rectangle((x, y, x + w, y + h), radius=16, fill="#FFFFFF", outline="#D6D0C4")
    d.text((x + 18, y + 14), title, fill="#0E4C92", font=f(19))


def swatches(x, y, rows, title):
    panel(x, y, 350, 330, title)
    yy = y + 56
    for name, color in rows:
        d.rounded_rectangle((x + 18, yy, x + 68, yy + 30), radius=10, fill=color, outline="#5A616B")
        d.text((x + 82, yy + 6), name, fill="#0E4C92", font=f(15))
        d.text((x + 82, yy + 24), color, fill="#5A616B", font=f(13))
        yy += 44


swatches(40, 110, LIGHT, "浅色语义色 · 对比度")
swatches(410, 110, DARK, "暗色语义色 · 跟随系统")

panel(780, 110, 380, 330, "字阶 sp · 随 fontScale 放大")
yy = 158
for name, size in TYPE:
    d.text((800, yy), name, fill="#0E4C92", font=f(15))
    d.text((960, yy - 4), "一层层看清楚" if size >= 17 else "层见", fill="#0E4C92", font=f(min(size, 30)))
    d.text((1140, yy), str(size), fill="#0E4C92", font=f(15))
    yy += 40

panel(40, 470, 350, 340, "触控与栅格")
lines = ["默认触控 48dp / 44px", "硬下限 28dp / 28px", "分组行高 ≥56dp",
         "8pt 栅格：4 / 8 / 12 / 16 / 24 / 32", "圆角只留 10 / 14 / 16 / 50",
         "安全区 WindowInsets.safeDrawing", "env(safe-area-inset-*) + 兜底"]
yy = 520
for s in lines:
    d.text((60, yy), "• " + s, fill="#0E4C92", font=f(16)); yy += 38

panel(410, 470, 350, 340, "颜色不单独表意")
lines = ["剖面三轴：X 实线 / Y 虚线 / Z 点线", "影像窗位：▢ ▤ ◐ ▚ + 文字",
         "对错：✓ / ✕ 图标 + 文字", "星标：文字状态 + 5.08:1 灰",
         "删除：独立红 #9E2B23", "层级标尺：序号 + 名称"]
yy = 520
for s in lines:
    d.text((430, yy), "• " + s, fill="#0E4C92", font=f(16)); yy += 38

panel(780, 470, 380, 340, "对比度实测 · WCAG")
lines = ["钴蓝 #0E4C92 / 米白 7.74:1", "白字压钴蓝 8.51:1（纯白）",
         "赭橙 #CE7518 / 图形 3:1 口径", "次要文字 #5A616B 5.69:1",
         "钴蓝 #0E4C92 / 白 8.51:1", "暗色主色 #4F93E8 6.06:1",
         "暗色橙 #F5A94E / #1B202A"]
yy = 520
for s in lines:
    d.text((800, yy), "• " + s, fill="#0E4C92", font=f(16)); yy += 38

d.text((40, 836), "动效 320ms cubic-bezier(.2,0,0,1) · reduced-motion 降 120ms 淡入 · reduced-transparency 去玻璃 · 玻璃只在浮动功能层",
       fill="#5A616B", font=f(15))
d.text((40, 866), "移除件：画布右下旋转罗盘；签名件：左侧 3dp 层深标尺（四段可点，真调层级 API）",
       fill="#5A616B", font=f(15))
for out in (OUT, OUT2):
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, optimize=True)
    print("写出", out)
