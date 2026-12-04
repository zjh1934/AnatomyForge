"""照着 Compose 源码把每个界面画成带手机外壳的示意图。

画布上的标题、卡片、按钮、页签顺序逐条对着 feature/** 与 app/** 的源码写，
配色用当前工程 MaterialTheme 的默认浅色方案，数据用 assets 里的真实词表条目。
图是画出来的示意，不是真机截图；给评审看信息层级、文案与代码是否对得上。

运行：python3 tools/draw_review_screens.py /data/workspace/层见界面评审
"""

import json
import math
import os
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc"
_cache = {}


def font(size):
    if size not in _cache:
        _cache[size] = ImageFont.truetype(FONT, size)
    return _cache[size]


W, H = 430, 930
SX0, SX1, SY0, SY1 = 23, 407, 34, 886
CX0, CX1 = 36, 394
TOP_Y, CONTENT_Y, NAV_Y = 84, 142, 802

INK = "#16324F"
MUTED = "#5A6B7D"
PRIMARY = "#0F2742"
ON_PRIMARY = "#FFFFFF"
PRIMARY_CONTAINER = "#D7E8F2"
SECONDARY_CONTAINER = "#E7ECF1"
TERTIARY_CONTAINER = "#FBE4CF"
SURFACE = "#FFFFFF"
SURFACE_VARIANT = "#E7ECF1"
OUTLINE = "#5A6B7D"
CARD = "#FFFFFF"
BG = "#F2F7FB"
SHELL = "#20293A"
SHELL_EDGE = "#0B1220"
NAVY = "#0F2742"
CYAN = "#097A71"
ORANGE = "#A8540A"


def tw(d, s, f):
    return d.textlength(s, font=f)


def text(d, x, y, s, size=14, color=INK, bold=False, anchor=None):
    d.text((x, y), s, font=font(size), fill=color, anchor=anchor)


def wrap(d, x, y, s, size, max_w, color=INK, line_h=None, max_lines=4):
    f = font(size)
    line_h = line_h or size + 6
    line, lines = "", []
    for ch in s:
        if tw(d, line + ch, f) > max_w and line:
            lines.append(line)
            line = ch
            if len(lines) >= max_lines:
                break
        else:
            line += ch
    if line and len(lines) < max_lines:
        lines.append(line)
    for i, ln in enumerate(lines):
        text(d, x, y + i * line_h, ln, size, color)
    return y + len(lines) * line_h


def rrect(d, box, r, fill, outline=None, width=1):
    # 圆角只留 10/14/16/50 四档，所有旧半径就近收敛。
    r = min((10, 14, 16, 50), key=lambda v: abs(v - r))
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


def card(d, x, y, w, h, fill=CARD, outline=None):
    rrect(d, (x, y, x + w, y + h), 14, fill, outline)


def button(d, x, y, w, h, label, filled=True, size=14):
    h = max(h, 44)  # 触控下限 44px，画出来的按钮不能比真机可点区矮
    fill = PRIMARY if filled else SURFACE
    fg = ON_PRIMARY if filled else PRIMARY
    rrect(d, (x, y, x + w, y + h), h // 2, fill, None if filled else OUTLINE)
    f = font(size)
    text(d, x + w / 2, y + h / 2 - size * 0.62, label, size, fg)


def chip(d, x, y, label, selected=False, size=13):
    f = font(size)
    w = tw(d, label, f) + 30
    h = 34
    rrect(d, (x, y, x + w, y + h), 17,
          SECONDARY_CONTAINER if selected else SURFACE,
          CYAN if selected else OUTLINE)
    text(d, x + w / 2, y + h / 2 - size * 0.62, label, size,
         INK if selected else MUTED)
    return w


def field(d, x, y, w, label, value="", h=58, trailing=None):
    rrect(d, (x, y, x + w, y + h), 6, SURFACE, OUTLINE)
    text(d, x + 12, y + 6, label, 11, PRIMARY)
    text(d, x + 12, y + 26, value or "············", 14, INK if value else MUTED)
    if trailing:
        text(d, x + w - 12, y + 26, trailing, 12, PRIMARY, anchor="ra")


def topbar(d, title, back=False, star=False, actions=0):
    text(d, CX0 + (34 if back else 0), TOP_Y + 14, title, 21, INK)
    if back:
        d.line((CX0 + 4, TOP_Y + 28, CX0 + 18, TOP_Y + 14, CX0 + 4, TOP_Y), fill=INK, width=2)
    if star:
        star_points(d, CX1 - 16, TOP_Y + 25, 10, PRIMARY)
    if actions:
        d.ellipse((CX1 - 46, TOP_Y + 14, CX1 - 30, TOP_Y + 30), outline=INK, width=2)
        d.line((CX1 - 30, TOP_Y + 30, CX1 - 22, TOP_Y + 38), fill=INK, width=2)


def star_points(d, cx, cy, r, color):
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * 0.45
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    d.polygon(pts, fill=color)


TABS = ["今天", "图谱", "3D", "练习", "收藏", "我的"]


def navbar(d, selected, show_all_labels=True):
    d.line((SX0, NAV_Y, SX1, NAV_Y), fill=SURFACE_VARIANT, width=2)
    slot = (SX1 - SX0) / 6
    for i, name in enumerate(TABS):
        cx = SX0 + slot * (i + 0.5)
        active = i == selected
        col = PRIMARY if active else MUTED
        rrect(d, (cx - 17, NAV_Y + 8, cx + 17, NAV_Y + 42), 16,
              SECONDARY_CONTAINER if active else SURFACE)
        glyph(d, cx, NAV_Y + 25, i, col)
        # 源码按官方默认：六个页签都带文字，选中项另有底色指示
        if active or show_all_labels:
            text(d, cx, NAV_Y + 44, name, 11, col, anchor="ma")
    rrect(d, (SX0 + 138, SY1 - 12, SX1 - 138, SY1 - 7), 3, INK)


def glyph(d, cx, cy, i, col):
    if i == 0:  # 家
        d.polygon([(cx - 9, cy), (cx, cy - 9), (cx + 9, cy)], outline=col)
        d.rectangle((cx - 7, cy, cx + 7, cy + 9), outline=col)
    elif i == 1:  # 放大镜
        d.ellipse((cx - 8, cy - 8, cx + 5, cy + 5), outline=col, width=2)
        d.line((cx + 5, cy + 5, cx + 10, cy + 10), fill=col, width=2)
    elif i == 2:  # 定位
        d.ellipse((cx - 9, cy - 9, cx + 9, cy + 9), outline=col, width=2)
        d.ellipse((cx - 3, cy - 3, cx + 3, cy + 3), fill=col)
    elif i == 3:  # 笔
        d.line((cx - 9, cy + 9, cx + 6, cy - 9), fill=col, width=3)
        d.line((cx - 9, cy + 9, cx - 5, cy + 5), fill=col, width=2)
    elif i == 4:
        star_points(d, cx, cy, 10, col)
    else:  # 齿轮
        d.ellipse((cx - 8, cy - 8, cx + 8, cy + 8), outline=col, width=2)
        d.ellipse((cx - 3, cy - 3, cx + 3, cy + 3), fill=col)


def phone(title, note=""):
    img = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(img)
    rrect(d, (15, 30, 415, 890), 46, SHELL, SHELL_EDGE, 2)
    rrect(d, (SX0, SY0, SX1, SY1), 38, SURFACE)
    text(d, 24, 8, title, 15, NAVY)
    if note:
        text(d, 406, 9, note, 11, MUTED, anchor="ra")
    # 状态栏
    text(d, SX0 + 18, SY0 + 12, "13:40", 13, INK)
    text(d, SX1 - 18, SY0 + 12, "5G  ▮▮▮  87%", 11, INK, anchor="ra")
    d.ellipse((W / 2 - 7, SY0 + 8, W / 2 + 7, SY0 + 22), fill=SHELL_EDGE)
    d.line((SX0 + 10, TOP_Y - 4, SX1 - 10, TOP_Y - 4), fill="#F2EDF7", width=1)
    return img, d


def label_chip(d, x, y, s, size=11):
    f = font(size)
    w = tw(d, s, f) + 20
    rrect(d, (x, y, x + w, y + 24), 12, SECONDARY_CONTAINER)
    text(d, x + 10, y + 5, s, size, INK)
    return w


def body_figure(d, box, accent=CYAN, dots=False, bg="#0C1B2A", line="#D8E6EF"):
    """按离线查看器的姿态画一个简化人体；纸底时整套线条跟着反色。"""
    x0, y0, x1, y1 = box
    cx = (x0 + x1) / 2
    faint = "#8FA6B8" if bg == "#0C1B2A" else "#7A7568"
    rrect(d, box, 12, bg)
    head_r = (x1 - x0) * 0.085
    d.ellipse((cx - head_r, y0 + 22, cx + head_r, y0 + 22 + head_r * 2.1),
              outline=line, width=2)
    neck = y0 + 22 + head_r * 2.1
    d.line((cx, neck, cx, neck + 14), fill=line, width=2)
    shoulder = neck + 16
    d.line((cx - 52, shoulder, cx + 52, shoulder), fill=accent, width=3)
    d.line((cx - 52, shoulder, cx - 40, shoulder + 92), fill=line, width=3)
    d.line((cx + 52, shoulder, cx + 40, shoulder + 92), fill=line, width=3)
    d.rounded_rectangle((cx - 38, shoulder, cx + 38, shoulder + 132), radius=22,
                        outline=line, width=2)
    d.line((cx - 38, shoulder + 132, cx - 30, y1 - 26), fill=line, width=3)
    d.line((cx + 38, shoulder + 132, cx + 30, y1 - 26), fill=line, width=3)
    d.ellipse((cx - 16, shoulder + 34, cx + 16, shoulder + 66), outline=ORANGE, width=2)
    if dots:
        for px, py in ((cx - 40, shoulder + 92), (cx + 40, shoulder + 92),
                       (cx - 30, y1 - 40), (cx + 30, y1 - 40),
                       (cx, shoulder + 20), (cx - 12, y0 + 22 + head_r)):
            d.ellipse((px - 4, py - 4, px + 4, py + 4), fill=ORANGE)
    text(d, x0 + 12, y1 - 20, "人体网格示意", 10, faint)


def save(img, outdir, name):
    p = Path(outdir) / name
    img.save(p)
    return p


# ---------- 各界面 ----------

def first_run(outdir):
    img, d = phone("① 首启引导 · FirstRunScreen", "按源码绘制")
    rrect(d, (W / 2 - 48, 220, W / 2 + 48, 316), 20, NAVY)
    d.ellipse((W / 2 - 22, 240, W / 2 + 22, 284), outline=CYAN, width=3)
    d.line((W / 2 - 34, 296, W / 2 + 34, 296), fill=ORANGE, width=3)
    text(d, W / 2, 336, "层见", 30, INK, anchor="ma")
    wrap(d, 64, 382,
         "填一个 GitHub 令牌，运行日志会每 15 分钟自动送到仓库，随时能翻看、查问题、安排后面的开发。",
         15, 300, INK, 24)
    field(d, 56, 470, 318, "GitHub 令牌", trailing="显示")
    button(d, 56, 548, 318, 48, "开启自动上传")
    text(d, W / 2, 612, "先跳过，日志只存本机", 14, PRIMARY, anchor="ma")
    wrap(d, 64, 650, "令牌保存在系统加密存储里，日志正文只记运行事件与设备信息。",
         12, 300, MUTED, 18)
    return save(img, outdir, "01_首启引导.png")


def home(outdir):
    img, d = phone("② 今天 · HomeScreen", "按源码绘制")
    topbar(d, "今天 · 层见")
    text(d, CX0, CONTENT_Y, "一层层看清楚人体，今天从哪儿开始都行", 13, MUTED)
    y = CONTENT_Y + 28
    for (a, b), (c, e) in [(("今天答题", "0 道"), ("连续学习", "0 天")),
                            (("收藏", "0 个"), ("待复习", "0 题"))]:
        for x, (lab, val) in ((CX0, (a, b)), (CX0 + 182, (c, e))):
            card(d, x, y, 176, 74, SECONDARY_CONTAINER)
            text(d, x + 14, y + 12, lab, 12, MUTED)
            text(d, x + 14, y + 32, val, 24, INK)
        y += 84
    text(d, CX0, y, "一共看过 0 个条目", 12, MUTED)
    y += 26
    card(d, CX0, y, 358, 112, PRIMARY_CONTAINER)
    text(d, CX0 + 16, y + 12, "今天认识一个", 12, MUTED)
    text(d, CX0 + 16, y + 32, "颅骨", 22, INK)
    text(d, CX0 + 16, y + 60, "Skull", 13, INK)
    wrap(d, CX0 + 16, y + 80, "运动系统 · 点开看详情", 12, 320, MUTED, 18, 1)
    y += 124
    button(d, CX0, y, 175, 40, "随堂十题", True)
    button(d, CX0 + 183, y, 175, 40, "错题重练", False)
    y += 48
    for i, lab in enumerate(("十二系统", "搜结构", "3D 人体")):
        button(d, CX0 + i * 120, y, 112, 38, lab, False, 12)
    y += 46
    button(d, CX0, y, 358, 40, "看学习报告 · 三十天与十二系统", False, 13)
    y += 52
    text(d, CX0, y, "按系统练", 17, INK)
    y += 30
    x = CX0
    for name in ("运动系统", "消化系统", "呼吸系统", "循环系统"):
        w = tw(d, name, font(12)) + 24
        if x + w > CX1:
            break
        card(d, x, y, w, 32, CARD, OUTLINE)
        text(d, x + 12, y + 8, name, 12, INK)
        x += w + 8
    y += 44
    text(d, CX0, y, "最近看过的", 17, INK)
    wrap(d, CX0, y + 28, "点开一个结构，这里就会留下记录", 12, 320, MUTED, 18, 1)
    navbar(d, 0)
    return save(img, outdir, "02_今天.png")


def atlas(outdir):
    img, d = phone("③ 图谱 · AtlasScreen", "按源码绘制")
    topbar(d, "图谱 · 十二系统", actions=2)
    y = CONTENT_Y + 4
    systems = ["运动系统", "消化系统", "呼吸系统", "循环系统",
               "泌尿系统", "神经系统", "内分泌系统", "生殖系统",
               "感觉器官", "淋巴与免疫", "皮肤与附属器", "腹膜与体腔"]
    ens = ["Locomotor system", "Digestive system", "Respiratory system", "Circulatory system",
           "Urinary system", "Nervous system", "Endocrine system", "Reproductive system",
           "Sensory organs", "Lymphatic & immune", "Integumentary system", "Peritoneum & cavities"]
    for i in range(6):
        for j in range(2):
            k = i * 2 + j
            x = CX0 + j * 182
            card(d, x, y, 176, 86, SECONDARY_CONTAINER)
            text(d, x + 12, y + 10, systems[k], 15, INK)
            wrap(d, x + 12, y + 34, ens[k], 10, 152, MUTED, 14, 1)
            text(d, x + 12, y + 60, "8 个结构", 11, MUTED)
        y += 94
    card(d, CX0, y, 358, 92, PRIMARY_CONTAINER)
    text(d, CX0 + 16, y + 12, "经络穴位", 17, INK)
    text(d, CX0 + 16, y + 38, "十四经 · 124 个常用穴", 13, INK)
    wrap(d, CX0 + 16, y + 60, "按经脉分组，搜穴名、国际代码或部位都能找到", 11, 326, MUTED, 16, 1)
    navbar(d, 1)
    return save(img, outdir, "03_图谱.png")


def meridian(outdir):
    img, d = phone("④ 经络穴位 · MeridianScreen", "按源码绘制")
    topbar(d, "经络穴位 · 十四经")
    field(d, CX0, CONTENT_Y, 358, "搜穴名、国际代码或经脉名", "足三里", h=56)
    wrap(d, CX0, CONTENT_Y + 64,
         "124 个常用穴，按 WHO 标准十四经分组；点开看归经与定位，也能收藏写笔记",
         11, 340, MUTED, 16, 2)
    y = CONTENT_Y + 104
    rrect(d, (CX0, y, CX1, y + 28), 0, SURFACE)
    text(d, CX0, y + 6, "手太阴肺经 · 11 穴", 14, INK)
    y += 32
    rows = [("中府", "LU1 Zhongfu", "手太阴肺经 · 胸前壁外上方"),
            ("云门", "LU2 Yunmen", "手太阴肺经 · 锁骨下窝凹陷中"),
            ("尺泽", "LU5 Chize", "手太阴肺经 · 肘横纹中")]
    for zh, en, note in rows:
        card(d, CX0, y, 358, 66, CARD, OUTLINE)
        text(d, CX0 + 12, y + 8, zh, 17, INK)
        text(d, CX1 - 12, y + 10, "LU1" if zh == "中府" else en.split()[0], 12, MUTED, anchor="ra")
        text(d, CX0 + 12, y + 32, en, 11, MUTED)
        text(d, CX0 + 12, y + 48, note, 11, MUTED)
        y += 74
    rrect(d, (CX0, y, CX1, y + 28), 0, SURFACE)
    text(d, CX0, y + 6, "手阳明大肠经 · 20 穴", 14, INK)
    navbar(d, 1)
    return save(img, outdir, "04_经络穴位.png")


SHORT_LABELS = ["在线", "全量", "穴位", "剖面", "影像"]
FULL_LABELS = ["在线全量", "离线全量", "离线穴位", "三轴剖面", "影像对照"]
BRIEFS = {
    "在线全量": "云端全量 · 自动使用本机全量",
    "离线全量": "装包自带 · 断网可用",
    "离线穴位": "穴位专用 · 一直能开",
    "三轴剖面": "横矢冠三切面 · 实心断面",
    "影像对照": "96 层真 CT · 滑到哪层，剖面切到哪层",
}
VIEW_TOP = 186
VIEW_BOTTOM = 790


def mode_segments(d, mode):
    """四档等宽分段，末项不会被屏幕边缘裁掉。"""
    gap, pad = 5, 10
    cw = (CX1 - CX0 - 2 * pad - 4 * gap) / 5
    x = CX0 + pad
    for short, full in zip(SHORT_LABELS, FULL_LABELS):
        on = full == mode
        rrect(d, (x, CONTENT_Y, x + cw, CONTENT_Y + 34), 17,
              PRIMARY if on else SURFACE,
              PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, x + cw / 2 - 14, CONTENT_Y + 9, short, 12,
             ON_PRIMARY if on else MUTED, bold=on)
        x += cw + gap


def hud_pill(d, cx, y, label):
    """画布内文字统一走半透明胶囊背板，不再裸压模型。"""
    w = tw(d, label, font(11)) + 24
    rrect(d, (cx - w / 2, y, cx + w / 2, y + 28), 14, "#12263D", "#2D4A63")
    text(d, cx - w / 2 + 12, y + 7, label, 11, "#EAF4FA")


def tool_band(d, labels, selected=-1):
    """一条半透明窄带贴在视口下缘，不占流式高度。"""
    y = 742
    rrect(d, (CX0 + 2, y, CX1 - 2, y + 44), 22, "#FDFCFF", OUTLINE)
    gap, pad = 4, 6
    cw = (CX1 - CX0 - 4 - 2 * pad - 3 * gap) / 4
    x = CX0 + 2 + pad
    for i, lab in enumerate(labels):
        on = i == selected
        rrect(d, (x, y + 5, x + cw, y + 39), 17,
              PRIMARY if on else SURFACE,
              PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, x + cw / 2 - 14, y + 14, lab, 11, ON_PRIMARY if on else MUTED, bold=on)
        x += cw + gap


def problem_card(d):
    """全页只有这一处承载状态：一句人话、两个出路。"""
    y = 408
    card(d, CX0 + 16, y, 326, 136, SURFACE, OUTLINE)
    text(d, CX0 + 30, y + 16, "模型没加载出来", 15, INK, bold=True)
    wrap(d, CX0 + 30, y + 44,
         "这档的几何还没准备好，重一次就好；也可以先用离线穴位看着。",
         11, 298, MUTED, 16, 2)
    button(d, CX0 + 30, y + 90, 140, 34, "重新加载", True, 12)
    button(d, CX0 + 182, y + 90, 140, 34, "用离线穴位", False, 12)


def brief_pill(d, label):
    """档位说明收进画布左上，不再占流式行。"""
    w = tw(d, label, font(11)) + 22
    rrect(d, (CX0 + 8, VIEW_TOP + 10, CX0 + 8 + w, VIEW_TOP + 38), 14,
          "#FDFCFF", OUTLINE)
    text(d, CX0 + 19, VIEW_TOP + 17, label, 11, MUTED)


def notice_pill(d, cx, y, label):
    """顶部胶囊带「不再提醒」，点一次就永久收起。"""
    w = tw(d, label, font(11)) + 96
    rrect(d, (cx - w / 2, y, cx + w / 2, y + 30), 15, "#FDFCFF", OUTLINE)
    text(d, cx - w / 2 + 12, y + 8, label, 11, INK)
    text(d, cx + w / 2 - 74, y + 8, "不再提醒", 11, PRIMARY)


def rail_buttons(d, selected=-1, labels=None):
    """右侧四枚圆钮，影像档换成 复位 / 十字 / 全屏 / 来源。"""
    labs = labels or ("复位", "自转", "全屏", "底色")
    x, y = CX1 - 50, 296
    rrect(d, (x - 6, y - 8, x + 46, y + 4 * 48 + 6), 22, "#FDFCFF", OUTLINE)
    for i, lab in enumerate(labs):
        top = y + i * 48
        on = i == selected
        rrect(d, (x, top, x + 40, top + 40), 20,
              PRIMARY if on else SURFACE,
              PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, x + 8, top + 14, lab, 11, ON_PRIMARY if on else MUTED, bold=on)


def ai_ball(d):
    """右下角橙色 AI 球，先做出壳，不进菜单。"""
    x, y = CX1 - 72, 566
    d.ellipse((x, y, x + 56, y + 56), fill=ORANGE, outline="#FFB067", width=2)
    text(d, x + 14, y + 18, "AI", 16, "#FFFFFF", bold=True)


def immersive_exit(d):
    """沉浸态只剩左下角一枚退出钮。"""
    rrect(d, (CX0 + 16, 716, CX0 + 104, 748), 16, PRIMARY, PRIMARY)
    text(d, CX0 + 30, 726, "退出全屏", 11, ON_PRIMARY, bold=True)


def canvas_panel(d, bg="paper", fps="30", tunable=True):
    """画布面板：三段底色 + 自动/30/60 帧率，全量档如实说明沿用上游。"""
    py = 546
    card(d, CX0 + 8, py, 342, 146, SURFACE, OUTLINE)
    text(d, CX0 + 22, py + 10, "画布", 12, INK, bold=True)
    text(d, CX1 - 30, py + 10, "✕", 14, MUTED)
    if not tunable:
        wrap(d, CX0 + 22, py + 38, "在线与全量档沿用上游底色，剖面与穴位档可切墨 / 灰 / 纸。",
             11, 300, MUTED, 16, 2)
        return
    text(d, CX0 + 22, py + 34, "底色", 11, MUTED)
    for i, (lab, key) in enumerate((("墨", "ink"), ("灰", "gray"), ("纸", "paper"))):
        bx = CX0 + 22 + i * 106
        on = key == bg
        rrect(d, (bx, py + 52, bx + 96, py + 82), 15,
              PRIMARY if on else SURFACE, PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, bx + 38, py + 61, lab, 11, ON_PRIMARY if on else MUTED, bold=on)
    text(d, CX0 + 22, py + 88, "帧率", 11, MUTED)
    for i, (lab, key) in enumerate((("自动", "auto"), ("30", "30"), ("60", "60"))):
        bx = CX0 + 22 + i * 106
        on = key == fps
        rrect(d, (bx, py + 104, bx + 96, py + 134), 15,
              PRIMARY if on else SURFACE, PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, bx + 30, py + 113, lab, 11, ON_PRIMARY if on else MUTED, bold=on)


def tips_card(d):
    """首次进 3D 教一次高级手势，带 ✕，下方留呼吸带。"""
    y = 654
    card(d, CX0 + 8, y, 342, 60, SURFACE, OUTLINE)
    text(d, CX0 + 22, y + 9, "小技巧", 12, INK, bold=True)
    text(d, CX0 + 22, y + 30, "双击任意结构，即可将它设为旋转中心", 11, MUTED)
    text(d, CX1 - 26, y + 20, "✕", 14, MUTED)


def tips_screen(outdir):
    img, d = phone("⑤ 3D · 首次进入的可关闭引导", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "离线全量")
    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM), accent=CYAN)
    cx = (CX0 + CX1) / 2
    rail_buttons(d)
    ai_ball(d)
    tool_band(d, ["骨骼", "+肌肉", "+血管", "全部"])
    notice_pill(d, cx, VIEW_TOP + 48, "上游站连上了再看，已经回到装包里的全量")
    tips_card(d)
    navbar(d, 2)
    return save(img, outdir, "05_3D_可关闭引导.png")


def immersive_screen(outdir):
    img, d = phone("⑤ 3D · 全屏沉浸态", "按源码绘制")
    # 顶栏、分段行、说明、工具带与所有提示都收走，六 tab 仍在。
    body_figure(d, (CX0, CONTENT_Y - 8, CX1, VIEW_BOTTOM), accent=CYAN)
    immersive_exit(d)
    navbar(d, 2)
    return save(img, outdir, "05_3D_全屏沉浸.png")


def viewer(outdir, mode, name, note="", dots=False, acu=False,
           offline_warning=False, fallback_note=False, problem=False, tips=False):
    img, d = phone(name, "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, mode)

    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM),
                accent=CYAN if not acu else ORANGE, dots=dots)
    cx = (CX0 + CX1) / 2
    has_notice = offline_warning or fallback_note
    if not has_notice:
        brief_pill(d, BRIEFS[mode])
    rail_buttons(d)
    ai_ball(d)
    hud_pill(d, cx, VIEW_TOP + 48,
             "人体与 124 个穴位已就绪" if acu else "2234 个结构已就绪")
    if not has_notice:
        hud_pill(d, cx, VIEW_TOP + 84,
                 "单指转 · 双指缩放 · 点亮穴位看名字" if acu else "单指转 · 双指缩放 · 点结构看名字")

    if mode == "离线全量" and not problem:
        rrect(d, (CX0 + 10, VIEW_TOP + 92, CX0 + 120, VIEW_TOP + 122), 8, "#13263B", "#2D4A63")
        text(d, CX0 + 20, VIEW_TOP + 100, "人体图谱 3D", 11, "#EAF4F8")
        for i, sysname in enumerate(("骨骼", "肌肉", "心脏", "动脉", "神经系统")):
            d.ellipse((CX0 + 14, VIEW_TOP + 136 + i * 22, CX0 + 22, VIEW_TOP + 144 + i * 22),
                      fill=("#E2D9BA", "#A85B50", "#B96760", "#C05245", "#D8B565")[i])
            text(d, CX0 + 28, VIEW_TOP + 132 + i * 22, sysname, 11, "#DCEBF2")
        rrect(d, (CX1 - 112, VIEW_TOP + 92, CX1 - 10, VIEW_TOP + 122), 8, "#13263B", "#2D4A63")
        text(d, CX1 - 104, VIEW_TOP + 100, "查找结构", 11, "#EAF4F8")
        rrect(d, (CX0 + 10, 690, CX1 - 10, 724), 16, "#13263B", "#2D4A63")
        text(d, CX0 + 22, 698, "展开人体", 11, "#EAF4F8")
        d.line((CX0 + 100, 712, CX1 - 60, 712), fill="#3E6280", width=3)
        d.ellipse((CX0 + 100, 706, CX0 + 112, 718), fill=CYAN)

    if mode == "离线全量":
        tool_band(d, ["骨骼", "+肌肉", "+血管", "全部"])

    if acu and not problem:
        card(d, CX0 + 10, 652, 210, 60, "#13263B", "#2D4A63")
        text(d, CX0 + 22, 660, "足三里 · ST36", 13, "#EAF4F8")
        text(d, CX0 + 22, 684, "足阳明胃经 · 教学定位", 11, "#9FB6C6")
        tool_band(d, ["穴位", "半透明", "旋转", "复位"], selected=0)

    if offline_warning:
        notice_pill(d, cx, VIEW_TOP + 122, "当前没网，在线这档先收着；点「全量」照样能看")
    if fallback_note:
        notice_pill(d, cx, VIEW_TOP + 122, "上游站连上了再看，已经回到装包里的全量")
    if tips:
        tips_card(d)
    if problem:
        problem_card(d)

    navbar(d, 2)
    suffix = "_断网" if offline_warning else ("_自动回落" if fallback_note else
             ("_错误态" if problem else ("_首次引导" if tips else "")))
    return save(img, outdir, f"05_3D_{mode}{suffix}.png")


def section_screen(outdir):
    img, d = phone("⑤ 3D · 三轴剖面切面展开", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "三轴剖面")

    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM), accent=CYAN)
    cx = (CX0 + CX1) / 2
    brief_pill(d, BRIEFS["三轴剖面"])
    rail_buttons(d)
    ai_ball(d)
    cut_y = VIEW_TOP + 180
    d.line((CX0 + 16, cut_y, CX1 - 16, cut_y), fill=ORANGE, width=3)
    d.ellipse((cx - 54, cut_y - 16, cx + 54, cut_y + 16),
              fill=ORANGE, outline="#FFD9AE", width=2)
    d.ellipse((cx - 18, cut_y - 8, cx + 18, cut_y + 8), fill="#B75D1F")
    hud_pill(d, cx, VIEW_TOP + 48, "2234 个结构已就绪")
    hud_pill(d, cx, VIEW_TOP + 84, "点「切面」选一根轴拖 · 点结构看名字")
    card(d, CX0 + 10, 444, 210, 48, "#13263B", "#2D4A63")
    text(d, CX0 + 22, 452, "颅骨 · Skull", 12, "#EAF4F8")
    text(d, CX0 + 22, 472, "骨骼系统 · 点结构定位", 10, "#9FB6C6")

    # 切面面板：文字标签切轴，一次只露一根滑杆，三轴数值都留着。
    py = 566
    card(d, CX0 + 8, py, 342, 150, SURFACE, OUTLINE)
    for i, (lab, key) in enumerate((("横断", "y"), ("矢状", "x"), ("冠状", "z"))):
        bx = CX0 + 20 + i * 108
        on = key == "y"
        rrect(d, (bx, py + 10, bx + 98, py + 42), 16,
              PRIMARY if on else SURFACE, PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, bx + 36, py + 20, lab, 11, ON_PRIMARY if on else MUTED, bold=on)
    bx, ex, yy = CX0 + 22, CX1 - 58, py + 72
    d.line((bx, yy + 8, ex, yy + 8), fill=OUTLINE, width=4)
    px = bx + (ex - bx) * 0.46
    d.line((bx, yy + 8, px, yy + 8), fill=PRIMARY, width=4)
    d.ellipse((px - 7, yy + 1, px + 7, yy + 15), fill=PRIMARY)
    text(d, CX1 - 48, yy, "46%", 10, MUTED)
    button(d, CX0 + 20, py + 104, 310, 30, "三面复位", False, 12)

    tool_band(d, ["切面", "视角", "透视", "复位"], selected=0)
    navbar(d, 2)
    return save(img, outdir, "05_3D_三轴剖面.png")


def canvas_screen(outdir):
    img, d = phone("⑤ 3D · 画布底色与帧率", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "三轴剖面")
    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM), accent=CYAN,
                bg="#F2F0EB", line="#5A5548")
    cx = (CX0 + CX1) / 2
    brief_pill(d, BRIEFS["三轴剖面"])
    rail_buttons(d, selected=3)
    hud_pill(d, cx, VIEW_TOP + 48, "2234 个结构已就绪")
    canvas_panel(d, bg="paper", fps="30")
    tool_band(d, ["切面", "视角", "透视", "复位"])
    navbar(d, 2)
    return save(img, outdir, "05_3D_画布底色三段.png")


def skeleton_screen(outdir):
    img, d = phone("⑤ 3D · 默认骨骼锚与递增加法", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "离线全量")
    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM), accent=CYAN)
    cx = (CX0 + CX1) / 2
    brief_pill(d, BRIEFS["离线全量"])
    rail_buttons(d)
    ai_ball(d)
    hud_pill(d, cx, VIEW_TOP + 48, "默认骨骼锚 · 14 个系统收敛到 1 个")

    # 系统列表：只有骨骼勾上，其余留空，对应注入桥点「全部隐藏」再只看骨骼。
    rrect(d, (CX0 + 10, VIEW_TOP + 92, CX0 + 148, VIEW_TOP + 262), 8,
          "#13263B", "#2D4A63")
    text(d, CX0 + 20, VIEW_TOP + 100, "系统", 11, "#EAF4F8")
    for i, sysname in enumerate(("骨骼 296", "肌肉 402", "心脏 23", "动脉 639", "神经系统 139")):
        yy = VIEW_TOP + 124 + i * 26
        if i == 0:
            rrect(d, (CX0 + 16, yy, CX0 + 28, yy + 12), 3, CYAN, CYAN)
            text(d, CX0 + 34, yy - 2, sysname, 11, "#EAF4F8", bold=True)
        else:
            rrect(d, (CX0 + 16, yy, CX0 + 28, yy + 12), 3, "#13263B", "#5A7186")
            text(d, CX0 + 34, yy - 2, sysname, 11, "#9FB6C6")
    tool_band(d, ["骨骼", "+肌肉", "+血管", "全部"])
    navbar(d, 2)
    return save(img, outdir, "05_3D_默认骨骼锚.png")


IMAGING_LABELS = ("复位", "十字", "全屏", "来源")


def ct_slice(d, box, abdominal=True):
    """按影像页源码画的横断面示意：体表、脏器、椎体与肋骨弧线。"""
    x0, y0, x1, y1 = box
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    d.rectangle(box, fill="#080C10")
    d.ellipse((cx - 132, cy - 116, cx + 132, cy + 116), fill="#4C5258",
              outline="#9AA2A8", width=2)
    d.ellipse((cx - 120, cy - 104, cx + 120, cy + 104), outline="#6C7378", width=7)
    if abdominal:
        d.ellipse((cx - 108, cy - 86, cx + 18, cy + 52), fill="#767C80",
                  outline="#A8AFB2", width=2)
        d.ellipse((cx + 30, cy - 60, cx + 104, cy + 32), fill="#5E656A",
                  outline="#8E959A", width=2)
        d.ellipse((cx - 26, cy + 34, cx + 26, cy + 86), fill="#B9BFC2",
                  outline="#E2E6E8", width=2)
        d.ellipse((cx - 13, cy + 48, cx + 13, cy + 72), fill="#5A6166")
    else:
        for s in (-1, 1):
            d.ellipse((cx + s * 40 - 46, cy - 76, cx + s * 40 + 46, cy + 50),
                      fill="#252B30", outline="#6C7378", width=2)
        d.ellipse((cx - 24, cy - 34, cx + 24, cy + 44), fill="#8A9094",
                  outline="#C6CBCE", width=2)
        d.ellipse((cx - 24, cy + 48, cx + 24, cy + 88), fill="#B9BFC2",
                  outline="#E2E6E8", width=2)
    for r in (92, 104, 116):
        d.arc((cx - r, cy - r, cx + r, cy + r), 200, 340, fill="#C2C8CC", width=2)


def imaging_base(d, index=40, region="腹", height="1.07"):
    """影像档通用骨架：五档分段、状态条、CT、署名、序列条、工具带。"""
    topbar(d, "3D 人体")
    mode_segments(d, "影像对照")
    rrect(d, (CX0, VIEW_TOP, CX1, VIEW_TOP + 30), 0, "#16222C", "#2A3B49")
    text(d, CX0 + 14, VIEW_TOP + 8,
         f"CT · 轴位 · 第 {index + 1} / 96 层", 11, "#EAF4FA", bold=True)
    text(d, CX1 - 108, VIEW_TOP + 9, f"{region} · 高度 {height} m", 10, "#8FB0C7")
    ct_slice(d, (CX0, VIEW_TOP + 30, CX1, 688), abdominal=(region == "腹"))
    cx, cy = (CX0 + CX1) / 2, (VIEW_TOP + 30 + 688) / 2
    d.line((cx, VIEW_TOP + 30, cx, 688), fill="#2C706B", width=1)
    d.line((CX0, cy, CX1, cy), fill="#2C706B", width=1)
    d.ellipse((cx - 4, cy - 4, cx + 4, cy + 4), outline=CYAN, width=1)
    rrect(d, (CX0 + 10, 650, CX0 + 250, 676), 10, "#12263D", "#2D4A63")
    text(d, CX0 + 18, 658, "Courtesy of the U.S. National Library of Medicine", 8,
         "#C9D9E8")
    rrect(d, (CX1 - 140, 640, CX1 - 10, 678), 10, "#12263D", "#2D4A63")
    text(d, CX1 - 132, 646, "教学示意，不作诊断依据", 9, "#C9D9E8")
    text(d, CX1 - 132, 661, "For educational use only", 8, "#8FB0C7")

    rrect(d, (CX0, 690, CX1, 738), 0, "#16222C", "#2A3B49")
    text(d, CX0 + 14, 706, f"{index:03d}", 10, "#8FB0C7")
    d.line((CX0 + 48, 713, CX1 - 60, 713), fill="#3A5060", width=4)
    px = CX0 + 48 + (CX1 - 108) * index / 95
    d.line((CX0 + 48, 713, px, 713), fill=CYAN, width=4)
    d.ellipse((px - 8, 705, px + 8, 721), fill=CYAN, outline="#EAF4FA", width=2)
    text(d, CX1 - 50, 706, "095", 10, "#8FB0C7")
    text(d, CX1 - 92, 706, region, 10, "#7FD8CC")

    rail_buttons(d, labels=IMAGING_LABELS)
    ai_ball(d)
    tool_band(d, ["窗位", "反色", "对照 3D", "复位"])


def imaging_screen(outdir):
    img, d = phone("⑤ 3D · 影像阅片与首进说明", "按源码绘制")
    imaging_base(d)
    card(d, CX0 + 8, 244, 342, 72, SURFACE, OUTLINE)
    text(d, CX0 + 22, 252, "影像说明", 12, INK, bold=True)
    wrap(d, CX0 + 22, 272,
         "本页取自公开教学数据集，用于解剖层面对照，不构成诊疗意见；影像已去标识化。",
         11, 300, MUTED, 16, 2)
    text(d, CX1 - 28, 256, "✕", 14, MUTED)
    navbar(d, 2)
    return save(img, outdir, "05_3D_影像阅片.png")


def imaging_window_screen(outdir):
    img, d = phone("⑤ 3D · 窗位预设展开", "按源码绘制")
    imaging_base(d, index=12, region="胸", height="1.61")
    py = 548
    card(d, CX0 + 8, py, 342, 96, SURFACE, OUTLINE)
    text(d, CX0 + 22, py + 9, "窗宽窗位", 12, INK, bold=True)
    text(d, CX0 + 22, py + 28, "按组织选一档，作用在当前这张教学切片", 10, MUTED)
    for i, lab in enumerate(("标准", "软组织", "肺", "骨")):
        bx = CX0 + 20 + i * 80
        on = lab == "骨"
        rrect(d, (bx, py + 50, bx + 72, py + 80), 15,
              PRIMARY if on else SURFACE, PRIMARY if on else OUTLINE, width=2 if on else 1)
        text(d, bx + 24, py + 59, lab, 11, ON_PRIMARY if on else MUTED, bold=on)
    navbar(d, 2)
    return save(img, outdir, "05_3D_影像窗位.png")


def imaging_source_screen(outdir):
    img, d = phone("⑤ 3D · 影像来源与许可", "按源码绘制")
    imaging_base(d)
    card(d, CX0 + 20, 336, 320, 268, SURFACE, OUTLINE)
    text(d, CX0 + 34, 346, "影像来源与许可", 14, INK, bold=True)
    text(d, CX1 - 44, 346, "✕", 14, MUTED)
    rows = (
        ("数据", "Visible Human Project 男性轴位 CT"),
        ("提供", "U.S. National Library of Medicine"),
        ("许可", "NLM Terms and Conditions"),
        ("署名", "Courtesy of the U.S. National Library of Medicine"),
        ("改编", "每约 19.5mm 抽一层；12bit → 8bit"),
        ("用途", "解剖教学与自学，不作诊断依据"),
    )
    y = 376
    for k, v in rows:
        text(d, CX0 + 34, y, k, 10, MUTED)
        wrap(d, CX0 + 72, y, v, 10, 240, INK, 15, 2)
        y += 36 if k in ("署名", "改编") else 30
    text(d, CX0 + 34, y + 4, "data.lhncbc.nlm.nih.gov / Visible-Human", 9, PRIMARY)
    navbar(d, 2)
    return save(img, outdir, "05_3D_影像来源.png")


def ai_locate_screen(outdir):
    img, d = phone("⑤ 3D · 说名字定位", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "三轴剖面")
    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM))
    cx = (CX0 + CX1) / 2
    hud_pill(d, cx, VIEW_TOP + 48, "在剖面里找「大胯骨」，橙框标出位置")
    px, py, pw = CX0 + 20, 322, CX1 - CX0 - 40
    card(d, px, py, pw, 262, SURFACE, OUTLINE)
    text(d, px + 18, py + 14, "说个名字，模型转过去", 16, INK, bold=True)
    text(d, px + pw - 18, py + 12, "✕", 16, MUTED, anchor="ra")
    wrap(d, px + 18, py + 42,
         "标准名、英文术语和口语叫法都认；定位后橙框标出结构，卡片给一段教学说明。",
         11, pw - 36, MUTED, line_h=16, max_lines=2)
    field(d, px + 18, py + 82, pw - 36, "结构名或口语叫法", "大胯骨")
    gap = 6
    cw = (pw - 36 - gap * 2) / 3
    for i, word in enumerate(("股骨", "心脏", "大胯骨")):
        x = px + 18 + i * (cw + gap)
        rrect(d, (x, py + 150, x + cw, py + 184), 17,
              SECONDARY_CONTAINER if word == "大胯骨" else SURFACE,
              CYAN if word == "大胯骨" else OUTLINE)
        text(d, x + cw / 2, py + 160, word, 12, INK)
    button(d, px + 18, py + 198, cw * 2, 40, "定位")
    button(d, px + 18 + cw * 2 + gap, py + 198, cw - gap, 40, "收起", filled=False)
    wrap(d, px + 18, py + 242, "定位全程在手机里完成，输入内容不上传。",
         10, pw - 36, MUTED, line_h=14, max_lines=1)
    navbar(d, 2)
    return save(img, outdir, "05_3D_说名字定位.png")


def section_bookmark_screen(outdir):
    img, d = phone("⑤ 3D · 给这一层留句话", "按源码绘制")
    topbar(d, "3D 人体")
    mode_segments(d, "三轴剖面")
    body_figure(d, (CX0, VIEW_TOP, CX1, VIEW_BOTTOM))
    cx = (CX0 + CX1) / 2
    hud_pill(d, cx, VIEW_TOP + 48, "股骨 · 横断面 t=0.42")
    px, py, pw = CX0 + 20, 330, CX1 - CX0 - 40
    card(d, px, py, pw, 238, SURFACE, OUTLINE)
    text(d, px + 18, py + 14, "给这一层留句话", 16, INK, bold=True)
    text(d, px + pw - 18, py + 12, "✕", 16, MUTED, anchor="ra")
    wrap(d, px + 18, py + 42,
         "切面、层位、旋转中心和相机一起存下来，收藏页点一下就回到这一层。",
         11, pw - 36, MUTED, line_h=16, max_lines=2)
    rrect(d, (px + 18, py + 80, px + pw - 18, py + 150), 6, SURFACE, OUTLINE)
    text(d, px + 30, py + 86, "这一层看到什么", 11, PRIMARY)
    text(d, px + 30, py + 110, "股骨颈在横断面上朝前内侧", 13, INK)
    button(d, px + 18, py + 170, (pw - 36 - 8) * 0.58, 40, "存进收藏")
    button(d, px + 18 + (pw - 36 - 8) * 0.58 + 8, py + 170,
           (pw - 36 - 8) * 0.42, 40, "收起", filled=False)
    navbar(d, 2)
    return save(img, outdir, "05_3D_剖面书签.png")


def notes_with_section(outdir):
    img, d = phone("⑦ 收藏 · 带回得去的剖面", "按源码绘制")
    topbar(d, "收藏与笔记")
    y = CONTENT_Y + 56
    card(d, CX0, y, 358, 76, SURFACE, OUTLINE)
    text(d, CX0 + 14, y + 12, "股骨", 16, INK, bold=True)
    text(d, CX0 + 14, y + 38, "Femur · 最长骨，传递体重", 11, MUTED)
    text(d, CX1 - 14, y + 14, "取消", 12, PRIMARY, anchor="ra")
    y += 88
    card(d, CX0, y, 358, 92, SECONDARY_CONTAINER, OUTLINE)
    text(d, CX0 + 14, y + 12, "股骨 · 横断面", 16, INK, bold=True)
    text(d, CX0 + 14, y + 36, "层位 0.42 · 点一下回到这一层", 11, MUTED)
    text(d, CX1 - 14, y + 12, "取消", 12, PRIMARY, anchor="ra")
    wrap(d, CX0 + 14, y + 60, "股骨颈在横断面上朝前内侧", 12, 320, INK, max_lines=1)
    navbar(d, 4)
    return save(img, outdir, "07_收藏_剖面书签.png")


def diagnostic_screen(outdir):
    img, d = phone("⑧ 我的 · 上传诊断日志（三级页）", "按规矩绘制")
    topbar(d, "上传诊断日志", back=True)
    y = CONTENT_Y + 18
    card(d, CX0, y, 358, 96, SECONDARY_CONTAINER, OUTLINE)
    text(d, CX0 + 14, y + 10, "诊断日志上传（可选功能）", 14, INK, bold=True)
    wrap(d, CX0 + 14, y + 34,
         "脱敏后的运行日志经 HTTPS 传到 GitHub（境外）私有仓；30 天删除，72 小时内应要求即删。拒绝不影响任何功能。",
         11, 330, MUTED, line_h=15, max_lines=3)
    y += 108
    field(d, CX0, y, 358, "GitHub 令牌（anatomyforge-logdrop）", "••••••••••••••••")
    y += 70
    field(d, CX0, y, 358, "给这次上传留一句话（可选，120 字内）", "这一层看清楚了", h=72)
    y += 84
    button(d, CX0, y, 358, 44, "上传诊断日志")
    y += 54
    button(d, CX0, y, 358, 42, "导出 .log 到本机", filled=False)
    y += 54
    wrap(d, CX0, y,
         "本机日志照常按天记录，只在你亲手点上传时才离开手机。入口在「我的 → 关于层见」，不进首页、不做红点。",
         11, 358, MUTED, line_h=16, max_lines=2)
    navbar(d, 5)
    return save(img, outdir, "08_我的_上传诊断日志.png")


def diagnostic_processing(outdir):
    img, d = phone("⑧b 我的 · 选完图立刻有反馈", "按规矩绘制")
    topbar(d, "上传诊断日志", back=True)
    y = CONTENT_Y + 18
    card(d, CX0, y, 358, 64, SECONDARY_CONTAINER, OUTLINE)
    text(d, CX0 + 14, y + 10, "正在处理 2/3 张…", 14, INK, bold=True)
    text(d, CX0 + 14, y + 34, "已选 3 张，正在一张张放进列表", 12, MUTED)
    y += 76
    text(d, CX0, y, "附图", 14, INK, bold=True)
    y += 22
    text(d, CX0, y, "已加 3 张 · 放好 2 张 · 合计 618 KB · 还有 1 张在处理", 11, MUTED)
    y += 24
    for i, label in enumerate(("已放好 · 210 KB", "已放好 · 192 KB", "正在放进列表…")):
        cx, cy = CX0, y + i * 96
        card(d, cx, cy, 358, 88, CARD, OUTLINE)
        rrect(d, (cx + 10, cy + 12, cx + 74, cy + 76), 8,
              PRIMARY_CONTAINER if i < 2 else SURFACE_VARIANT, OUTLINE)
        if i < 2:
            d.ellipse((cx + 30, cy + 28, cx + 54, cy + 52), fill=CYAN if i == 0 else ORANGE)
        else:
            text(d, cx + 42, cy + 44, "…", 18, MUTED, anchor="mm")
        text(d, cx + 88, cy + 14, "这张图想说什么（可不写）", 11, PRIMARY)
        rrect(d, (cx + 88, cy + 32, cx + 300, cy + 74), 6, SURFACE, OUTLINE)
        text(d, cx + 96, cy + 44, "比如：这一层剖面看不清", 11, MUTED)
        text(d, cx + 88, cy + 78, label, 10, MUTED)
        text(d, cx + 340, cy + 36, "×", 15, PRIMARY, anchor="mm")
    navbar(d, 5)
    return save(img, outdir, "08b_我的_选图逐张反馈.png")


def diagnostic_photos(outdir):
    img, d = phone("⑧c 我的 · 一排一图一注释", "按规矩绘制")
    topbar(d, "上传诊断日志", back=True)
    y = CONTENT_Y + 18
    card(d, CX0, y, 358, 58, SECONDARY_CONTAINER, OUTLINE)
    text(d, CX0 + 14, y + 9, "放好了 3 张，每张右边都能写一句话", 13, INK, bold=True)
    text(d, CX0 + 14, y + 31, "不限制张数，装不下的留在列表里再点一次接着传", 11, MUTED)
    y += 70
    text(d, CX0, y, "附图", 14, INK, bold=True)
    y += 22
    text(d, CX0, y, "已加 3 张 · 放好 3 张 · 合计 618 KB", 11, MUTED)
    y += 24
    samples = (
        ("这一层剖面看不清，肠管挡住了", CYAN, "210 KB"),
        ("足三里这里点亮对不对", ORANGE, "192 KB"),
        ("", CYAN, "216 KB"),
    )
    for i, (caption, color, size) in enumerate(samples):
        cx, cy = CX0, y + i * 100
        card(d, cx, cy, 358, 92, CARD, OUTLINE)
        rrect(d, (cx + 10, cy + 14, cx + 74, cy + 78), 8, PRIMARY_CONTAINER, OUTLINE)
        d.ellipse((cx + 30, cy + 30, cx + 54, cy + 54), fill=color)
        text(d, cx + 14, cy + 16, str(i + 1), 10, INK)
        text(d, cx + 88, cy + 10, "这张图想说什么（可不写）", 11, PRIMARY)
        rrect(d, (cx + 88, cy + 28, cx + 300, cy + 72), 6, SURFACE, OUTLINE)
        text(d, cx + 96, cy + 42, caption or "（可不写）", 11, INK if caption else MUTED)
        text(d, cx + 88, cy + 78, "已放好 · " + size, 10, MUTED)
        text(d, cx + 340, cy + 40, "×", 15, PRIMARY, anchor="mm")
    y += 306
    rrect(d, (CX0, y, CX1, y + 34), 6, SURFACE_VARIANT, OUTLINE)
    d.rectangle((CX0 + 8, y + 9, CX0 + 24, y + 25), outline=OUTLINE)
    text(d, CX0 + 32, y + 9, "我确认这些图里没有密钥、手机号、内网路径", 11, MUTED)
    navbar(d, 5)
    return save(img, outdir, "08c_我的_一排一图一注释.png")


def diagnostic_receipt(outdir):
    img, d = phone("⑧d 我的 · 上传完成回执带逐图注释", "按规矩绘制")
    topbar(d, "上传诊断日志", back=True)
    y = CONTENT_Y + 18
    card(d, CX0, y, 358, 360, SECONDARY_CONTAINER, OUTLINE)
    text(d, CX0 + 14, y + 12, "上传完成", 19, INK, bold=True)
    text(d, CX0 + 14, y + 40, "会话 20261204093001 · 2026-12-04T09:30:12+08:00", 11, MUTED)
    text(d, CX0 + 14, y + 60, "6 个文件 · 含 3 张附图 · 324 KB", 14, INK, bold=True)
    text(d, CX0 + 14, y + 84, "仓内目录", 13, INK, bold=True)
    text(d, CX0 + 14, y + 102, "anatomyforge/v0.9.10/2026-12-04/20261204093001", 11, MUTED)
    yy = y + 126
    listing = (
        ("· ..._main.log", ""),
        ("· ..._device.json", ""),
        ("· attachments/img_01_a3f1c9d2.jpg", "这张要说：这一层剖面看不清，肠管挡住了"),
        ("· attachments/img_02_b7e2d410.jpg", "这张要说：足三里这里点亮对不对"),
        ("· attachments/img_03_c4d8e902.jpg", ""),
        ("· _session.json", ""),
    )
    for name, cap in listing:
        text(d, CX0 + 14, yy, name, 10, MUTED)
        yy += 17
        if cap:
            text(d, CX0 + 24, yy, cap, 10, INK)
            yy += 17
    text(d, CX0 + 14, y + 330, "复制目录    收起回执", 13, PRIMARY)
    y += 372
    button(d, CX0, y, 358, 44, "上传诊断日志")
    navbar(d, 5)
    return save(img, outdir, "08d_我的_上传完成回执.png")


def quiz(outdir):
    img, d = phone("⑥ 练习 · QuizScreen", "按源码绘制")
    topbar(d, "随堂练习")
    x = CX0
    for lab in ("随堂十题", "按系统练", "错题重练"):
        x += chip(d, x, CONTENT_Y, lab, selected=(lab == "随堂十题")) + 8
    text(d, CX0, CONTENT_Y + 48, "第 1 / 10 题 · 已得 0 分", 12, MUTED)
    y = CONTENT_Y + 74
    card(d, CX0, y, 358, 300, CARD, OUTLINE)
    wrap(d, CX0 + 16, y + 16, "颅骨属于下列哪个系统？", 18, 326, INK, 26, 2)
    for i, opt in enumerate(("运动系统", "消化系统", "呼吸系统", "循环系统")):
        button(d, CX0 + 16, y + 66 + i * 54, 326, 44, opt, True, 14)
    navbar(d, 3)
    return save(img, outdir, "06_练习.png")


def quiz_answered(outdir):
    img, d = phone("⑥ 练习 · QuizScreen（答题反馈）", "按源码绘制")
    topbar(d, "随堂练习")
    x = CX0
    for lab in ("随堂十题", "按系统练", "错题重练"):
        x += chip(d, x, CONTENT_Y, lab, selected=(lab == "随堂十题")) + 8
    text(d, CX0, CONTENT_Y + 48, "第 1 / 10 题 · 已得 0 分", 12, MUTED)
    y = CONTENT_Y + 74
    card(d, CX0, y, 358, 290, CARD, OUTLINE)
    wrap(d, CX0 + 16, y + 14, "颅骨属于下列哪个系统？", 18, 326, INK, 26, 2)
    for i, opt in enumerate(("运动系统", "消化系统", "呼吸系统", "循环系统")):
        by = y + 62 + i * 54
        if i == 2:  # 选错的那一项
            rrect(d, (CX0 + 16, by, CX1 - 16, by + 44), 22, "#B3261E")
            text(d, W / 2, by + 13, opt, 14, "#FFFFFF", anchor="ma")
        else:
            button(d, CX0 + 16, by, 326, 44, opt, True, 14)
    y += 300
    card(d, CX0, y, 358, 96, CARD, OUTLINE)
    text(d, CX0 + 14, y + 10, "答错了，看一眼解析", 13, "#B3261E")
    wrap(d, CX0 + 14, y + 34, "颅骨属运动系统，构成头部骨性支架并保护脑。",
         12, 326, INK, 18, 2)
    y += 104
    button(d, CX0, y, 358, 44, "下一题", True)
    navbar(d, 3)
    return save(img, outdir, "06_练习_答题反馈.png")


def notes(outdir):
    img, d = phone("⑦ 收藏 · NotesScreen（空态）", "按源码绘制")
    topbar(d, "收藏与笔记")
    text(d, W / 2, 420, "还没有收藏", 20, INK, anchor="ma")
    wrap(d, 76, 456, "去图谱里点开一个结构，右上角点星星就收进来了",
         14, 280, MUTED, 22, 2)
    button(d, 130, 522, 170, 44, "逛逛图谱", True)
    navbar(d, 4)
    return save(img, outdir, "07_收藏空态.png")


def settings(outdir):
    img, d = phone("⑧ 我的 · SettingsScreen", "按源码绘制")
    topbar(d, "我的 · 设置")
    y = CONTENT_Y
    text(d, CX0, y, "换机备份", 17, INK)
    y += 26
    wrap(d, CX0, y, "收藏、笔记、错题和学习记录打成一个文件，存到手机里或发给自己的新手机",
         12, 340, MUTED, 18, 2)
    y += 44
    button(d, CX0, y, 358, 42, "导出备份", True)
    y += 50
    button(d, CX0, y, 358, 42, "从备份恢复", False)
    y += 58
    text(d, CX0, y, "日志自动上传", 17, INK)
    y += 26
    wrap(d, CX0, y, "已开启：每 15 分钟上传日志，页面轨迹、失败原因与崩溃都记",
         12, 340, MUTED, 18, 1)
    y += 28
    field(d, CX0, y, 358, "GitHub 令牌", value="", h=54)
    y += 62
    button(d, CX0, y, 358, 42, "保存并开启上传", True)
    y += 50
    button(d, CX0, y, 358, 40, "导出完整日志（Markdown）", False, 13)
    y += 48
    text(d, CX0, y, "清除已保存的令牌", 13, PRIMARY)
    y += 32
    card(d, CX0, y, 358, 128, CARD, OUTLINE)
    text(d, CX0 + 12, y + 8, "关于层见", 14, INK)
    for i, line in enumerate((
        "0.9.4 · com.anatomyforge.app",
        "96 个结构、124 个常用穴、十二系统、三档 3D",
        "离线全量 2234 个结构，界面已翻成中文",
        "0.9.0 起同一证书，新版直接覆盖装",
    )):
        text(d, CX0 + 12, y + 30 + i * 19, line, 10, MUTED)
    navbar(d, 5)
    return save(img, outdir, "08_我的.png")


def report(outdir):
    img, d = phone("⑨ 学习报告 · ReportScreen", "按源码绘制")
    topbar(d, "学习报告", back=True)
    y = CONTENT_Y
    for i, (lab, val) in enumerate((("看过结构", "0 个"), ("累计答题", "0 道"), ("连续学习", "0 天"))):
        card(d, CX0 + i * 120, y, 112, 66, SECONDARY_CONTAINER)
        text(d, CX0 + i * 120 + 10, y + 10, lab, 10, MUTED)
        text(d, CX0 + i * 120 + 10, y + 30, val, 17, INK)
    y += 82
    text(d, CX0, y, "最近 30 天", 17, INK)
    y += 30
    card(d, CX0, y, 358, 132, CARD, OUTLINE)
    for i in range(30):
        col, row = i % 10, i // 10
        rrect(d, (CX0 + 14 + col * 34, y + 14 + row * 34,
                  CX0 + 14 + col * 34 + 26, y + 14 + row * 34 + 26), 5, SURFACE_VARIANT)
    text(d, CX0 + 14, y + 116, "11-04", 10, MUTED)
    text(d, CX1 - 14, y + 116, "今天", 10, MUTED, anchor="ra")
    y += 142
    text(d, CX0, y, "颜色越深，那天看的结构和答的题越多", 11, MUTED)
    y += 24
    text(d, CX0, y, "十二系统看了多少", 17, INK)
    y += 30
    for name in ("运动系统", "消化系统", "呼吸系统"):
        card(d, CX0, y, 358, 52, CARD, OUTLINE)
        text(d, CX0 + 12, y + 8, name, 12, INK)
        text(d, CX1 - 12, y + 8, "0 / 8", 10, MUTED, anchor="ra")
        rrect(d, (CX0 + 12, y + 34, CX1 - 12, y + 40), 3, SURFACE_VARIANT)
        y += 60
    text(d, CX0, y + 4, "答满十题、点开几个结构，报告就热起来了", 12, MUTED)
    navbar(d, 0)
    return save(img, outdir, "09_学习报告.png")


def search(outdir):
    img, d = phone("⑩ 搜索 · SearchScreen（空态）", "按源码绘制")
    topbar(d, "搜索结构")
    field(d, CX0, CONTENT_Y, 358, "输中文名、英文名或 FMA 编号", h=56)
    text(d, CX0, CONTENT_Y + 66, "试试这些，点一下就搜，或直接输结构名", 11, MUTED)
    x = CX0
    for term in ("心脏", "股骨", "足三里", "胃"):
        w = tw(d, term, font(12)) + 24
        card(d, x, CONTENT_Y + 88, w, 32, CARD, OUTLINE)
        text(d, x + 12, CONTENT_Y + 96, term, 12, INK)
        x += w + 8
    wrap(d, CX0, CONTENT_Y + 134, "共 220 条，结构、穴位、中文名、英文名、编号、部位、系统都能搜到",
         11, 340, MUTED, 18, 2)
    navbar(d, 1)
    return save(img, outdir, "10_搜索空态.png")


def detail(outdir):
    img, d = phone("⑪ 详情 · DetailScreen", "按源码绘制")
    topbar(d, "颅骨", back=True, star=True)
    y = CONTENT_Y
    text(d, CX0, y, "Skull", 17, INK)
    y += 30
    x = CX0
    for s in ("运动系统", "头", "FMA:5018"):
        x += label_chip(d, x, y, s) + 8
    y += 36
    card(d, CX0, y, 358, 92, CARD, OUTLINE)
    text(d, CX0 + 12, y + 8, "功能", 12, MUTED)
    wrap(d, CX0 + 12, y + 30, "构成头部骨性支架，保护脑与感觉器官，并为咀嚼肌提供附着点。",
         12, 330, INK, 18, 3)
    y += 102
    card(d, CX0, y, 358, 78, CARD, OUTLINE)
    text(d, CX0 + 12, y + 8, "临床联系", 12, MUTED)
    wrap(d, CX0 + 12, y + 30, "颅骨骨折与颅内压评估常以骨性标志定位。", 12, 330, INK, 18, 2)
    y += 88
    text(d, CX0, y, "内容用于医学教育，不构成诊疗建议", 11, MUTED)
    y += 24
    field(d, CX0, y, 358, "我的笔记", h=92)
    y += 104
    button(d, CX0, y, 120, 42, "保存笔记", True)
    button(d, CX0 + 132, y, 226, 42, "在 3D 中看", True)
    navbar(d, 1)
    return save(img, outdir, "11_详情.png")


def system_list(outdir):
    img, d = phone("⑫ 系统内页 · SystemScreen", "按源码绘制")
    topbar(d, "运动系统", back=True)
    rows = [("颅骨", "Skull", "头", "构成头部骨性支架，保护脑与感觉器官"),
            ("下颌骨", "Mandible", "面", "构成下颌，承载下牙并参与咀嚼"),
            ("脊柱", "Vertebral column", "躯干", "支撑躯干、保护脊髓并参与姿势维持")]
    y = CONTENT_Y
    for zh, en, region, fn in rows:
        card(d, CX0, y, 358, 92, CARD, OUTLINE)
        text(d, CX0 + 12, y + 8, zh, 16, INK)
        text(d, CX1 - 12, y + 10, region, 11, MUTED, anchor="ra")
        text(d, CX0 + 12, y + 32, en, 11, MUTED)
        wrap(d, CX0 + 12, y + 52, fn, 11, 330, MUTED, 16, 2)
        y += 100
    navbar(d, 1)
    return save(img, outdir, "12_系统内页.png")


def contact_sheet(paths, outdir):
    cols = 4
    cellw, cellh = 215, 465
    rows = (len(paths) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cellw, rows * cellh + 40), "#FFFFFF")
    d = ImageDraw.Draw(sheet)
    text(d, 16, 10, "层见 · 按源码绘制的带壳界面一览（给研究员看图用）", 18, NAVY)
    for i, p in enumerate(paths):
        im = Image.open(p).convert("RGB").resize((cellw, cellh))
        sheet.paste(im, ((i % cols) * cellw, 40 + (i // cols) * cellh))
    out = Path(outdir) / "00_界面总览.png"
    sheet.save(out)
    return out


def main():
    outdir = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/data/workspace/层见界面评审")
    outdir.mkdir(parents=True, exist_ok=True)
    root = Path(__file__).resolve().parents[1]
    structures = json.loads((root / "app/src/main/assets/anatomy/structures.json").read_text(encoding="utf-8"))
    print(f"词表核对：{len(structures['structures'])} 个解剖结构")

    paths = [
        first_run(outdir), home(outdir), atlas(outdir), meridian(outdir),
        viewer(outdir, "在线全量", "⑤ 3D · 在线全量 ViewerScreen",
               "上游演示站 · 2234 个可点结构、十五个系统层；站点连不上会自动切到装包里的离线全量。"),
        viewer(outdir, "在线全量", "⑤ 3D · 在线站连不上自动回落",
               "上游演示站返回 403，自动切到装包里的离线全量并给一条橙色说明。",
               fallback_note=True),
        viewer(outdir, "在线全量", "⑤ 3D · 在线全量断网提示",
               "没网时给一条橙色提示，指路装包自带的离线全量。",
               offline_warning=True),
        viewer(outdir, "离线全量", "⑤ 3D · 离线全量 ViewerScreen",
               "装包自带 · 2234 个结构、十五个系统层、搜索与爆炸图全在安装包里，飞行模式也能点。"),
        viewer(outdir, "离线全量", "⑤ 3D · 模型没装好的出路",
               "错误只有一张卡：一句人话、重新加载与用离线穴位两个明确出路。",
               problem=True),
        viewer(outdir, "离线穴位", "⑤ 3D · 离线穴位 ViewerScreen",
               "穴位专用 · 人体、十四经连线与 124 个常用穴都在安装包里，断网也能转、点亮穴位看中文定位。",
               dots=True, acu=True),
        viewer(outdir, "离线全量", "⑤ 3D · 首次进入的可关闭引导",
               "顶部提示带「不再提醒」，底部技巧卡教双击设旋转中心，✕ 点掉就记住。",
               tips=True),
        tips_screen(outdir),
        immersive_screen(outdir),
        skeleton_screen(outdir),
        canvas_screen(outdir),
        section_screen(outdir),
        imaging_screen(outdir),
        imaging_window_screen(outdir),
        imaging_source_screen(outdir),
        ai_locate_screen(outdir),
        section_bookmark_screen(outdir),
        quiz(outdir), quiz_answered(outdir), notes(outdir),
        notes_with_section(outdir), settings(outdir), diagnostic_screen(outdir),
        diagnostic_processing(outdir), diagnostic_photos(outdir), diagnostic_receipt(outdir),
        report(outdir), search(outdir), detail(outdir), system_list(outdir),
    ]
    sheet = contact_sheet(paths, outdir)
    print(f"共 {len(paths)} 张单页 + 1 张总览")
    for p in [sheet, *paths]:
        print(p)


if __name__ == "__main__":
    main()
