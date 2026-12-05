"""Helpers for packing the CC0 "Zelda-like tilesets and sprites" (ArMM1998) into the game.

The sheets in ``refs/zelda_like`` use a tiny palette (about 30 colours) on a 16x16 grid.
This module cuts them into one deduplicated tile atlas, recolours roofs/clothes by palette
swap, and generates the few pieces the sheets do not contain (shore, dirt path, tall grass)
from the very same colours so everything matches.
"""
from __future__ import annotations

import os
from PIL import Image
import numpy as np

T = 16


def load(path: str) -> Image.Image:
    return Image.open(path).convert('RGBA')


def rgb(hexstr: str, a: int = 255):
    h = hexstr.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def tile(img: Image.Image, c: int, r: int, w: int = 1, h: int = 1) -> Image.Image:
    return img.crop((c * T, r * T, (c + w) * T, (r + h) * T))


def alpha_bbox(img: Image.Image, min_alpha: int = 1):
    a = np.array(img)[:, :, 3]
    ys, xs = np.where(a >= min_alpha)
    if len(xs) == 0:
        return None
    return xs.min(), ys.min(), xs.max() + 1, ys.max() + 1


def trim(img: Image.Image) -> Image.Image:
    bb = alpha_bbox(img)
    return img.crop(bb) if bb else img


def pad_to_tiles(img: Image.Image, anchor: str = 'bottom') -> Image.Image:
    """Pad to a multiple of 16 in both directions; the sprite is centred horizontally and
    kept on the bottom edge so building walls land on a tile row."""
    w = -(-img.width // T) * T
    h = -(-img.height // T) * T
    out = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    x = (w - img.width) // 2
    y = h - img.height if anchor == 'bottom' else 0
    out.alpha_composite(img, (x, y))
    return out


def recolor(img: Image.Image, mapping: dict, region=None) -> Image.Image:
    """Palette swap. ``mapping`` maps (r,g,b) -> (r,g,b); ``region(x, y)`` limits the swap."""
    arr = np.array(img).copy()
    h, w = arr.shape[:2]
    for y in range(h):
        for x in range(w):
            if arr[y, x, 3] == 0:
                continue
            if region is not None and not region(x, y):
                continue
            key = tuple(int(v) for v in arr[y, x, :3])
            if key in mapping:
                arr[y, x, :3] = mapping[key]
    return Image.fromarray(arr, 'RGBA')


def hexmap(pairs: dict) -> dict:
    out = {}
    for k, v in pairs.items():
        out[rgb(k)[:3]] = rgb(v)[:3]
    return out


def shade(img: Image.Image, factor: float) -> Image.Image:
    arr = np.array(img).astype(float)
    arr[:, :, :3] *= factor
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), 'RGBA')


def grade(img: Image.Image, sat: float = 0.80, val: float = 0.90, hue_shift: float = 5.0) -> Image.Image:
    """Global colour grade of the whole tile sheet: calmer saturation, slightly darker, greens nudged toward teal."""
    import colorsys
    a = np.array(img.convert('RGBA')).astype(np.float32) / 255.0
    r, g, b, al = a[..., 0], a[..., 1], a[..., 2], a[..., 3]
    mx, mn = a[..., :3].max(-1), a[..., :3].min(-1)
    v = mx
    d = mx - mn
    s = np.where(mx > 0, d / np.maximum(mx, 1e-6), 0)
    h = np.zeros_like(mx)
    dd = np.maximum(d, 1e-6)
    h = np.where(mx == r, ((g - b) / dd) % 6, np.where(mx == g, (b - r) / dd + 2, (r - g) / dd + 4)) / 6.0
    green = ((h > 0.18) & (h < 0.45)).astype(np.float32)
    h = (h + green * hue_shift / 360.0) % 1.0
    s = np.clip(s * sat, 0, 1)
    v = np.clip(v * val, 0, 1)
    i = np.floor(h * 6).astype(int) % 6
    f = h * 6 - np.floor(h * 6)
    p_, q_, t_ = v * (1 - s), v * (1 - f * s), v * (1 - (1 - f) * s)
    rr = np.choose(i, [v, q_, p_, p_, t_, v])
    gg = np.choose(i, [t_, v, v, q_, p_, p_])
    bb = np.choose(i, [p_, p_, t_, v, v, q_])
    out = np.stack([rr, gg, bb, al], -1)
    return Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA')


class Atlas:
    """Deduplicated 16x16 tile atlas. gid 0 is the empty tile; gid n is cell n-1."""

    def __init__(self):
        self.tiles: list[Image.Image] = []
        self.index: dict[bytes, int] = {}
        self.anims: dict[int, list[int]] = {}

    def add(self, im: Image.Image) -> int:
        assert im.size == (T, T), im.size
        a = np.array(im)
        if a[:, :, 3].max() == 0:
            return 0
        a = a.copy()
        a[a[:, :, 3] == 0] = 0  # normalise fully transparent pixels so duplicates match
        key = a.tobytes()
        if key not in self.index:
            self.tiles.append(Image.fromarray(a, 'RGBA'))
            self.index[key] = len(self.tiles)
        return self.index[key]

    def stamp(self, img: Image.Image) -> list[list[int]]:
        """Cut an image whose size is a multiple of 16 into a grid of gids."""
        assert img.width % T == 0 and img.height % T == 0, img.size
        return [[self.add(img.crop((x, y, x + T, y + T))) for x in range(0, img.width, T)]
                for y in range(0, img.height, T)]

    def animation(self, frames: list[Image.Image], fps: float = 6.0) -> int:
        ids = [self.add(f) for f in frames]
        if len(set(ids)) > 1:
            self.anims[ids[0]] = ids + [int(fps * 100)]
        return ids[0]

    def save(self, png_path: str, anim_path: str, cols: int = 16):
        n = len(self.tiles)
        rows = -(-n // cols)
        sheet = Image.new('RGBA', (cols * T, rows * T), (0, 0, 0, 0))
        for i, t in enumerate(self.tiles):
            sheet.paste(t, ((i % cols) * T, (i // cols) * T))
        os.makedirs(os.path.dirname(png_path), exist_ok=True)
        sheet = grade(sheet)
        sheet.save(png_path, optimize=True)
        with open(anim_path, 'w', encoding='utf-8') as f:
            f.write('# gid frame_gid... fps_x100 (generated by tools/sprites/import_zelda_like.py)\n')
            for gid, row in sorted(self.anims.items()):
                f.write(str(gid) + ' ' + ' '.join(str(v) for v in row) + '\n')
        return n


# --------------------------------------------------------------------- procedural pieces

NEIGHBOURS = ('N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW')


def _inside(n: dict, x: int, y: int, r: int = 5, rc: int = 4) -> bool:
    """True if pixel (x, y) (may lie one tile outside) belongs to the shape."""
    if x < 0 or x > 15 or y < 0 or y > 15:
        ny = 'N' if y < 0 else ('S' if y > 15 else '')
        nx = 'W' if x < 0 else ('E' if x > 15 else '')
        return n[ny + nx]
    fx, fy = x + 0.5, y + 0.5
    # convex corners: both orthogonal neighbours absent -> round the corner
    for (cy, cx, vy, vx, name) in ((0, 0, 'N', 'W', 'NW'), (0, 16, 'N', 'E', 'NE'),
                                   (16, 0, 'S', 'W', 'SW'), (16, 16, 'S', 'E', 'SE')):
        if not n[vy] and not n[vx]:
            ox = cx + (r if cx == 0 else -r)
            oy = cy + (r if cy == 0 else -r)
            in_corner = (fx < r if cx == 0 else fx > 16 - r) and (fy < r if cy == 0 else fy > 16 - r)
            if in_corner and (fx - ox) ** 2 + (fy - oy) ** 2 > r * r:
                return False
        elif n[vy] and n[vx] and not n[name]:
            # concave corner: a small notch of "outside" in the tile corner
            if (fx - cx) ** 2 + (fy - cy) ** 2 < rc * rc:
                return False
    return True


def blob_tile(n: dict, inner: Image.Image, outer: Image.Image, ring_in, ring_in2=None,
              ring_out=None) -> Image.Image:
    """Compose one autotile cell. ``n`` maps the 8 compass names to "same kind as me".

    inner/outer: 16x16 textures; ring_in: colour of the 1px outline inside the shape,
    ring_in2: optional second ring, ring_out: 1px outline drawn on the outside."""
    ins = np.array(inner)
    out = np.array(outer).copy()
    res = out.copy()

    def inside(x, y):
        return _inside(n, x, y)

    def ring1(x, y):
        return inside(x, y) and not all(inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))

    for y in range(16):
        for x in range(16):
            if inside(x, y):
                px = ins[y, x].copy()
                if ring1(x, y):
                    px[:3] = ring_in[:3]
                    px[3] = 255
                elif ring_in2 is not None and any(ring1(x + dx, y + dy)
                                                  for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    px[:3] = ring_in2[:3]
                    px[3] = 255
                res[y, x] = px
            elif ring_out is not None and any(inside(x + dx, y + dy)
                                              for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                res[y, x, :3] = ring_out[:3]
                res[y, x, 3] = 255
    return Image.fromarray(res, 'RGBA')


_G_OUT, _G_DARK, _G_MID, _G_LIGHT, _G_TIP = (rgb('#123a22'), rgb('#1d5a30'), rgb('#2a7a3c'), rgb('#44a050'),
                                              rgb('#a6e0a0'))


_B_OUT, _B_DARK, _B_MID, _B_LIGHT, _B_TIP = (rgb('#164a2a'), rgb('#2a8040'), rgb('#3fa856'), rgb('#6ccd72'),
                                             rgb('#c4f4b8'))


def grass_bush(size: int = 16, seed: int = 0) -> Image.Image:
    """A tall-grass bush: a dark mound at the bottom with long pointed blades fanning up and out, outlined."""
    import math
    from PIL import ImageDraw
    SS = 8
    W_ = H_ = size
    bx, by = W_ / 2.0, H_ - 3.2                       # root of the blades
    # (angle in degrees from "right", clockwise; length; base half-width)
    blades = [(-172, 6.6, 1.3), (-150, 8.6, 1.5), (-122, 10.4, 1.6), (-96, 11.2, 1.7), (-70, 10.6, 1.6),
              (-42, 8.8, 1.5), (-16, 6.8, 1.3), (-100, 7.0, 1.4), (-82, 7.4, 1.4)]
    if seed:
        blades = [(a_ + (6 if k % 2 else -5), l_ * (1.05 if k % 3 == 0 else 0.95), w_) for k, (a_, l_, w_) in enumerate(blades)]
    ids = np.full((H_, W_), -1, int)
    cover = np.zeros((H_, W_), float)
    for i, (deg, L, wm) in enumerate(blades):
        ang = math.radians(deg)
        ca, sa = math.cos(ang), math.sin(ang)
        steps = (0.0, 0.25, 0.55, 0.8, 1.0)
        ws = (wm, wm * 0.95, wm * 0.62, wm * 0.3, 0.0)
        left = [(bx + ca * L * t - sa * w, by + sa * L * t + ca * w) for t, w in zip(steps, ws)]
        right = [(bx + ca * L * t + sa * w, by + sa * L * t - ca * w) for t, w in zip(steps, ws)]
        poly = left + right[::-1][1:]
        m = Image.new('L', (W_ * SS, H_ * SS), 0)
        ImageDraw.Draw(m).polygon([(x * SS, y * SS) for x, y in poly], fill=255)
        cov = np.array(m.resize((W_, H_), Image.BOX)).astype(float) / 255.0
        upd = (cov > 0.4) & (cov >= cover)
        ids[upd] = i
        cover[upd] = cov[upd]
    m = Image.new('L', (W_ * SS, H_ * SS), 0)                # the mound the blades grow from
    ImageDraw.Draw(m).ellipse([(bx - 5.8) * SS, (by - 2.6) * SS, (bx + 5.8) * SS, (by + 2.9) * SS], fill=255)
    mound = np.array(m.resize((W_, H_), Image.BOX)) > 110
    ids[mound & (ids < 0)] = 99
    def inside(x, y):
        return 0 <= x < W_ and 0 <= y < H_ and ids[y, x] >= 0
    im = Image.new('RGBA', (W_, H_), (0, 0, 0, 0))
    px = im.load()
    for y in range(H_):
        for x in range(W_):
            if ids[y, x] < 0:
                continue
            if ids[y, x] == 99:
                px[x, y] = _B_DARK
                continue
            col = _B_MID
            if (not inside(x - 1, y)) or ids[y, x - 1] not in (-1, ids[y, x]):
                col = _B_LIGHT
            if (not inside(x + 1, y)) or ids[y, x + 1] not in (ids[y, x], 99):
                col = _B_DARK
            if y < by - 5 and col == _B_LIGHT:
                col = _B_TIP if (x + y) % 2 == 0 else _B_LIGHT
            px[x, y] = col
    out = Image.new('RGBA', (W_, H_), (0, 0, 0, 0))
    out.paste(im, (0, 0))
    op = out.load()
    for y in range(H_):                                   # dark seams between blades and the outer outline
        for x in range(W_):
            if ids[y, x] >= 0:
                continue
            for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if inside(nx, ny):
                    op[x, y] = _B_OUT
                    break
    for y in range(H_):
        for x in range(W_):
            if ids[y, x] >= 0 and x + 1 < W_ and ids[y, x + 1] >= 0 and ids[y, x + 1] != ids[y, x] \
                    and 99 not in (ids[y, x], ids[y, x + 1]):
                op[x + 1, y] = _B_OUT
    return out


_TUFTS = None


def ninja_tuft(variant: int = 0, darken: float = 0.74) -> Image.Image:
    """Spiky tall-grass tuft from the CC0 Ninja Adventure pack (Pixel-boy & AAA), darkened to sit in the map's palette."""
    global _TUFTS
    if _TUFTS is None:
        import os
        _TUFTS = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data',
                                         'ninja_grass_tufts.png')).convert('RGBA')
    t = _TUFTS.crop(((variant % 4) * 16, 0, (variant % 4) * 16 + 16, 16)).copy()
    px = t.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (int(r * darken * 0.62), int(g * darken * 0.95), int(b * darken * 1.25), a)
    return t


def tall_grass_tile(base: Image.Image, on=(True, True, True, True), sway: int = 0, variant: int = 0) -> Image.Image:
    """Plain ground with one Ninja Adventure tuft on it (left off when fewer than two quarters are in the patch)."""
    im = base.copy()
    if sum(on) >= 2:
        im.alpha_composite(ninja_tuft(variant))
    return im


def grass_front_tile(sway: int = 0) -> Image.Image:
    """Tuft layer drawn over the player's legs and lower body; the renderer uses only its bottom rows."""
    im = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    im.alpha_composite(ninja_tuft(1))
    return im


def steps_tile(light, mid, dark, darkest, left_rail=True, right_rail=True) -> Image.Image:
    """Eight-pixel period stone steps seen from the front (horizontal bands)."""
    im = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    px = im.load()
    for y in range(T):
        band = y % 8
        col = light if band < 2 else (mid if band < 6 else dark if band < 7 else darkest)
        for x in range(T):
            px[x, y] = col
        if left_rail:
            px[0, y] = darkest
        if right_rail:
            px[T - 1, y] = darkest
    return im


def plank_deck_tiles(deck: Image.Image) -> Image.Image:
    """Wooden bridge deck turned 90 degrees so planks run across an east-west bridge."""
    return deck.transpose(Image.Transpose.ROTATE_90)


def glow(radius: int, colour, alpha: int = 90) -> Image.Image:
    size = radius * 2
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = im.load()
    for y in range(size):
        for x in range(size):
            d = ((x + 0.5 - radius) ** 2 + (y + 0.5 - radius) ** 2) ** 0.5 / radius
            if d < 1:
                px[x, y] = (colour[0], colour[1], colour[2], int(alpha * (1 - d) ** 1.5))
    return im
