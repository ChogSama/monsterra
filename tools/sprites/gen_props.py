"""Props, buildings and characters for the MONSTERRA overworld.

GBA-era look: every sprite has a dark outline, flat banded shading with the
light coming from the top-left, big-headed characters. Original designs only.
"""
import math
import os

from pixel import Pen, canvas, rng, bayer
from gen_terrain import (GRASS, STONE, WATER, CLIFF, ROCK, RUIN, MOSS, WOOD, LINE, TALL)

OUT = '#26303a'
TREE_OUT = '#1c3a28'
LEAF = ['#1c3a28', '#2c5e3c', '#3e8048', '#5aa458', '#80c868', '#b0e488']
TRUNK = ['#3a2416', '#6a4428', '#906038', '#b08050', '#cca070']


def inner_outline(img, color=OUT):
    """Turn opaque pixels that touch transparency into outline pixels."""
    src = img.copy().load()
    p = Pen(img)
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src[x, y][3] == 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if not (0 <= xx < w and 0 <= yy < h) or src[xx, yy][3] == 0:
                    p.put(x, y, color)
                    break
    return img


def banded(levels, nx, ny, bias=0.0):
    light = (-nx * 0.5 - ny * 0.85) * 0.5 + 0.55 + bias
    idx = int(max(0.0, min(0.999, light)) * len(levels))
    return levels[idx]


# ------------------------------------------------------------------ trees
def scale_leaf(x, y):
    """Scaled-leaf texture typical of 16-bit handheld trees (0 dark, 1 mid, 2 light)."""
    band = y // 4
    off = (band % 2) * 3
    lx = (x + off) % 6
    ly = y % 4
    if ly == 3 or (ly == 2 and lx in (0, 5)):
        return 0
    if ly == 0 and lx in (2, 3):
        return 2
    return 1


def round_tree(seed=0):
    """Rounded broadleaf tree, 32x36, canopy built from scaled leaf bands."""
    img = canvas(32, 38)
    p = Pen(img)
    for y in range(28, 37):
        p.rect(13, y, 18, y, TRUNK[2])
        p.put(13, y, TRUNK[3]); p.put(18, y, TRUNK[1])
    cx, cy = 16, 15
    for y in range(1, 31):
        for x in range(1, 31):
            nx = (x + 0.5 - cx) / 14.5
            ny = (y + 0.5 - cy) / 14.0
            # slightly flattened bottom, wobbly scalloped silhouette
            wob = 0.06 * math.sin(math.atan2(ny, nx) * 7 + seed)
            if nx * nx + ny * ny > 1.0 + wob or y > 28:
                continue
            light = (-nx * 0.45 - ny * 0.8) * 0.5 + 0.55
            base = 1 + int(max(0, min(0.999, light)) * 3)  # 1..3
            t = scale_leaf(x + seed, y)
            idx = base + (t - 1)
            p.put(x, y, LEAF[max(1, min(5, idx + 1))])
    inner_outline(img, TREE_OUT)
    return img


def palm(seed=0):
    img = canvas(32, 46)
    p = Pen(img)
    lean = [0, 1, -1][seed % 3]
    cx = 16
    for i, y in enumerate(range(45, 13, -1)):
        t = i / 31.0
        x = cx + int(round(lean * t * t * 3))
        ring = y % 3 == 0
        p.put(x - 1, y, TRUNK[3] if not ring else TRUNK[1])
        p.put(x, y, TRUNK[4] if not ring else TRUNK[2])
        p.put(x + 1, y, TRUNK[2] if not ring else TRUNK[1])
    top_x, top_y = cx + lean * 3, 13
    for a in (200, 235, 270, 305, 340, 160, 20):
        ar = math.radians(a)
        length = 15
        for s in range(length):
            tt = s / length
            fx = top_x + math.cos(ar) * s
            fy = top_y + math.sin(ar) * s * 0.55 + (tt * tt) * 9
            p.put(fx, fy - 1, LEAF[5] if s < length - 3 else LEAF[4])
            p.put(fx, fy, LEAF[4])
            p.put(fx, fy + 1, LEAF[3])
            if s % 2 == 0 and s > 2:
                p.put(fx, fy + 2, LEAF[2])
    for dx in (-1, 1):
        p.put(top_x + dx, top_y + 2, '#a87838')
        p.put(top_x + dx, top_y + 3, '#7a5020')
    out = canvas(32, 46)
    out.paste(img, (0, 0))
    Pen(out).outline(TREE_OUT)
    return out


def leaf_blob(p, cx, cy, rx, ry, pal=LEAF):
    p.ellipse(cx, cy, rx, ry, lambda nx, ny: banded(pal[1:], nx, ny))


def bush(cut_stage=0, berries=None):
    img = canvas(16, 16)
    p = Pen(img)
    pal = ['#1c3a28', '#3a7a40', '#58a050', '#7cc460', '#a8e080']
    if cut_stage == 0:
        for y in range(2, 15):
            for x in range(1, 15):
                nx = (x + 0.5 - 8) / 7.0
                ny = (y + 0.5 - 8.5) / 6.5
                if nx * nx + ny * ny <= 1:
                    t = scale_leaf(x + 1, y)
                    c = banded(pal[1:], nx, ny)
                    if t == 0:
                        c = pal[1]
                    elif t == 2:
                        c = pal[4]
                    p.put(x, y, c)
        if berries:
            for (x, y) in ((5, 7), (9, 5), (11, 9), (6, 11), (3, 10)):
                p.put(x, y, berries); p.put(x + 1, y, berries)
                p.put(x, y - 1, '#ffb0b0'); p.put(x + 1, y + 1, '#801828')
        inner_outline(img, TREE_OUT)
    else:
        p.rect(5, 12, 10, 14, TRUNK[2])
        p.hline(5, 10, 12, TRUNK[4])
        inner_outline(img, OUT)
        for (x, y) in ((2, 12), (13, 11), (12, 14), (3, 14)):
            p.put(x, y, pal[3]); p.put(x + 1, y, pal[2])
    return img


def shrub(seed=0):
    """Low sapling for jungle edges next to paths: 16x20, mostly below its own tile."""
    img = canvas(16, 20)
    p = Pen(img)
    pal = ['#1c3a28', '#2c5e3c', '#3e8048', '#5aa458', '#80c868']
    p.rect(7, 16, 8, 19, TRUNK[2])
    for y in range(1, 17):
        for x in range(1, 15):
            nx = (x + 0.5 - 8) / 7.0
            ny = (y + 0.5 - 9) / 7.5
            wob = 0.08 * math.sin(math.atan2(ny, nx) * 6 + seed)
            if nx * nx + ny * ny > 1.0 + wob:
                continue
            light = (-nx * 0.45 - ny * 0.8) * 0.5 + 0.55
            base = int(max(0, min(0.999, light)) * 3) + 1
            t = scale_leaf(x + seed * 3, y)
            p.put(x, y, pal[max(1, min(4, base + t - 1))])
    inner_outline(img, TREE_OUT)
    return img


def fern():
    img = canvas(16, 16)
    p = Pen(img)
    for a in (205, 235, 265, 295, 325):
        ar = math.radians(a)
        for s in range(7):
            x = 8 + math.cos(ar) * s
            y = 14 + math.sin(ar) * s + s * s * 0.08
            p.put(x, y, TALL[4] if s % 2 else TALL[3])
    inner_outline(img, TALL[1])
    return img


def boulder():
    img = canvas(16, 16)
    p = Pen(img)
    g = ['#505060', '#7c7c8c', '#a0a0b0', '#c4c4d0', '#e8e8f0']
    p.ellipse(8, 9, 7.5, 6.5, lambda nx, ny: banded(g[1:], nx, ny))
    for (x, y) in ((5, 8), (6, 9), (6, 10), (9, 12), (10, 11)):
        p.put(x, y, g[0])
    p.put(5, 5, g[4]); p.put(6, 5, g[4]); p.put(4, 6, g[4])
    inner_outline(img, OUT)
    return img


def rock_small():
    img = canvas(16, 16)
    p = Pen(img)
    g = ROCK[1:]
    p.ellipse(8, 11, 6, 4, lambda nx, ny: banded(g, nx, ny))
    p.ellipse(10, 9, 3, 3, lambda nx, ny: banded(g, nx, ny, 0.1))
    inner_outline(img, OUT)
    return img


# ------------------------------------------------------------- mountains
def volcano(seed=0):
    w, h = 112, 84
    img = canvas(w, h)
    p = Pen(img)
    cx = w / 2 + (seed % 3 - 1) * 2
    pal = ['#5a3626', '#7c4c34', '#9c6444', '#b88058', '#d09c70']
    for y in range(h):
        t = y / (h - 1)
        hw = 9 + (t ** 1.2) * (w / 2 - 2)
        for x in range(w):
            dx = x + 0.5 - cx
            if abs(dx) > hw:
                continue
            nx = dx / hw
            ridge = math.sin(nx * 7.0 + seed) * 0.5 + 0.5
            light = 0.62 - nx * 0.5
            if ridge > 0.8:
                light += 0.2
            idx = int(max(0, min(0.999, light)) * len(pal))
            c = pal[idx]
            if ridge < 0.08:
                c = pal[0]
            p.put(x, y, c)
    for x in range(int(cx - 9), int(cx + 10)):
        p.put(x, 1, '#f06838' if abs(x - cx) < 7 else pal[1])
        p.put(x, 2, '#f8b048' if abs(x - cx) < 5 else '#d84828')
        p.put(x, 3, pal[1] if abs(x - cx) > 6 else '#d84828')
    for k, sx in enumerate((-4, 3)):
        x = cx + sx
        for y in range(3, 14 + k * 6):
            x += 0.25 * (1 if sx > 0 else -1)
            p.put(x, y, '#f06838' if y % 4 else '#f8b048')
    inner_outline(img, OUT)
    return img


def far_peak(seed=0):
    w, h = 96, 64
    img = canvas(w, h)
    p = Pen(img)
    cx = w / 2
    pal = ['#7888a8', '#8e9ebc', '#a8b6d0', '#c4d0e4']
    for y in range(h):
        hw = 2 + (y / (h - 1)) * (w / 2 - 1)
        for x in range(w):
            dx = x + 0.5 - cx
            if abs(dx) > hw:
                continue
            nx = dx / hw
            c = pal[2] if nx < -0.1 else pal[1]
            if nx < -0.55:
                c = pal[3]
            if y < 12 + math.sin(x * 0.7 + seed) * 2:
                c = '#ffffff' if nx < 0.2 else '#dce4f0'
            p.put(x, y, c)
    return img


# --------------------------------------------------------------- buildings
def _striped_roof(p, w, rows, pal, inset_rate=0.3):
    """Front-facing roof with vertical stripes (light / mid / dark) and an eave."""
    for y in range(rows):
        inset = int((rows - 1 - y) * inset_rate)
        for x in range(inset, w - inset):
            stripe = (x - inset) % 6
            c = pal[2]
            if stripe in (0, 1):
                c = pal[3]
            elif stripe == 5:
                c = pal[1]
            if y < 2:
                c = pal[1]
            p.put(x, y, c)
    for x in range(w):
        p.put(x, rows, pal[0])
        p.put(x, rows + 1, pal[1])


def _tiled_roof(p, w, rows, pal):
    """Scalloped roof tiles like a small town house."""
    for y in range(rows):
        inset = int((rows - 1 - y) * 0.25)
        for x in range(inset, w - inset):
            band = y % 4
            off = 2 if (y // 4) % 2 else 0
            lx = (x + off) % 4
            c = pal[2]
            if band == 3:
                c = pal[0] if lx != 1 else pal[1]
            elif band == 0:
                c = pal[3]
            if y < 2:
                c = pal[1]
            p.put(x, y, c)
    for x in range(w):
        p.put(x, rows, pal[0])


def _window(p, x0, y0, w=8, h=6):
    p.rect(x0, y0, x0 + w, y0 + h, OUT)
    p.rect(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1, '#88b8e8')
    p.hline(x0 + 1, x0 + w - 1, y0 + 1, '#d0ecff')
    p.vline(x0 + w // 2, y0 + 1, y0 + h - 1, OUT)


def healing_center():
    w, h = 48, 56
    img = canvas(w, h)
    p = Pen(img)
    _striped_roof(p, w, 20, ['#8a2a28', '#c84438', '#ea6a50', '#f89878'])
    # emblem: white disc with a pink heart (original)
    p.ellipse(24, 12, 6, 6, '#ffffff')
    heart = ['.rr.rr.', 'rrrrrrr', 'rrrrrrr', '.rrrrr.', '..rrr..', '...r...']
    p.template(21, 9, heart, {'r': '#f05880'})
    p.put(22, 10, '#ffc0d0')
    p.rect(2, 22, w - 3, 51, '#f4f4fa')
    p.rect(2, 22, w - 3, 23, '#d0d0e0')
    p.rect(2, 28, w - 3, 35, '#c8d8f0')
    _window(p, 5, 28, 9, 7)
    _window(p, 34, 28, 9, 7)
    p.rect(17, 34, 30, 51, OUT)
    p.rect(18, 35, 29, 51, '#78b0e8')
    p.vline(23, 35, 51, OUT); p.vline(24, 35, 51, OUT)
    p.rect(19, 36, 21, 42, '#c8e4ff'); p.rect(26, 36, 28, 42, '#c8e4ff')
    p.rect(1, 52, w - 2, 54, STONE[2])
    p.hline(1, w - 2, 52, STONE[4])
    inner_outline(img)
    return img


def shop():
    w, h = 48, 56
    img = canvas(w, h)
    p = Pen(img)
    _striped_roof(p, w, 20, ['#283c78', '#3a5cb0', '#5a84d8', '#88b0f0'])
    p.ellipse(24, 12, 6, 6, '#ffffff')
    bag = ['..ww..', '.w..w.', 'bbbbbb', 'bbbbbb', 'bbbbbb']
    p.template(21, 9, bag, {'w': '#3a5cb0', 'b': '#3a5cb0'})
    p.rect(2, 22, w - 3, 51, '#f4f4fa')
    p.rect(2, 22, w - 3, 23, '#d0d0e0')
    _window(p, 5, 28, 9, 7)
    _window(p, 34, 28, 9, 7)
    p.rect(17, 34, 30, 51, OUT)
    p.rect(18, 35, 29, 51, '#78b0e8')
    p.vline(23, 35, 51, OUT); p.vline(24, 35, 51, OUT)
    p.rect(19, 36, 21, 42, '#c8e4ff'); p.rect(26, 36, 28, 42, '#c8e4ff')
    p.rect(33, 40, 44, 47, OUT)
    p.rect(34, 41, 43, 46, '#5a84d8')
    p.hline(35, 42, 43, '#ffffff'); p.hline(35, 40, 45, '#ffffff')
    p.rect(1, 52, w - 2, 54, STONE[2])
    p.hline(1, w - 2, 52, STONE[4])
    inner_outline(img)
    return img


def cabin(variant=0):
    w, h = 48, 52
    img = canvas(w, h)
    p = Pen(img)
    roof = [['#6a4a20', '#a07830', '#c8a048', '#e8c870'],
            ['#2e5a3a', '#4a8050', '#68a868', '#90cc88']][variant % 2]
    _tiled_roof(p, w, 18, roof)
    p.rect(2, 19, w - 3, 48, '#f0e6c8')
    p.rect(2, 19, w - 3, 20, '#d0c4a0')
    for x in (2, w - 3, 24):
        p.vline(x, 19, 48, WOOD[3])
        p.vline(x + 1 if x < w - 3 else x - 1, 19, 48, WOOD[2])
    _window(p, 7, 27, 11, 7)
    p.rect(29, 29, 40, 48, OUT)
    p.rect(30, 30, 39, 48, WOOD[2])
    for x in range(31, 39, 2):
        p.vline(x, 30, 48, WOOD[1])
    p.put(37, 40, '#f8e070')
    p.rect(1, 49, w - 2, 51, STONE[2])
    p.hline(1, w - 2, 49, STONE[4])
    inner_outline(img)
    return img


def cave():
    img = canvas(32, 32)
    p = Pen(img)
    for y in range(32):
        for x in range(32):
            dx = (x + 0.5 - 16) / 15.0
            dy = (y + 0.5 - 32) / 30.0
            d = dx * dx + dy * dy
            if d <= 1.0:
                if d > 0.62:
                    c = CLIFF[3] if (y % 8) > 1 else CLIFF[5]
                    if d < 0.7:
                        c = OUT
                else:
                    c = '#181018' if d < 0.45 else '#302028'
                p.put(x, y, c)
    inner_outline(img, OUT)
    return img


def fence():
    img = canvas(16, 16)
    p = Pen(img)
    for y in (6, 10):
        p.hline(0, 15, y, WOOD[4]); p.hline(0, 15, y + 1, WOOD[2])
    for x0 in (1, 12):
        p.rect(x0, 3, x0 + 2, 14, WOOD[3])
        p.vline(x0, 3, 14, WOOD[4])
        p.vline(x0 + 2, 4, 14, WOOD[1])
    inner_outline(img)
    return img


def sign():
    """Small metal town sign on two legs."""
    img = canvas(16, 16)
    p = Pen(img)
    p.vline(3, 11, 15, '#8a8a98'); p.vline(12, 11, 15, '#8a8a98')
    p.rect(1, 2, 14, 11, '#b8b8c8')
    p.rect(2, 3, 13, 10, '#f4f4f8')
    p.hline(4, 11, 5, '#d85050')
    p.hline(4, 9, 7, '#606070')
    p.hline(4, 10, 9, '#606070')
    inner_outline(img)
    return img


def chest(open_=False):
    img = canvas(16, 16)
    p = Pen(img)
    if not open_:
        p.rect(2, 4, 13, 8, WOOD[3]); p.hline(2, 13, 4, WOOD[4])
        p.rect(2, 9, 13, 14, WOOD[2])
        p.hline(2, 13, 9, '#e8b830')
        for x in (4, 11):
            p.vline(x, 4, 14, '#e8b830')
        p.rect(7, 8, 8, 10, '#f8e070')
    else:
        p.rect(2, 1, 13, 4, WOOD[2]); p.hline(2, 13, 1, WOOD[4])
        p.rect(2, 6, 13, 14, WOOD[2])
        p.rect(3, 6, 12, 8, '#2a1810')
        p.hline(2, 13, 9, '#e8b830')
        p.put(6, 6, '#fff8c0'); p.put(9, 5, '#fff8c0')
    inner_outline(img)
    return img


def pillar():
    img = canvas(16, 32)
    p = Pen(img)
    p.rect(2, 2, 13, 5, RUIN[3]); p.hline(2, 13, 2, RUIN[4])
    for y in range(6, 28):
        for x in range(4, 12):
            p.put(x, y, RUIN[4] if x < 6 else (RUIN[3] if x < 10 else RUIN[2]))
    p.rect(2, 28, 13, 31, RUIN[2]); p.hline(2, 13, 28, RUIN[3])
    for (x, y) in ((6, 10), (7, 11), (7, 12), (9, 19)):
        p.put(x, y, RUIN[1])
    for (x, y) in ((3, 2), (4, 2), (10, 2), (4, 6), (11, 27)):
        p.put(x, y, MOSS[2])
    inner_outline(img)
    return img


def altar(glow=0):
    img = canvas(32, 24)
    p = Pen(img)
    p.rect(1, 14, 30, 22, RUIN[2]); p.hline(1, 30, 14, RUIN[4])
    p.rect(5, 8, 26, 14, RUIN[3]); p.hline(5, 26, 8, RUIN[4])
    p.rect(11, 3, 20, 8, RUIN[3])
    rune = ['#38a8a0', '#58d8c8', '#a8fff0'][glow]
    p.ellipse(16, 5, 3, 2.5, rune)
    p.put(16, 4, '#ffffff')
    for x in range(8, 24, 4):
        p.put(x, 11, rune)
    inner_outline(img)
    return img


def shadow():
    img = canvas(12, 4)
    Pen(img).ellipse(6, 2, 6, 2, (0, 0, 0, 60))
    return img


def emote():
    img = canvas(10, 12)
    p = Pen(img)
    p.rect(1, 0, 8, 8, '#ffffff')
    p.put(4, 9, '#ffffff'); p.put(5, 9, '#ffffff'); p.put(4, 10, '#ffffff')
    p.vline(4, 1, 5, '#e04040'); p.vline(5, 1, 5, '#e04040')
    p.put(4, 7, '#e04040'); p.put(5, 7, '#e04040')
    Pen(img).outline(OUT)
    return img


# --------------------------------------------------------------- characters
# 16x24 frames, big-headed handheld proportions. Palette keys:
# o outline, h/H cap light/dark, w cap badge, B brim, d hair, s/S skin, e eyes,
# y scarf, j/J jacket, g/G backpack, p/P trousers, k shoes.
HEAD = {
    'down': [
        '................',
        '.....oooooo.....',
        '...ooHhhhhhHoo..',
        '..oHhhwwwwhhhHo.',
        '.oHHHHHHHHHHHHHo',
        '.oBBBBBBBBBBBBBo',
        '.oddSSSSSSSSddo.',
        '.odssessssessdo.',
        '.odssessssessdo.',
        '.odSssssssssSdo.',
        '..ooSSSSSSSSoo..',
    ],
    'up': [
        '................',
        '.....oooooo.....',
        '...ooHhhhhhHoo..',
        '..oHhhhhhhhhHo..',
        '.oHHHHHHHHHHHHHo',
        '.oHHHHHHHHHHHHHo',
        '.odddddddddddddo',
        '.odddddddddddddo',
        '.oddddddddddddo.',
        '..oddddddddddo..',
        '...ooSSSSSSoo...',
    ],
    'left': [
        '................',
        '......ooooo.....',
        '....ooHhhhhHo...',
        '...oHhhwwwwhHo..',
        '..oHHHHHHHHHHo..',
        'oBBBBBBBHHHHo...',
        '.oSSSSSddddo....',
        '.osessdddddo....',
        '.osessdddddo....',
        '.oSsssSdddo.....',
        '..ooSSSSoo......',
    ],
}
BODY = {
    'down': [
        '...ojyyyyyyjo...',
        '..oJjjjwwjjjJo..',
        '..oJjjjwwjjjJo..',
        '..osJjjjjjjJso..',
        '...oJJJJJJJJo...',
    ],
    'up': [
        '...ojyyyyyyjo...',
        '..oJjggggggjJo..',
        '..oJjgGGGGgjJo..',
        '..osJggggggJso..',
        '...oJJJJJJJJo...',
    ],
    'left': [
        '....oyyjjgo.....',
        '....ojjjjggo....',
        '....ojjsjggo....',
        '....ojJjjggo....',
        '.....oJJJJo.....',
    ],
}
LEGS = {
    'front': [
        ['....opppPPPo....', '....oppoopPo....',
         '....oppoopPo....', '....okkookko....', '....oooooooo....'],
        ['....opppPPPo....', '....okkoopPo....',
         '....ooooopPo....', '........okko....', '........oooo....'],
        ['....opppPPPo....', '....oppookko....',
         '....oppooooo....', '....okko........', '....oooo........'],
    ],
    'side': [
        ['.....oppppo.....', '.....oppPPo.....', '.....oppPPo.....',
         '....okkkkko.....', '....ooooooo.....'],
        ['.....oppppo.....', '....opppoPPo....', '...oppo..oPPo...',
         '..okkko..okko...', '..ooooo..oooo...'],
        ['.....oppppo.....', '....oPPPoppo....', '...oPPo..oppo...',
         '..okkko..okko...', '..ooooo..oooo...'],
    ],
}
for blocks in (HEAD.values(), BODY.values()):
    for block in blocks:
        for row in block:
            assert len(row) == 16, row
for legs in LEGS['front'] + LEGS['side']:
    for row in legs:
        assert len(row) == 16, row

HERO = {
    'o': '#202028', 'h': '#58b068', 'H': '#38804a', 'w': '#f8f8f8', 'B': '#2a6038',
    'd': '#4a3424', 's': '#f8d0a8', 'S': '#e0a070', 'e': '#202838', 'y': '#f8c838',
    'j': '#e85c40', 'J': '#a83c2c', 'g': '#f0c048', 'G': '#c08c28', 'p': '#4458a8',
    'P': '#2c3a72', 'k': '#3a3034',
}
NPCS = {
    'villager': dict(HERO, h='#f0d890', H='#c8a858', w='#e05050', B='#a88838', j='#68b0e0',
                     J='#3c78b0', y='#ffffff', p='#8a6038', P='#5e3e24', d='#3a2618'),
    'elder': dict(HERO, h='#e0e0e8', H='#b0b0c0', w='#e0e0e8', B='#9898a8', d='#c8c8d4',
                  j='#9070c0', J='#604890', y='#e0d0f0', g='#806098', G='#5a4070',
                  p='#604890', P='#40306a'),
    'hiker': dict(HERO, h='#a87840', H='#7a5428', w='#e8b848', B='#5a3c1c', j='#e89038',
                  J='#b06020', y='#f8f0d0', p='#5a6a3a', P='#3e4a26'),
}


def character(pal, facing, frame):
    """16x32 frame (ART_SPEC 2.1): 20 px visible figure standing on the bottom row."""
    img = canvas(16, 32)
    p = Pen(img)
    view = 'left' if facing in ('left', 'right') else facing
    head = HEAD[view][1:]          # 10 rows
    p.template(0, 12, head, pal)
    p.template(0, 22, BODY[view], pal)
    p.template(0, 27, LEGS['side' if view == 'left' else 'front'][frame], pal)
    if facing == 'right':
        img = img.transpose(0)
    return img


def build(out):
    for sub in ('props', 'buildings', 'chars', 'backdrop'):
        os.makedirs(f'{out}/{sub}', exist_ok=True)
    for i in range(3):
        palm(i).save(f'{out}/props/palm_{i}.png')
        round_tree(i * 2).save(f'{out}/props/jungle_tree_{i}.png')
    bush(0).save(f'{out}/props/bush.png')
    bush(1).save(f'{out}/props/bush_cut.png')
    bush(0, berries='#e03848').save(f'{out}/props/berry_full.png')
    bush(0).save(f'{out}/props/berry_empty.png')
    fern().save(f'{out}/props/fern.png')
    shrub(0).save(f'{out}/props/shrub_0.png')
    shrub(1).save(f'{out}/props/shrub_1.png')
    boulder().save(f'{out}/props/boulder.png')
    rock_small().save(f'{out}/props/rock.png')
    fence().save(f'{out}/props/fence.png')
    sign().save(f'{out}/props/sign.png')
    chest(False).save(f'{out}/props/chest_closed.png')
    chest(True).save(f'{out}/props/chest_open.png')
    pillar().save(f'{out}/props/pillar.png')
    for g in range(3):
        altar(g).save(f'{out}/props/altar_{g}.png')
    cave().save(f'{out}/props/cave.png')
    shadow().save(f'{out}/chars/shadow.png')
    emote().save(f'{out}/chars/emote_alert.png')
    healing_center().save(f'{out}/buildings/healing_center.png')
    shop().save(f'{out}/buildings/shop.png')
    cabin(0).save(f'{out}/buildings/cabin_0.png')
    cabin(1).save(f'{out}/buildings/cabin_1.png')
    for i in range(3):
        volcano(i).save(f'{out}/backdrop/volcano_{i}.png')
    far_peak(0).save(f'{out}/backdrop/peak_far.png')
    for facing in ('down', 'up', 'left', 'right'):
        for f in range(3):
            character(HERO, facing, f).save(f'{out}/chars/hero_{facing}_{f}.png')
        for name, pal in NPCS.items():
            character(pal, facing, 0).save(f'{out}/chars/{name}_{facing}.png')
