"""Terrain tiles (16x16) and autotile sheets for the MONSTERRA overworld.

Art direction: early-2000s handheld (GBA) look — soft mint grass with a fine
diagonal speckle, clean dark outlines, bright but slightly desaturated colours
and banded (not dithered-gradient) shading. All art is original.
"""
import math
import os

from pixel import Pen, canvas, rng, bayer

T = 16

# Palettes, dark -> light
GRASS = ['#3d7a5a', '#5e9e7c', '#80c49c', '#94d4ac', '#b4e8c4']
GRASS_DARK = ['#356c4e', '#4f8c6a', '#6cb08a', '#82c29e', '#a0dab4']
TALL = ['#1c4a2c', '#2c6a3c', '#3f8a4c', '#5cac60', '#88d07c', '#b0e898']
SAND = ['#9a7848', '#c8a868', '#e0c888', '#ecd8a0', '#f8ecc4']
STONE = ['#585868', '#8a8a9a', '#aeaebc', '#c8c8d4', '#e4e4ec']
WATER = ['#284878', '#3868b8', '#4e88e0', '#6aa4f0', '#98c8f8', '#e8f6ff']
CLIFF = ['#3a2018', '#6a3c26', '#965a38', '#b87850', '#d49c6c', '#ecc494']
ROCK = ['#3c2a20', '#5e4232', '#806048', '#a07c5c', '#bc9a74']
RUIN = ['#40485a', '#6a7286', '#8e96a8', '#b0b6c4', '#d0d4dc']
MOSS = ['#3f7a4a', '#5a9e5a', '#80c070']
WOOD = ['#4a2c18', '#7a4c28', '#a87038', '#c89458', '#e4b878']
SKY = ['#90c8f0', '#a6d6f6', '#c4e6fa', '#ffffff']
JUNGLE = ['#24543a', '#2f6a48', '#3c8058', '#4e9868']
LINE = '#26303a'


def noise16(seed):
    r = rng(seed)
    return [[r.random() for _ in range(16)] for _ in range(16)]


def speckle(x, y):
    """GBA-style grass texture: short diagonal ticks on an offset 8x4 lattice."""
    k = y // 4
    lx = (x - (k % 2) * 4) % 8
    ly = y % 4
    if (lx, ly) in ((1, 2), (2, 1)):
        return 1
    if (lx, ly) == (3, 1):
        return 2
    return 0


def grass_tile(seed, variant=0, base=None):
    g = GRASS if base is None else base
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        for x in range(T):
            s = speckle(x, y)
            c = g[2]
            if s == 1:
                c = g[1]
            elif s == 2:
                c = g[3]
            p.put(x, y, c)
    r = rng(seed)
    if variant == 1:  # small tuft
        for (x, y) in ((5, 9), (6, 8), (7, 9), (10, 5), (11, 4), (12, 5)):
            p.put(x, y, g[1])
        p.put(6, 7, g[4]); p.put(11, 3, g[4])
    elif variant == 2:  # tiny pebbles
        for (x, y) in ((4, 11), (11, 6)):
            p.put(x, y, '#a8b8b0'); p.put(x + 1, y, '#d8e4dc'); p.put(x, y + 1, g[0])
    elif variant == 3:  # soft lighter patch
        for y in range(3, 13):
            for x in range(3, 13):
                if (x - 8) ** 2 + (y - 8) ** 2 < 22 and bayer(x, y) < 0.35:
                    p.put(x, y, g[3])
    return img


CLUMP = [
    '..a..a..',
    '.aba.ab.',
    '.abbabba',
    'abbcbbca',
    'abccbccb',
    'bccdccdc',
    'cddddddc',
    '.dd..dd.',
]


def tall_grass_tile(frame=0, overlay=False):
    img = canvas(T, T)
    p = Pen(img)
    pal = {'a': TALL[5], 'b': TALL[4], 'c': TALL[3], 'd': TALL[1]}
    if frame == 1:
        pal = {'a': '#d8f8b8', 'b': TALL[5], 'c': TALL[4], 'd': TALL[2]}
    if not overlay:
        p.rect(0, 0, 15, 15, TALL[2])
    for oy, offs in ((0, (0, 8)), (8, (4, 12))):
        for ox in offs:
            for j, row in enumerate(CLUMP):
                for i, ch in enumerate(row):
                    yy = oy + j
                    if ch in pal and not (overlay and yy < 9):
                        p.put((ox + i) % 16, yy, pal[ch])
    return img


def flower_tile(seed):
    img = grass_tile(seed + 100)
    p = Pen(img)
    petal_sets = [('#f05a5a', '#ff9a9a'), ('#f8d040', '#fff0a0'), ('#f0f0f8', '#ffffff'),
                  ('#e070c0', '#f8a8e0')]
    spots = [(4, 4), (11, 4), (4, 11), (11, 11)]
    r = rng(seed)
    for k, (x, y) in enumerate(spots):
        if seed == 2 and k % 2:
            continue
        col, hi = petal_sets[(seed + k) % len(petal_sets)] if seed != 0 else petal_sets[0]
        p.put(x - 1, y + 2, TALL[3]); p.put(x + 1, y + 2, TALL[3]); p.put(x, y + 2, TALL[2])
        for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
            p.put(x + dx, y + dy, col)
        p.put(x - 1, y - 1, '#a04040' if col == '#f05a5a' else GRASS[1])
        p.put(x, y - 1, hi)
        p.put(x, y, '#f8e070' if col != '#f8d040' else '#e08830')
        r.random()
    return img


def sky_tile(cloud=False):
    img = canvas(T, T)
    p = Pen(img)
    p.rect(0, 0, 15, 15, SKY[1])
    if cloud:
        for x in range(3, 13):
            p.put(x, 9, SKY[3])
        for x in range(5, 10):
            p.put(x, 8, SKY[3])
        for x in range(2, 14):
            p.put(x, 10, SKY[2])
    return img


def textured(seed, pal, base_idx=2, lo=0.12, hi=0.9):
    img = canvas(T, T)
    p = Pen(img)
    n = noise16(seed)
    for y in range(T):
        for x in range(T):
            v = n[y][x]
            c = pal[base_idx]
            if v < lo:
                c = pal[base_idx - 1]
            elif v > hi:
                c = pal[base_idx + 1]
            p.put(x, y, c)
    return img


def mountain_rock():
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        for x in range(T):
            band = (y + (x // 4) * 2) % 6
            c = ROCK[3] if band in (0, 1) else ROCK[2]
            if band == 5:
                c = ROCK[1]
            p.put(x, y, c)
    return img


def jungle_floor():
    return grass_tile(77, base=[JUNGLE[0], JUNGLE[1], JUNGLE[2], JUNGLE[3], '#62ac7a'])


def ruins_floor(variant):
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        for x in range(T):
            lx, ly = x % 8, y % 8
            c = RUIN[3]
            if lx == 7 or ly == 7:
                c = RUIN[1]
            elif lx == 0 or ly == 0:
                c = RUIN[4]
            elif lx == 6 or ly == 6:
                c = RUIN[2]
            p.put(x, y, c)
    if variant == 1:
        for i in range(5):
            p.put(3 + i, 3 + i, RUIN[1])
        for (x, y) in ((10, 11), (11, 11), (12, 12), (2, 13)):
            p.put(x, y, MOSS[1])
    return img


def ruins_wall():
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        for x in range(T):
            row = y // 4
            off = 4 if row % 2 else 0
            lx = (x + off) % 8
            ly = y % 4
            c = RUIN[2]
            if ly == 3 or lx == 7:
                c = RUIN[0]
            elif ly == 0:
                c = RUIN[3]
            p.put(x, y, c)
    for x in range(T):
        p.put(x, 0, MOSS[2] if x % 3 else MOSS[1])
        if x % 4 == 1:
            p.put(x, 1, MOSS[1])
    return img


# ---------------------------------------------------------------- autotiles
def _island_distance(x, y, size=48, r=5.0):
    px, py = x + 0.5, y + 0.5
    cx = min(max(px, r), size - r)
    cy = min(max(py, r), size - r)
    if (px < r or px > size - r) and (py < r or py > size - r):
        return r - math.hypot(px - cx, py - cy)
    return min(px, py, size - px, size - py)


def _inner_distance(x, y):
    px, py = x + 0.5, y + 0.5
    d = 99.0
    for cx, cy in ((0, 0), (16, 0), (0, 16), (16, 16)):
        d = min(d, math.hypot(px - cx, py - cy))
    return d


def autotile_sheet(color_fn):
    """48x64 sheet: rows 0-2 a 3x3 island, row 3 col 0 the inner-corner tile."""
    img = canvas(48, 64)
    p = Pen(img)
    for y in range(48):
        for x in range(48):
            d = _island_distance(x, y)
            if d > 0:
                p.put(x, y, color_fn(d, x % 16, y % 16))
    for y in range(16):
        for x in range(16):
            p.put(x, 48 + y, color_fn(_inner_distance(x, y), x, y))
    return img


def path_color(d, x, y):
    """Sandy path with a darker rim and little '+' grit marks."""
    if d < 1.0:
        return SAND[1]
    c = SAND[3]
    lx, ly = (x + (y // 8) * 4) % 8, y % 8
    if (lx, ly) in ((2, 2), (1, 3), (3, 3), (2, 4)):
        c = SAND[2] if (lx, ly) != (2, 3) else SAND[1]
    if (lx, ly) == (6, 6):
        c = SAND[4]
    if d < 2.0:
        c = SAND[2]
    return c


COBBLE_LAYOUT = [
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    'AAAAAAA.BBBBBBB.',
    '................',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    'CCC.DDDDDDD.CCCC',
    '................',
]


def cobble_color(d, x, y):
    if d < 1.0:
        return STONE[0]
    if d < 2.0:
        return STONE[2]
    ch = COBBLE_LAYOUT[y][x]
    if ch == '.':
        return STONE[1]
    if COBBLE_LAYOUT[(y - 1) % 16][x] != ch or COBBLE_LAYOUT[y][(x - 1) % 16] != ch:
        return STONE[4]
    if COBBLE_LAYOUT[(y + 1) % 16][x] != ch or COBBLE_LAYOUT[y][(x + 1) % 16] != ch:
        return STONE[2]
    return STONE[3]


def water_color(frame):
    def fn(d, x, y):
        if d < 1.0:
            return WATER[0]
        if d < 2.0:
            return WATER[4]
        if d < 3.0:
            return WATER[3]
        xx = (x + frame * 4) % 16
        c = WATER[2]
        # GBA-like ripple lines: short light dashes with a darker underline
        for wy, a, b in ((3, 2, 7), (11, 9, 14)):
            if y == wy and a <= xx <= b:
                c = WATER[4]
            elif y == wy + 1 and a + 1 <= xx <= b + 1:
                c = WATER[1]
        if y == 7 and xx in (12, 13) or y == 15 and xx in (3, 4):
            c = WATER[5]
        return c
    return fn


def high_rim_color(d, x, y):
    if d < 1.0:
        return LINE
    if d < 2.0:
        return CLIFF[3]
    if d < 3.0:
        return CLIFF[4]
    return None


# --------------------------------------------------------------- cliff face
def cliff_face_sheet():
    """3x3 variants: columns left end / middle / right end, rows top / middle / bottom."""
    img = canvas(48, 48)
    p = Pen(img)
    for vy in range(3):
        for vx in range(3):
            ox, oy = vx * 16, vy * 16
            for y in range(16):
                for x in range(16):
                    # irregular rock slabs: varying widths per band, lit top-left, dark seams
                    band_i = y // 6
                    by = y % 6
                    off = (0, 4, 9)[band_i % 3]
                    widths = (7, 5, 4) if band_i % 2 else (5, 6, 5)
                    pos = (x + off) % 16
                    acc = 0
                    lx = 0
                    w = widths[0]
                    for wv in widths:
                        if pos < acc + wv:
                            lx = pos - acc
                            w = wv
                            break
                        acc += wv
                    c = CLIFF[3]
                    if by == 0:
                        c = CLIFF[1]
                    elif by == 1:
                        c = CLIFF[5] if 0 < lx < w - 1 else CLIFF[4]
                    elif by == 5:
                        c = CLIFF[2]
                    if lx == 0 and by != 0:
                        c = CLIFF[1]
                    elif lx == 1 and by not in (0, 5):
                        c = CLIFF[4]
                    elif lx == w - 1 and by not in (0,):
                        c = CLIFF[2]
                    if (lx in (1, w - 1)) and by == 1:
                        c = CLIFF[2]
                    p.put(ox + x, oy + y, c)
            if vy == 0:
                for x in range(16):
                    depth = 3 + (1 if x % 5 == 2 else 0)
                    for y in range(depth):
                        p.put(ox + x, oy + y, GRASS[2] if y < depth - 1 else GRASS[1])
                    p.put(ox + x, oy, GRASS[3])
                    p.put(ox + x, oy + depth, LINE)
            if vy == 2:
                for x in range(16):
                    p.put(ox + x, oy + 15, LINE)
                    p.put(ox + x, oy + 14, CLIFF[1])
            if vx == 0:
                for y in range(16):
                    p.put(ox, oy + y, LINE)
            if vx == 2:
                for y in range(16):
                    p.put(ox + 15, oy + y, LINE)
                    p.put(ox + 14, oy + y, CLIFF[2])
    return img


def stairs_tile():
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        p.put(0, y, LINE); p.put(1, y, CLIFF[2]); p.put(2, y, CLIFF[3])
        p.put(15, y, LINE); p.put(14, y, CLIFF[1]); p.put(13, y, CLIFF[2])
    for step in range(4):
        y0 = step * 4
        for x in range(3, 13):
            p.put(x, y0, '#f4e0b8')
            p.put(x, y0 + 1, '#e0c494')
            p.put(x, y0 + 2, '#c0a070')
            p.put(x, y0 + 3, '#6a4a30')
    return img


def waterfall_tile(frame, top=False):
    img = canvas(T, T)
    p = Pen(img)
    n = noise16(77)
    for y in range(T):
        for x in range(T):
            yy = (y - frame * 4) % 16
            c = WATER[3]
            if x % 4 == 1:
                c = WATER[4]
            if x % 4 == 3:
                c = WATER[2]
            if n[yy][x] > 0.86:
                c = WATER[5]
            p.put(x, y, c)
    if top:
        for x in range(T):
            p.put(x, 0, LINE)
            p.put(x, 1, WATER[5])
            p.put(x, 2, WATER[4] if (x + frame) % 3 else WATER[5])
    return img


def foam_tile(frame):
    img = canvas(T, T)
    p = Pen(img)
    for y in range(0, 6):
        for x in range(T):
            if y < 2 or (x + frame * 3 + y * 5) % 7 < 4 - y // 2:
                p.put(x, y, WATER[5] if (x + y + frame) % 3 else WATER[4])
    return img


def bridge_tile(vertical=False):
    img = canvas(T, T)
    p = Pen(img)
    for y in range(T):
        for x in range(T):
            a, b = (y, x) if vertical else (x, y)
            if 2 <= b <= 13:
                plank = a % 4
                c = WOOD[3]
                if plank == 3:
                    c = WOOD[1]
                elif plank == 0:
                    c = WOOD[4]
                if b == 13:
                    c = LINE
                elif b == 12:
                    c = WOOD[2]
                if b == 2:
                    c = LINE
                p.put(x, y, c)
            elif b in (0, 1, 14, 15):
                post = a % 8 in (0, 1)
                if post:
                    p.put(x, y, WOOD[2] if b in (1, 14) else LINE)
                elif b in (1, 14):
                    p.put(x, y, WOOD[1])
    return img


def ledge_tile():
    """One-way ledge: grass that ends in a short earth lip."""
    img = grass_tile(55)
    p = Pen(img)
    for x in range(T):
        p.put(x, 8, GRASS[3])
        p.put(x, 9, GRASS[2])
        p.put(x, 10, LINE)
        p.put(x, 11, '#c88858')
        p.put(x, 12, '#a86a40')
        p.put(x, 13, LINE)
        p.put(x, 14, GRASS[1])
    return img


def build(out):
    os.makedirs(out, exist_ok=True)
    for i in range(4):
        grass_tile(10 + i, variant=i).save(f'{out}/grass_{i}.png')
    tall_grass_tile(0).save(f'{out}/tallgrass_0.png')
    tall_grass_tile(1).save(f'{out}/tallgrass_1.png')
    tall_grass_tile(0, overlay=True).save(f'{out}/tallgrass_overlay.png')
    for i in range(3):
        flower_tile(i).save(f'{out}/flowers_{i}.png')
    sky_tile(False).save(f'{out}/sky_0.png')
    sky_tile(True).save(f'{out}/sky_1.png')
    mountain_rock().save(f'{out}/mountain_rock.png')
    jungle_floor().save(f'{out}/jungle_floor.png')
    ruins_floor(0).save(f'{out}/ruins_floor_0.png')
    ruins_floor(1).save(f'{out}/ruins_floor_1.png')
    ruins_wall().save(f'{out}/ruins_wall.png')
    autotile_sheet(path_color).save(f'{out}/path_auto.png')
    autotile_sheet(cobble_color).save(f'{out}/cobble_auto.png')
    for f in range(4):
        autotile_sheet(water_color(f)).save(f'{out}/water_auto_{f}.png')
        waterfall_tile(f).save(f'{out}/waterfall_{f}.png')
        waterfall_tile(f, top=True).save(f'{out}/waterfall_top_{f}.png')
        foam_tile(f).save(f'{out}/foam_{f}.png')
    autotile_sheet(high_rim_color).save(f'{out}/high_auto.png')
    cliff_face_sheet().save(f'{out}/cliff_face.png')
    stairs_tile().save(f'{out}/stairs.png')
    bridge_tile(False).save(f'{out}/bridge_h.png')
    bridge_tile(True).save(f'{out}/bridge_v.png')
    ledge_tile().save(f'{out}/ledge.png')
