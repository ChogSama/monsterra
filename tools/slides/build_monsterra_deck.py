"""Build the MONSTERRA final-project presentation (Vietnamese, 8 slides).

The deck is generated from scratch with python-pptx. The files under
docs/slide/template_*.pptx are intentionally not modified or reused: this
script only borrows MONSTERRA's own pixel-art assets and design tokens.
"""

from __future__ import annotations

import os
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_CONNECTOR, MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.util import Inches, Pt

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "docs" / "slide" / "MONSTERRA_Nhom1_BaoCaoCuoiKy.pptx"
NOTES = ROOT / "docs" / "slide" / "MONSTERRA_Nhom1_ThuyetTrinh.md"
ASSETS = ROOT / "src" / "main" / "resources" / "media" / "image"
FONTS = ROOT / "src" / "main" / "resources" / "media" / "font"

# Design tokens from design-system/monsterra/MASTER.md
IVORY = "E7DFC9"
SURFACE = "F1EBDA"
CHROME = "CFC5A8"
RECESSED = "DDD4BA"
OLIVE = "65664B"
OLIVE_DARK = "56573F"
DUSTY = "A3A17A"
INK = "292821"
BROWN = "514638"
MUTED = "6C6350"
SUCCESS = "4A6840"
WARNING = "8C5E23"
ERROR = "8E3A32"
WHITE = "FFFFFF"

FONT_DISPLAY = "Bahnschrift SemiBold"
FONT_BODY = "Segoe UI"
FONT_MONO = "Consolas"

# Exact 16:9 canvas (12192000 x 6858000 EMU). Use 40/3 so Inches() rounds cleanly.
SW, SH = 40 / 3, 7.5


# ---------------------------------------------------------------------------
# asset helpers
# ---------------------------------------------------------------------------
def _temp_asset(name: str) -> Path:
    folder = Path(tempfile.gettempdir()) / "monsterra-slide-assets"
    folder.mkdir(parents=True, exist_ok=True)
    return folder / name


def cropped_sprite(relative: str, name: str, pad: int = 6, scale: int = 4) -> Path:
    """Crop transparent padding and upscale with nearest-neighbour sampling."""
    src = ASSETS / relative
    image = Image.open(src).convert("RGBA")
    bbox = image.getbbox()
    if bbox:
        image = image.crop(bbox)
    canvas = Image.new("RGBA", (image.width + pad * 2, image.height + pad * 2), (0, 0, 0, 0))
    canvas.alpha_composite(image, (pad, pad))
    canvas = canvas.resize((canvas.width * scale, canvas.height * scale), Image.Resampling.NEAREST)
    out = _temp_asset(name)
    canvas.save(out)
    return out


def build_battle_illustration() -> Path:
    """Compose a stylised battle scene from the game's own assets."""
    width, height = 1200, 675
    bg = Image.open(ASSETS / "battle" / "battle_bg_grass.png").convert("RGBA")
    scene = bg.resize((width, height), Image.Resampling.NEAREST)

    def sprite(relative: str, size: int) -> Image.Image:
        image = Image.open(ASSETS / relative).convert("RGBA")
        bbox = image.getbbox()
        if bbox:
            image = image.crop(bbox)
        return image.resize((size, int(size * image.height / image.width)), Image.Resampling.NEAREST)

    player = sprite("monsters/embernewt/front.png", 245)
    enemy = sprite("monsters/aetherstag/front.png", 230)
    scene.alpha_composite(player, (275, 620 - player.height))
    scene.alpha_composite(enemy, (845, 410 - enemy.height))

    draw = ImageDraw.Draw(scene)
    mono = str(FONTS / "JetBrainsMono-Regular.ttf")
    mono_bold = str(FONTS / "JetBrainsMono-Bold.ttf")
    font_small = ImageFont.truetype(mono, 18)
    font_name = ImageFont.truetype(mono_bold, 25)
    font_tiny = ImageFont.truetype(mono, 15)

    def panel(box, name, level, hp_text, ratio, accent):
        x1, y1, x2, y2 = box
        draw.rounded_rectangle(box, radius=10, fill=(41, 40, 33, 225),
                               outline=(231, 223, 201, 255), width=3)
        draw.text((x1 + 18, y1 + 12), name, font=font_name, fill=(241, 235, 218, 255))
        draw.text((x2 - 92, y1 + 16), f"Lv.{level}", font=font_small,
                  fill=(231, 223, 201, 255))
        draw.text((x1 + 18, y1 + 45), hp_text, font=font_tiny, fill=(207, 197, 168, 255))
        bar_x, bar_y, bar_w, bar_h = x1 + 18, y1 + 68, x2 - x1 - 36, 12
        draw.rounded_rectangle((bar_x, bar_y, bar_x + bar_w, bar_y + bar_h), radius=5,
                               fill=(81, 70, 56, 255), outline=(41, 40, 33, 255), width=1)
        draw.rounded_rectangle((bar_x, bar_y, bar_x + int(bar_w * ratio), bar_y + bar_h),
                               radius=5, fill=accent)
        # pixel highlight on the top edge of the bar
        draw.line((bar_x + 4, bar_y + 2, bar_x + max(4, int(bar_w * ratio) - 4), bar_y + 2),
                  fill=(255, 255, 255, 55), width=2)

    panel((55, 52, 430, 142), "EMBERNEWT", 12, "HP 84 / 100", 0.84, (142, 58, 50, 255))
    panel((770, 52, 1145, 142), "AETHERSTAG", 16, "HP 152 / 180", 0.84, (74, 104, 64, 255))

    draw.text((520, 18), "GYM BATTLE  •  LƯỢT 3", font=font_tiny, fill=(241, 235, 218, 230))

    # command chips
    labels = ["CHIẾN ĐẤU", "KỸ NĂNG", "ĐỔI QUÁI", "TÚI ĐỒ"]
    x = 635
    for index, label in enumerate(labels):
        box = (x + index * 137, 610, x + index * 137 + 125, 655)
        fill = (101, 102, 75, 245) if index == 0 else (41, 40, 33, 225)
        draw.rounded_rectangle(box, radius=7, fill=fill, outline=(231, 223, 201, 255), width=2)
        text_w = draw.textlength(label, font=font_tiny)
        draw.text((box[0] + (125 - text_w) / 2, box[1] + 10), label, font=font_tiny,
                  fill=(241, 235, 218, 255))

    out = _temp_asset("battle_scene.png")
    scene.save(out)
    return out


# ---------------------------------------------------------------------------
# pptx helpers
# ---------------------------------------------------------------------------
def rgb(hex_color: str) -> RGBColor:
    return RGBColor.from_string(hex_color)


def set_fill(shape, color: str, alpha: int | None = None):
    shape.fill.solid()
    shape.fill.fore_color.rgb = rgb(color)
    if alpha is not None:
        srgb = shape.fill.fore_color._xFill.srgbClr
        node = srgb.makeelement("{http://schemas.openxmlformats.org/drawingml/2006/main}alpha",
                                {"val": str(int(alpha * 1000))})
        srgb.append(node)


def set_line(shape, color: str | None, width: float = 1.0, alpha: int | None = None):
    if color is None:
        shape.line.fill.background()
        return
    shape.line.color.rgb = rgb(color)
    shape.line.width = Pt(width)
    if alpha is not None:
        srgb = shape.line.color._xFill.srgbClr
        node = srgb.makeelement("{http://schemas.openxmlformats.org/drawingml/2006/main}alpha",
                                {"val": str(int(alpha * 1000))})
        srgb.append(node)


def add_rect(slide, x, y, w, h, fill=None, line=None, lw=1.0, radius=None,
             alpha=None, line_alpha=None):
    kind = MSO_SHAPE.ROUNDED_RECTANGLE if radius else MSO_SHAPE.RECTANGLE
    shape = slide.shapes.add_shape(kind, Inches(x), Inches(y), Inches(w), Inches(h))
    if radius:
        shape.adjustments[0] = radius
    if fill:
        set_fill(shape, fill, alpha)
    else:
        shape.fill.background()
    set_line(shape, line, lw, line_alpha)
    shape.shadow.inherit = False
    return shape


def add_text(slide, x, y, w, h, text, size=12, color=INK, bold=False, font=FONT_BODY,
             align=PP_ALIGN.LEFT, anchor=MSO_ANCHOR.TOP, line_spacing=1.0,
             italic=False, letter_spacing=None, margins=(0, 0, 0, 0)):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.margin_left, tf.margin_right, tf.margin_top, tf.margin_bottom = [Inches(m) for m in margins]
    tf.vertical_anchor = anchor
    p = tf.paragraphs[0]
    p.alignment = align
    p.line_spacing = line_spacing
    run = p.add_run()
    run.text = text
    font_obj = run.font
    font_obj.name = font
    font_obj.size = Pt(size)
    font_obj.bold = bold
    font_obj.italic = italic
    font_obj.color.rgb = rgb(color)
    if letter_spacing is not None:
        rPr = run._r.get_or_add_rPr()
        rPr.set("spc", str(int(letter_spacing * 100)))
    return box


def add_rich(slide, x, y, w, h, runs, size=12, font=FONT_BODY, align=PP_ALIGN.LEFT,
             anchor=MSO_ANCHOR.TOP, line_spacing=1.0, space_after=0, margins=(0, 0, 0, 0)):
    """runs: list of (text, color, bold, italic) for a single paragraph."""
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.margin_left, tf.margin_right, tf.margin_top, tf.margin_bottom = [Inches(m) for m in margins]
    tf.vertical_anchor = anchor
    p = tf.paragraphs[0]
    p.alignment = align
    p.line_spacing = line_spacing
    p.space_after = Pt(space_after)
    for text, color, bold, italic in runs:
        run = p.add_run()
        run.text = text
        run.font.name = font
        run.font.size = Pt(size)
        run.font.bold = bold
        run.font.italic = italic
        run.font.color.rgb = rgb(color)
    return box


def add_paragraphs(slide, x, y, w, h, paragraphs, size=11, color=INK, font=FONT_BODY,
                   line_spacing=1.05, space_after=4, bullet_color=None):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_right = tf.margin_top = tf.margin_bottom = 0
    tf.vertical_anchor = MSO_ANCHOR.TOP
    for index, item in enumerate(paragraphs):
        p = tf.paragraphs[0] if index == 0 else tf.add_paragraph()
        p.line_spacing = line_spacing
        p.space_after = Pt(space_after)
        if isinstance(item, tuple):
            text, item_color = item
        else:
            text, item_color = item, color
        if text.startswith("• "):
            marker = p.add_run()
            marker.text = "• "
            marker.font.name = font
            marker.font.size = Pt(size)
            marker.font.bold = True
            marker.font.color.rgb = rgb(bullet_color or item_color)
            text = text[2:]
        run = p.add_run()
        run.text = text
        run.font.name = font
        run.font.size = Pt(size)
        run.font.color.rgb = rgb(item_color)
    return box


def add_kicker(slide, text, color=MUTED, y=0.38):
    add_text(slide, 0.74, y, 8.5, 0.28, text, size=8.5, color=color, bold=True,
             font=FONT_MONO, letter_spacing=1.8)


def add_title(slide, text, color=INK, size=29, y=0.68, w=11.9):
    add_text(slide, 0.74, y, w, 0.72, text, size=size, color=color, bold=True,
             font=FONT_DISPLAY, line_spacing=0.95)


def add_rule(slide, x, y, w, color=BROWN, width=1.0):
    line = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x), Inches(y),
                                      Inches(x + w), Inches(y))
    line.line.color.rgb = rgb(color)
    line.line.width = Pt(width)
    return line


def add_footer(slide, page: int, dark: bool = False):
    color = DUSTY if dark else MUTED
    add_rule(slide, 0.74, 7.03, 11.86, color, 0.6)
    add_text(slide, 0.74, 7.12, 8.0, 0.2, "MONSTERRA  •  NHÓM 1  •  LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG", 7.5,
             color=color, font=FONT_MONO, letter_spacing=0.8)
    add_text(slide, 11.35, 7.12, 1.25, 0.2, f"{page:02d} / 08", 7.5, color=color,
             font=FONT_MONO, align=PP_ALIGN.RIGHT, letter_spacing=0.8)


def add_grid(slide, dark: bool = False, step: float = 0.8):
    color = "3A392F" if dark else "D8CFB8"
    for x in [step * i for i in range(1, int(SW / step))]:
        line = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x), Inches(0),
                                          Inches(x), Inches(SH))
        line.line.color.rgb = rgb(color)
        line.line.width = Pt(0.35)
    for y in [step * i for i in range(1, int(SH / step))]:
        line = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(0), Inches(y),
                                          Inches(SW), Inches(y))
        line.line.color.rgb = rgb(color)
        line.line.width = Pt(0.35)


def add_arrow(slide, x1, y1, x2, y2, color=OLIVE, width=1.2):
    line = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1),
                                      Inches(x2), Inches(y2))
    line.line.color.rgb = rgb(color)
    line.line.width = Pt(width)
    line.line.end_arrowhead = 2 if hasattr(line.line, "end_arrowhead") else None
    # python-pptx does not expose arrowheads; set the XML attributes directly.
    ln = line.line._get_or_add_ln()
    tail = ln.find("{http://schemas.openxmlformats.org/drawingml/2006/main}tailEnd")
    if tail is None:
        from pptx.oxml.ns import qn
        tail = ln.makeelement(qn("a:tailEnd"), {"type": "triangle", "w": "med", "len": "med"})
        ln.append(tail)
    return line


def add_picture(slide, path: Path, x, y, w=None, h=None):
    kwargs = {}
    if w is not None:
        kwargs["width"] = Inches(w)
    if h is not None:
        kwargs["height"] = Inches(h)
    return slide.shapes.add_picture(str(path), Inches(x), Inches(y), **kwargs)


def add_metric(slide, x, y, w, h, value, label, dark=False):
    add_rect(slide, x, y, w, h, fill=(INK if dark else SURFACE),
             line=(BROWN if dark else CHROME), lw=0.75, radius=0.06)
    add_text(slide, x + 0.18, y + 0.12, w - 0.36, 0.55, value, size=27,
             color=(IVORY if dark else OLIVE_DARK), bold=True, font=FONT_DISPLAY)
    add_text(slide, x + 0.18, y + 0.72, w - 0.36, 0.5, label, size=8.8,
             color=(DUSTY if dark else MUTED), font=FONT_BODY, line_spacing=1.0)


# ---------------------------------------------------------------------------
# slides
# ---------------------------------------------------------------------------
def slide_cover(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=INK)
    add_grid(s, dark=True, step=0.75)
    add_rect(s, 0, 0, SW, 0.11, fill=OLIVE)

    add_text(s, 0.74, 0.52, 8.0, 0.25, "HỌC PHẦN LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG  •  2026", 8.5,
             color=DUSTY, font=FONT_MONO, letter_spacing=1.5)

    logo = ASSETS / "ui" / "logo_monsterra.png"
    add_picture(s, logo, 0.7, 1.05, w=6.55)

    add_text(s, 0.74, 4.08, 7.6, 0.42, "Game nhập vai chiến thuật", size=30,
             color=IVORY, bold=True, font=FONT_DISPLAY)
    add_text(s, 0.74, 4.55, 7.8, 0.4, "thu thập  ·  huấn luyện  ·  tiến hóa quái thú", size=19,
             color=DUSTY, font=FONT_DISPLAY)

    add_rule(s, 0.74, 5.26, 6.7, OLIVE, 1.2)

    add_rich(s, 0.74, 5.45, 7.2, 0.35, [
        ("NHÓM 1", IVORY, True, False),
        ("   •   GVHD: Trần Nhật Hóa", CHROME, False, False),
    ], size=12.5, font=FONT_BODY)
    add_text(s, 0.74, 5.9, 7.6, 0.28, "Java 21  ·  JavaFX 21.0.6  ·  SQLite  ·  Gson  ·  Maven  ·  JUnit 5",
             9.5, color=CHROME, font=FONT_MONO)
    add_text(s, 0.74, 6.28, 7.6, 0.25, "github.com/ChogSama/monsterra", 9,
             color=DUSTY, font=FONT_MONO)

    # monster lineup, standing on pixel pads
    add_rect(s, 8.92, 1.0, 0.02, 5.2, fill=OLIVE)
    add_text(s, 9.22, 1.12, 3.4, 0.3, "STARTER LINEUP", 8.5, color=DUSTY,
             font=FONT_MONO, letter_spacing=1.6)
    add_text(s, 9.22, 1.42, 3.35, 0.55, "Chọn bạn đồng hành,\nviết nên thế giới của bạn.", 10.5,
             color=CHROME, font=FONT_BODY, line_spacing=1.15)

    lineup = [
        ("monsters/embernewt/front_hd.png", "embernewt", 9.55, 2.18, 1.75),
        ("monsters/chameleaf/front_hd.png", "chameleaf", 10.95, 2.75, 1.75),
        ("monsters/aquafin/front.png", "aquafin", 9.85, 3.65, 1.45),
    ]
    for rel, name, x, y, size in lineup:
        sprite = cropped_sprite(rel, f"cover_{name}.png", pad=5, scale=4)
        add_picture(s, sprite, x, y, w=size)

    add_text(s, 9.22, 5.55, 3.35, 0.24, "FIRE  ·  GRASS  ·  WATER", 7.8, color=DUSTY,
             font=FONT_MONO, letter_spacing=1.2)
    add_text(s, 9.22, 5.82, 3.35, 0.24, "6 starter  ·  70 loài  ·  9 hệ", 7.8, color=OLIVE,
             font=FONT_MONO)

    add_text(s, 11.55, 6.5, 1.2, 0.25, "01 / 08", 8, color=DUSTY, font=FONT_MONO,
             align=PP_ALIGN.RIGHT)


def slide_team(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=IVORY)
    add_kicker(s, "02 — ĐỘI NGŨ & VAI TRÒ")
    add_title(s, "Năm mảnh ghép, một thế giới MONSTERRA")
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Phân công theo workstream độc lập, giao tiếp qua interface thống nhất (contract-first).",
             11, color=MUTED, font=FONT_BODY)

    members = [
        ("01", "Lưu Ngọc Dũng", "202516057", "Trưởng nhóm · Gameplay",
         "Đặc tả gameplay, luồng trạng thái, luật Encounter / Victory / Defeat, Gym & Boss; UML và kiểm thử tích hợp.",
         "docs/game-design\n+ integration tests", OLIVE, "embernewt"),
        ("02", "Nguyễn Đăng Cường", "202516023", "Battle System",
         "Battle model & state, Battle Engine, sát thương, hệ khắc chế, hiệu ứng trạng thái, validate hành động.",
         "domain/mechanic/battle\n+ 5 bộ test", BROWN, "cragtortoise"),
        ("03", "Nguyễn Công Dương", "202516064", "Monster & Progression",
         "Monster / Species / Stats / Skill, Team & Collection, EXP–Level, dữ liệu 70 loài và 27 kỹ năng.",
         "domain/model/monster\n+ species.json", SUCCESS, "chameleaf"),
        ("04", "Đỗ Đức Anh", "202515988", "AI & Data",
         "Adaptive Battle AI, PatternAnalyzer, ActionEvaluator, 4 mức độ khó, cơ chế fallback an toàn.",
         "domain/mechanic/battle/ai\n+ AI tests", WARNING, "aetherstag"),
        ("05", "Đinh Đức Anh", "202515987", "UI & Architecture",
         "JavaFX UI, GameState, điều hướng, SQLite Save/Load, nối dependency tại composition root.",
         "ui/*  +  infra/*\n+ application/*", OLIVE_DARK, "aquafin"),
    ]

    start_x, gap, width, top, height = 0.74, 0.145, 2.25, 1.9, 4.55
    for index, (num, name, mssv, role, duty, deliverable, accent, sprite_name) in enumerate(members):
        x = start_x + index * (width + gap)
        add_rect(s, x, top, width, height, fill=SURFACE, line=CHROME, lw=0.75, radius=0.05)
        add_rect(s, x, top, width, 0.085, fill=accent)
        add_text(s, x + 0.16, top + 0.2, 0.7, 0.35, num, 18, color=accent, bold=True,
                 font=FONT_MONO)
        add_text(s, x + 0.16, top + 0.68, width - 0.32, 0.24, role.upper(), 8,
                 color=MUTED, bold=True, font=FONT_MONO, letter_spacing=0.5)
        add_text(s, x + 0.16, top + 0.98, width - 0.32, 0.62, name, 15.2,
                 color=INK, bold=True, font=FONT_DISPLAY, line_spacing=0.95)
        add_text(s, x + 0.16, top + 1.64, width - 0.32, 0.22, f"MSSV {mssv}", 8.5,
                 color=MUTED, font=FONT_MONO)
        add_rule(s, x + 0.16, top + 1.94, width - 0.32, CHROME, 0.8)
        add_text(s, x + 0.16, top + 2.08, width - 0.32, 1.4, duty, 9.2, color=BROWN,
                 font=FONT_BODY, line_spacing=1.13)
        add_text(s, x + 0.16, top + 3.52, width - 0.32, 0.55, "BÀN GIAO", 7.5,
                 color=accent, bold=True, font=FONT_MONO, letter_spacing=1.0)
        add_text(s, x + 0.16, top + 3.72, width - 0.32, 0.62, deliverable, 7.8,
                 color=MUTED, font=FONT_MONO, line_spacing=1.05)
        sprite = cropped_sprite(f"monsters/{sprite_name}/front.png",
                                f"team_{sprite_name}.png", pad=3, scale=3)
        add_picture(s, sprite, x + width - 0.72, top + height - 0.72, w=0.58)

    add_footer(s, 2)


def slide_tasks(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=IVORY)
    add_kicker(s, "03 — NHIỆM VỤ & CÁCH LÀM")
    add_title(s, "Chia để làm, ghép để chạy")
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Năm workstream, một hợp đồng chung. Mỗi task đi kèm test và một PR có review.",
             11, color=MUTED)

    streams = [
        ("A01–A06", "Gameplay &\nDocs", "Luật chơi, state flow, đặc tả use case, tiêu chí nghiệm thu.",
         "GDD · GAMEPLAY_RULES\nINTEGRATION_FLOWS", OLIVE),
        ("B01–B06", "Battle\nSystem", "Engine, sát thương, type, status, capture / run, validate.",
         "domain/mechanic/battle\n+ 5 bộ test", BROWN),
        ("C01–C06", "Monster &\nProgression", "Monster, Species, Stats, Skill, EXP, level, ascension.",
         "70 loài · 27 skill\nspecies.json", SUCCESS),
        ("D01–D06", "AI &\nData", "Pattern analysis, action scoring, 4 mức khó, fallback.",
         "AdaptiveBattleAI\n+ AI tests", WARNING),
        ("E01–E07", "UI &\nArchitecture", "JavaFX, navigation, SQLite save/load, dependency wiring.",
         "ui/* · infra/*\napplication/* · Main", OLIVE_DARK),
    ]

    start_x, gap, width, top, height = 0.74, 0.145, 2.25, 1.82, 2.55
    for index, (code, title, duty, evidence, accent) in enumerate(streams):
        x = start_x + index * (width + gap)
        add_rect(s, x, top, width, height, fill=SURFACE, line=CHROME, lw=0.75, radius=0.05)
        add_text(s, x + 0.15, top + 0.16, width - 0.3, 0.25, code, 7.8,
                 color=accent, bold=True, font=FONT_MONO, letter_spacing=1.0)
        add_text(s, x + 0.15, top + 0.46, width - 0.3, 0.62, title, 13.2,
                 color=INK, bold=True, font=FONT_DISPLAY, line_spacing=0.95)
        add_rule(s, x + 0.15, top + 1.16, width - 0.3, CHROME, 0.8)
        add_text(s, x + 0.15, top + 1.28, width - 0.3, 0.72, duty, 8.5, color=BROWN,
                 font=FONT_BODY, line_spacing=1.08)
        add_text(s, x + 0.15, top + 2.04, width - 0.3, 0.42, evidence, 7.4,
                 color=MUTED, font=FONT_MONO, line_spacing=1.02)

    # workflow
    add_rect(s, 0.74, 4.62, 11.86, 1.28, fill=INK, radius=0.04)
    add_text(s, 0.98, 4.74, 2.1, 0.22, "WORKFLOW HẰNG NGÀY", 7.8, color=DUSTY,
             font=FONT_MONO, letter_spacing=1.4)
    steps = ["Stand-up", "Nhận task", "Tạo nhánh", "Code", "Unit test", "PR + Review",
             "Merge", "CI / Deploy"]
    step_y = 5.25
    for index, step in enumerate(steps):
        x = 1.08 + index * 1.39
        circle = s.shapes.add_shape(MSO_SHAPE.OVAL, Inches(x), Inches(step_y),
                                    Inches(0.17), Inches(0.17))
        circle.fill.solid()
        circle.fill.fore_color.rgb = rgb(DUSTY if index < len(steps) - 1 else SUCCESS)
        circle.line.fill.background()
        circle.shadow.inherit = False
        if index < len(steps) - 1:
            line = s.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x + 0.17),
                                          Inches(step_y + 0.085), Inches(x + 1.39),
                                          Inches(step_y + 0.085))
            line.line.color.rgb = rgb(OLIVE)
            line.line.width = Pt(0.7)
        add_text(s, x - 0.12, 5.48, 1.34, 0.25, step, 8.2, color=CHROME,
                 font=FONT_BODY, align=PP_ALIGN.LEFT, line_spacing=0.95)

    add_rect(s, 0.74, 6.12, 11.86, 0.62, fill=RECESSED, line=CHROME, lw=0.6, radius=0.04)
    add_rich(s, 0.95, 6.27, 11.4, 0.3, [
        ("DEFINITION OF DONE  ", OLIVE_DARK, True, False),
        ("code  +  unit test  +  review  +  CI xanh   ", BROWN, False, False),
        ("→  merge vào main", SUCCESS, True, False),
    ], size=9.6, font=FONT_MONO)

    add_footer(s, 3)


def slide_architecture(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=INK)
    add_kicker(s, "04 — KIẾN TRÚC & CÔNG NGHỆ", DUSTY)
    add_title(s, "Domain sạch, UI mỏng, dependency một chiều", IVORY)
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Kiến trúc phân lớp DDD + State Machine + hướng sự kiện; composition root duy nhất tại Main.java.",
             10.5, color=CHROME)

    layers = [
        ("UI — JavaFX", "Màn hình, overworld, controller, điều hướng", OLIVE),
        ("APPLICATION", "Use case điều phối + port (SavePort, GameCatalog…)", DUSTY),
        ("DOMAIN", "Model, mechanic, state, exception — không import JavaFX", SUCCESS),
        ("INFRA", "Json* loader, SqliteSaveAdapter — cài đặt port", WARNING),
    ]
    notes = ["chỉ gọi use case", "hợp đồng ổn định", "luật chơi thuần", "implements port"]
    y = 1.78
    for index, (name, detail, accent) in enumerate(layers):
        add_rect(s, 0.74, y, 3.95, 0.82, fill=SURFACE, line=CHROME, lw=0.7, radius=0.04)
        add_rect(s, 0.74, y, 0.07, 0.82, fill=accent)
        add_text(s, 0.94, y + 0.1, 3.55, 0.26, name, 11.2, color=INK, bold=True,
                 font=FONT_MONO, letter_spacing=0.6)
        add_text(s, 0.94, y + 0.4, 3.55, 0.34, detail, 7.8, color=BROWN,
                 font=FONT_BODY, line_spacing=1.0)
        add_text(s, 4.85, y + 0.2, 1.55, 0.4, notes[index], 7.2, color=DUSTY,
                 font=FONT_MONO, line_spacing=1.0)
        if index < len(layers) - 1:
            add_arrow(s, 2.7, y + 0.84, 2.7, y + 1.06, OLIVE, 1.1)
        y += 1.06

    add_rect(s, 0.74, 6.02, 5.55, 0.58, fill=OLIVE_DARK, radius=0.05)
    add_rich(s, 0.95, 6.18, 5.2, 0.28, [
        ("Main.java  ", IVORY, True, False),
        ("—  composition root: new + constructor injection", CHROME, False, False),
    ], size=8.5, font=FONT_MONO)

    # right panel
    add_rect(s, 6.62, 1.78, 5.98, 4.82, fill="322F27", line=OLIVE, lw=0.8, radius=0.04)
    add_text(s, 6.86, 1.94, 2.8, 0.24, "TECH STACK", 8, color=DUSTY, bold=True,
             font=FONT_MONO, letter_spacing=1.5)

    stack = [
        ("Java 21", "ngôn ngữ & runtime"),
        ("JavaFX 21.0.6", "giao diện pixel-art"),
        ("SQLite + Gson", "save snapshot theo slot"),
        ("JUnit 5 + Maven", "207 test · CI Java 21"),
    ]
    for index, (name, detail) in enumerate(stack):
        col = index % 2
        row = index // 2
        x = 6.86 + col * 2.82
        y = 2.24 + row * 0.7
        add_text(s, x, y, 2.65, 0.24, name, 10.5, color=IVORY, bold=True, font=FONT_MONO)
        add_text(s, x, y + 0.24, 2.65, 0.2, detail, 7.6, color=CHROME, font=FONT_BODY)

    add_rule(s, 6.86, 3.74, 5.5, OLIVE, 0.8)
    add_text(s, 6.86, 3.88, 3.2, 0.24, "QUYẾT ĐỊNH THIẾT KẾ", 8, color=DUSTY, bold=True,
             font=FONT_MONO, letter_spacing=1.4)
    add_paragraphs(s, 6.86, 4.18, 5.45, 1.4, [
        "•  Domain không import javafx.*, infra.* hay ui.*",
        "•  UI chỉ gọi application use case, không gọi mechanic trực tiếp",
        "•  SavePort / GameCatalog / SpeciesRegistry là port ổn định",
        "•  Dữ liệu nội dung tách sang JSON, nạp qua infra/loader",
    ], size=8.6, color=CHROME, line_spacing=1.12, space_after=3, bullet_color=DUSTY)

    add_rect(s, 6.86, 5.66, 5.5, 0.74, fill="1F1E19", radius=0.04)
    add_text(s, 7.0, 5.74, 5.25, 0.6,
             "SavePort savePort =\n    new SqliteSaveAdapter(...);", 7.8, color=IVORY,
             font=FONT_MONO, line_spacing=1.05)

    add_footer(s, 4, dark=True)


def slide_results(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=IVORY)
    add_kicker(s, "05 — KẾT QUẢ")
    add_title(s, "Một vòng chơi hoàn chỉnh, 207/207 test xanh", size=28)
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Từ New Game đến Boss cuối: khám phá, bắt quái, luyện cấp, tiến hóa, lưu tiến trình.",
             10.8, color=MUTED)

    metrics = [
        ("70", "loài quái  ·  27 kỹ năng"),
        ("09", "hệ khắc chế  ·  05 bậc hiếm"),
        ("06", "khu vực  ·  03 Gym  ·  02 Boss"),
        ("04", "mức AI: EASY → NORMAL → HARD → BOSS"),
        ("207", "bài test  ·  0 failure  ·  0 error"),
        ("156", "tệp Java nguồn  ·  23.1k dòng mã"),
    ]
    for index, (value, label) in enumerate(metrics):
        col = index % 2
        row = index // 2
        x = 0.74 + col * 2.72
        y = 1.82 + row * 1.42
        add_metric(s, x, y, 2.58, 1.28, value, label)

    illustration = build_battle_illustration()
    add_picture(s, illustration, 6.48, 1.82, w=6.1)
    add_rect(s, 6.48, 1.82, 6.1, 3.43, fill=None, line=BROWN, lw=1.0, radius=0.02)
    add_text(s, 6.48, 5.3, 6.1, 0.2, "Minh họa bằng sprite & background trong game.",
             7.2, color=MUTED, font=FONT_MONO, italic=True, align=PP_ALIGN.RIGHT)

    # end-to-end flow
    add_text(s, 6.48, 5.62, 2.0, 0.2, "VÒNG CHƠI", 7.6, color=OLIVE, bold=True,
             font=FONT_MONO, letter_spacing=1.2)
    flow = [("New Game", 0.87), ("Khám phá", 0.72), ("Encounter", 0.80),
            ("Battle", 0.62), ("EXP/Lv", 0.62), ("Gym/Boss", 0.78), ("Save", 0.50)]
    x = 6.48
    for index, (step, w) in enumerate(flow):
        add_rect(s, x, 5.86, w, 0.34, fill=SURFACE, line=CHROME, lw=0.6, radius=0.2)
        add_text(s, x, 5.94, w, 0.18, step, 6.5, color=BROWN, font=FONT_BODY,
                 align=PP_ALIGN.CENTER)
        x += w
        if index < len(flow) - 1:
            add_text(s, x + 0.005, 5.94, 0.13, 0.18, "›", 8.2, color=OLIVE, bold=True,
                     font=FONT_BODY, align=PP_ALIGN.CENTER)
            x += 0.14

    # stabilisation notes
    add_rect(s, 0.74, 6.1, 5.45, 0.64, fill=RECESSED, line=CHROME, lw=0.6, radius=0.04)
    add_text(s, 0.94, 6.2, 5.1, 0.2, "ỔN ĐỊNH TRONG RELEASE R01", 7.6, color=SUCCESS,
             bold=True, font=FONT_MONO, letter_spacing=1.0)
    add_text(s, 0.94, 6.4, 5.1, 0.24,
             "Pokedex NPE  ·  battle sprite alignment  ·  duplicate case labels  ·  cân bằng Elite",
             7.4, color=BROWN, font=FONT_BODY)

    add_footer(s, 5)


def slide_oop_one(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=IVORY)
    add_kicker(s, "06 — ỨNG DỤNG OOP  (1/2)")
    add_title(s, "Bốn trụ cột OOP, bốn bằng chứng trong code")
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Mỗi khái niệm đều gắn với một file thật, một luật chơi thật — không chỉ là định nghĩa trên slide.",
             10.8, color=MUTED)

    cards = [
        ("01", "ENCAPSULATION", "Đóng gói",
         "Monster giữ trạng thái riêng, chặn dữ liệu sai và chỉ trả ra view bất biến. HP luôn nằm trong [0, maxHp].",
         "private int currentHp;\ngetSkills() → Collections.unmodifiableList(...)", OLIVE),
        ("02", "ABSTRACTION", "Trừu tượng hoá",
         "18 interface định nghĩa hợp đồng thay vì phụ thuộc cài đặt: BattleEngine, DamageCalculator, BattleAI, SavePort…",
         "public interface BattleAI {\n    BattleAction chooseAction(BattleSnapshot s); }", BROWN),
        ("03", "INHERITANCE", "Kế thừa",
         "GameException là gốc của 4 exception con; tái sử dụng message/cause. Main kế thừa Application của JavaFX.",
         "class BattleException\nextends GameException", SUCCESS),
        ("04", "POLYMORPHISM", "Đa hình",
         "Thay AI hoặc calculator mà không sửa nơi gọi. Bốn profile AI chọn hành động theo độ khó của trận.",
         "BattleAI ai =\n    BattleAIFactory.adaptive();", WARNING),
    ]

    for index, (num, kicker, title, body, code, accent) in enumerate(cards):
        col = index % 2
        row = index // 2
        x = 0.74 + col * 6.02
        y = 1.82 + row * 2.18
        add_rect(s, x, y, 5.82, 2.02, fill=SURFACE, line=CHROME, lw=0.75, radius=0.04)
        add_rect(s, x, y, 0.07, 2.02, fill=accent)
        add_text(s, x + 0.22, y + 0.14, 0.45, 0.25, num, 10, color=accent, bold=True,
                 font=FONT_MONO)
        add_text(s, x + 0.68, y + 0.14, 2.4, 0.24, kicker, 7.6, color=MUTED, bold=True,
                 font=FONT_MONO, letter_spacing=1.2)
        add_text(s, x + 0.22, y + 0.4, 5.3, 0.3, title, 15, color=INK, bold=True,
                 font=FONT_DISPLAY)
        add_text(s, x + 0.22, y + 0.78, 5.3, 0.62, body, 8.8, color=BROWN,
                 font=FONT_BODY, line_spacing=1.08)
        add_rect(s, x + 0.22, y + 1.46, 5.35, 0.42, fill=INK, radius=0.04)
        add_text(s, x + 0.34, y + 1.52, 5.1, 0.34, code, 7.4, color=IVORY,
                 font=FONT_MONO, line_spacing=1.0)

    add_rect(s, 0.74, 6.28, 11.86, 0.52, fill=RECESSED, line=CHROME, lw=0.6, radius=0.04)
    add_rich(s, 0.95, 6.41, 11.4, 0.25, [
        ("COMPOSITION > INHERITANCE   ", OLIVE_DARK, True, False),
        ("Monster HAS-A Stats, List<Skill>, EnumMap<StatusEffect, …>; Trainer HAS-A Team, Inventory.",
         BROWN, False, False),
    ], size=8.6, font=FONT_MONO)

    add_footer(s, 6)


def slide_oop_two(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=INK)
    add_grid(s, dark=True, step=0.85)
    add_kicker(s, "07 — ỨNG DỤNG OOP  (2/2)", DUSTY)
    add_title(s, "Mẫu thiết kế & SOLID giữ kiến trúc đứng vững", IVORY, size=28)
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "OOP không dừng ở lớp và đối tượng: nó là cách chia trách nhiệm để 23k dòng code còn thay đổi được.",
             10.5, color=CHROME)

    patterns = [
        ("STRATEGY", "BattleAI + 4 profile; DamageCalculator, TurnOrderResolver, CaptureCalculator.",
         "BattleAI.java · DamageCalculator.java", OLIVE),
        ("FACTORY", "BattleAIFactory, MonsterFactory — tạo object hợp lệ, gom cấu hình một chỗ.",
         "BattleAIFactory.java · MonsterFactory.java", DUSTY),
        ("STATE", "BattleState, BattleType, ActionType — luồng trận đấu rõ ràng, dễ kiểm thử.",
         "BattleState.java · BattleType.java", SUCCESS),
        ("PORT–ADAPTER", "SavePort ← SqliteSaveAdapter; GameCatalog ← JsonGameCatalog.",
         "SavePort.java · SqliteSaveAdapter.java", WARNING),
        ("COMPOSITION", "Monster có Stats, Skill, StatusEffect; Trainer có Team, Inventory.",
         "Monster.java · Trainer.java", OLIVE_DARK),
        ("GENERICS", "List<Monster>, Map<…>, Optional, record, Comparable — collection an toàn kiểu.",
         "Team.java · Inventory.java · SavePort.SaveSummary", BROWN),
    ]

    for index, (name, body, evidence, accent) in enumerate(patterns):
        col = index % 3
        row = index // 3
        x = 0.74 + col * 4.0
        y = 1.82 + row * 1.92
        add_rect(s, x, y, 3.82, 1.74, fill="322F27", line=OLIVE, lw=0.8, radius=0.04)
        add_rect(s, x, y, 0.06, 1.74, fill=accent)
        add_text(s, x + 0.22, y + 0.18, 3.4, 0.24, name, 8.2, color=accent, bold=True,
                 font=FONT_MONO, letter_spacing=1.2)
        add_text(s, x + 0.22, y + 0.52, 3.4, 0.78, body, 8.8, color=CHROME,
                 font=FONT_BODY, line_spacing=1.12)
        add_text(s, x + 0.22, y + 1.4, 3.4, 0.2, evidence, 6.8, color=DUSTY,
                 font=FONT_MONO)

    add_rect(s, 0.74, 5.62, 11.86, 0.58, fill=OLIVE_DARK, radius=0.04)
    add_rich(s, 0.95, 5.76, 11.5, 0.3, [
        ("SOLID   ", IVORY, True, False),
        ("S — một trách nhiệm   ·   O — mở rộng bằng interface   ·   L — thay thế implementation   ·   "
         "I — interface nhỏ   ·   D — phụ thuộc abstraction", CHROME, False, False),
    ], size=8.5, font=FONT_MONO)

    add_text(s, 0.74, 6.38, 11.86, 0.35,
             "“Cái khó không phải viết thêm một lớp, mà là thêm một lớp mà không phá 206 lớp còn lại.”",
             12.2, color=IVORY, italic=True, font=FONT_DISPLAY)

    add_footer(s, 7, dark=True)


def slide_conclusion(prs):
    s = prs.slides.add_slide(prs.slide_layouts[6])
    add_rect(s, 0, 0, SW, SH, fill=IVORY)
    add_kicker(s, "08 — TỔNG KẾT")
    add_title(s, "Học OOP bằng cách làm một game thật", size=29)
    add_text(s, 0.74, 1.36, 11.4, 0.3,
             "Điều mang lại nhiều nhất không phải một prototype chạy được, mà là cách nghĩ bằng hợp đồng và trách nhiệm.",
             10.8, color=MUTED)

    columns = [
        ("ĐÃ HỌC ĐƯỢC", SUCCESS, [
            "Thiết kế interface trước khi viết implementation.",
            "Đóng gói dữ liệu và bảo vệ bất biến của domain.",
            "Đa hình giúp thay AI / calculator mà không sửa UI.",
            "Test domain độc lập với JavaFX — chạy nhanh, ổn định.",
            "Dữ liệu tách khỏi code: thêm nội dung không cần sửa luật.",
        ]),
        ("THÁCH THỨC & CÁCH XỬ LÝ", WARNING, [
            "Merge conflict khi tách lớp: chốt contract, chia nhánh nhỏ.",
            "Pokedex NPE: bổ sung kiểm tra null + test hồi quy.",
            "Battle sprite lệch bệ: tách layout, test pixel-alignment.",
            "Cân bằng Gym/Boss: data-contract test thay vì chỉnh tay.",
        ]),
        ("HƯỚNG PHÁT TRIỂN", OLIVE, [
            "Bổ sung evolution lineage thay vì chỉ Ascension.",
            "Combat simulator để kiểm chứng độ khó.",
            "Thêm khu vực, Gym, Boss và chuỗi nhiệm vụ.",
            "PvP / multiplayer và replay trận đấu.",
        ]),
    ]

    for index, (title, accent, bullets) in enumerate(columns):
        x = 0.74 + index * 4.0
        add_rect(s, x, 1.82, 3.82, 3.25, fill=SURFACE, line=CHROME, lw=0.75, radius=0.04)
        add_rect(s, x, 1.82, 3.82, 0.075, fill=accent)
        add_text(s, x + 0.2, 2.0, 3.4, 0.25, title, 8.2, color=accent, bold=True,
                 font=FONT_MONO, letter_spacing=1.1)
        add_paragraphs(s, x + 0.2, 2.34, 3.42, 2.55,
                       ["• " + item for item in bullets], size=8.9, color=BROWN,
                       line_spacing=1.12, space_after=7, bullet_color=accent)

    # closing band
    add_rect(s, 0.74, 5.32, 11.86, 1.42, fill=INK, radius=0.04)
    add_text(s, 0.98, 5.48, 2.4, 0.55, "Q&A", 30, color=IVORY, bold=True, font=FONT_DISPLAY)
    add_text(s, 0.98, 6.06, 2.6, 0.25, "Cảm ơn thầy và các bạn!", 8.4, color=DUSTY,
             font=FONT_BODY, italic=True)
    add_text(s, 0.98, 6.36, 2.6, 0.2, "Prototype hoàn chỉnh · 207/207 test", 7.2,
             color=OLIVE, font=FONT_MONO)

    add_rule(s, 3.55, 5.48, 0.02, OLIVE, 1.0)
    add_text(s, 3.78, 5.48, 4.6, 0.22, "CHẠY THỬ", 7.6, color=DUSTY, bold=True,
             font=FONT_MONO, letter_spacing=1.2)
    add_text(s, 3.78, 5.74, 4.7, 0.52,
             ".\\mvnw.cmd test\n.\\mvnw.cmd javafx:run", 9.4, color=IVORY,
             font=FONT_MONO, line_spacing=1.1)
    add_text(s, 3.78, 6.38, 4.8, 0.2, "Java 21  ·  JavaFX 21.0.6  ·  SQLite  ·  Maven", 7.2,
             color=DUSTY, font=FONT_MONO)

    logo = ASSETS / "ui" / "logo_monsterra.png"
    add_picture(s, logo, 9.3, 5.48, w=3.0)

    add_footer(s, 8)


# ---------------------------------------------------------------------------
# speaker notes
# ---------------------------------------------------------------------------
NOTES_TEXT = {
    1: """Chào thầy và các bạn. Nhóm 1 trình bày đề tài MONSTERRA — game nhập vai chiến thuật thu thập, huấn luyện và tiến hóa quái thú, viết bằng Java 21 và JavaFX. Điểm nhấn của đồ án là dùng một hệ thống nhiều thực thể tương tác để vận dụng OOP: từ Monster, Skill, Stats đến Battle Engine, AI thích nghi và lớp lưu trữ SQLite. Hôm nay nhóm sẽ đi qua đội ngũ, cách chia việc, kiến trúc, kết quả chạy thật và những gì học được từ OOP.""",
    2: """Nhóm có 5 thành viên, chia theo 5 workstream độc lập nhưng giao tiếp qua interface đã chốt trước. Mỗi bạn phụ trách một mảng có sản phẩm bàn giao rõ ràng: gameplay và tài liệu, battle system, monster và progression, AI và dữ liệu, cuối cùng là UI và kiến trúc. Cách chia này giúp các nhánh phát triển song song, hạn chế giẫm chân và mỗi PR đều có người review.""",
    3: """Đây là cách nhóm biến phân công thành quy trình hằng ngày. Mỗi task có mã A01–E07, đi kèm tiêu chí hoàn thành. Buổi stand-up chốt việc hôm nay, sau đó tạo nhánh, code, viết unit test, mở PR, review chéo, merge và để CI chạy trên Java 21. Definition of Done không phải 'code xong' mà là code có test, có review và CI xanh. Nhờ vậy, con số cuối cùng là 156 tệp Java nguồn, khoảng 23.100 dòng mã và 207 bài test.""",
    4: """Kiến trúc đi theo hướng DDD phân lớp. UI JavaFX chỉ gọi application use case; application điều phối domain và định nghĩa port; domain chứa luật chơi thuần và không được import javafx, infra hay ui; infra cài đặt port bằng JSON loader và SQLite adapter. Main.java là composition root duy nhất, nơi new các implementation và tiêm qua constructor. Quy tắc một chiều này là thứ cho phép test domain chạy headless, không cần khởi tạo giao diện.""",
    5: """Kết quả là một vòng chơi hoàn chỉnh: New Game, khám phá overworld, gặp quái, chiến đấu theo lượt, bắt quái, nhận EXP, lên cấp, đánh Gym/Boss và lưu tiến trình. Nội dung gồm 70 loài, 27 kỹ năng, 9 hệ, 5 bậc hiếm, 6 khu vực, 3 Gym và 2 Boss. AI có 4 mức từ EASY đến BOSS. Toàn bộ 207 test pass, 0 failure, 0 error. Hình minh họa bên phải được ghép từ chính sprite và background của game.""",
    6: """Phần này là trọng tâm môn học. Đóng gói thể hiện ở Monster: field private, HP bị clamp, danh sách kỹ năng trả ra dưới dạng unmodifiable. Trừu tượng hóa thể hiện ở 18 interface như BattleEngine, DamageCalculator, BattleAI, SavePort. Kế thừa thể hiện ở hệ GameException và các exception con. Đa hình thể hiện ở chỗ Battle Engine chỉ biết interface, có thể thay AI hoặc calculator mà không sửa nơi gọi. Nhóm cũng ưu tiên composition: Monster có Stats, Skill, StatusEffect thay vì kế thừa sâu.""",
    7: """Các mẫu thiết kế xuất hiện tự nhiên từ bài toán, không phải gắn cho có. Strategy cho AI và các calculator; Factory cho BattleAIFactory và MonsterFactory; State cho vòng đời trận đấu; Port–Adapter cho lưu trữ; composition và generic cho mô hình dữ liệu. Nguyên lý SOLID được nhìn thấy rõ nhất ở chữ D: application phụ thuộc SavePort, còn SQLite chỉ là một adapter cắm vào. Nhờ đó thay đổi lưu trữ không kéo theo thay đổi luật chơi.""",
    8: """Tổng kết: điều nhóm học được nhiều nhất là thiết kế bằng hợp đồng, bảo vệ bất biến và viết test cho domain trước khi ghép UI. Thách thức lớn nhất là merge conflict khi tách lớp, các lỗi NPE nhỏ và cân bằng độ khó; nhóm xử lý bằng nhánh nhỏ, test hồi quy và data-contract test. Hướng phát triển gồm evolution lineage, combat simulator, thêm nội dung và PvP. Nhóm sẵn sàng nhận câu hỏi của thầy và các bạn. Cảm ơn mọi người đã lắng nghe.""",
}


def add_notes(prs):
    for index, slide in enumerate(prs.slides, start=1):
        text = NOTES_TEXT.get(index, "")
        if not text:
            continue
        slide.notes_slide.notes_text_frame.text = text


def write_notes_markdown():
    lines = ["# MONSTERRA — Kịch bản thuyết trình", "",
             "> Bản gợi ý 8 slide, thời lượng khoảng 8–10 phút. Có thể đọc trực tiếp từ speaker notes trong file PPTX.", ""]
    titles = [
        "Slide 1 — Bìa: MONSTERRA",
        "Slide 2 — Đội ngũ & vai trò",
        "Slide 3 — Nhiệm vụ & cách làm",
        "Slide 4 — Kiến trúc & công nghệ",
        "Slide 5 — Kết quả",
        "Slide 6 — Ứng dụng OOP (1/2): bốn trụ cột",
        "Slide 7 — Ứng dụng OOP (2/2): design pattern & SOLID",
        "Slide 8 — Tổng kết, Q&A",
    ]
    for index, (title, note) in enumerate(zip(titles, NOTES_TEXT.values()), start=1):
        lines += [f"## {title}", "", note, ""]
    NOTES.write_text("\n".join(lines), encoding="utf-8")


def main():
    prs = Presentation()
    prs.slide_width = Inches(SW)
    prs.slide_height = Inches(SH)
    prs.core_properties.title = "MONSTERRA — Báo cáo cuối kỳ Lập trình hướng đối tượng"
    prs.core_properties.subject = "Game nhập vai chiến thuật thu thập, huấn luyện và tiến hóa quái thú"
    prs.core_properties.author = "Nhóm 1 — MONSTERRA"
    prs.core_properties.keywords = "MONSTERRA, OOP, Java, JavaFX, SQLite, JUnit"
    prs.core_properties.comments = "Bộ slide 8 trang, thiết kế lại từ design system của dự án; không sửa file template gốc."

    slide_cover(prs)
    slide_team(prs)
    slide_tasks(prs)
    slide_architecture(prs)
    slide_results(prs)
    slide_oop_one(prs)
    slide_oop_two(prs)
    slide_conclusion(prs)
    add_notes(prs)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    prs.save(OUT)
    write_notes_markdown()
    print(f"Wrote {OUT}")
    print(f"Wrote {NOTES}")
    print(f"Slides: {len(prs.slides)}")


if __name__ == "__main__":
    main()
