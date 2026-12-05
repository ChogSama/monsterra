"""Small pixel-art drawing helpers used by the MONSTERRA sprite generator.

These helpers only run offline to produce PNG files; the game itself loads the
resulting PNG sprites and never draws art procedurally.
"""
import math
import random

from PIL import Image


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def canvas(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


class Pen:
    def __init__(self, img):
        self.img = img
        self.w, self.h = img.size
        self.px = img.load()

    def put(self, x, y, c):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h and c is not None:
            if isinstance(c, str):
                c = hexc(c)
            self.px[x, y] = c

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[x, y]
        return (0, 0, 0, 0)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, c)

    def hline(self, x0, x1, y, c):
        for x in range(x0, x1 + 1):
            self.put(x, y, c)

    def vline(self, x, y0, y1, c):
        for y in range(y0, y1 + 1):
            self.put(x, y, c)

    def ellipse(self, cx, cy, rx, ry, color_fn):
        """Filled ellipse; color_fn(nx, ny) gets normalized coords in [-1,1]."""
        for y in range(int(cy - ry) - 1, int(cy + ry) + 2):
            for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
                nx = (x + 0.5 - cx) / rx
                ny = (y + 0.5 - cy) / ry
                if nx * nx + ny * ny <= 1.0:
                    c = color_fn(nx, ny) if callable(color_fn) else color_fn
                    self.put(x, y, c)

    def template(self, x0, y0, rows, pal):
        """Blit a hand-drawn pixel template (list of strings, palette dict)."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in pal and pal[ch] is not None:
                    self.put(x0 + i, y0 + j, pal[ch])

    def outline(self, color, diagonal=False):
        """Add a 1px outline outside every opaque pixel."""
        src = self.img.copy().load()
        c = hexc(color) if isinstance(color, str) else color
        for y in range(self.h):
            for x in range(self.w):
                if src[x, y][3] != 0:
                    continue
                nbrs = [(1, 0), (-1, 0), (0, 1), (0, -1)]
                if diagonal:
                    nbrs += [(1, 1), (-1, -1), (1, -1), (-1, 1)]
                for dx, dy in nbrs:
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < self.w and 0 <= yy < self.h and src[xx, yy][3] > 0:
                        self.px[x, y] = c
                        break


def shade(levels, t):
    """Pick a color from a dark->light list with t in [0,1]."""
    t = max(0.0, min(0.999, t))
    return levels[int(t * len(levels))]


def bayer(x, y):
    m = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]
    return (m[y % 4][x % 4] + 0.5) / 16.0


def rng(seed):
    return random.Random(seed)


def save(img, path, scale=1):
    if scale != 1:
        img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    img.save(path)


def dist(ax, ay, bx, by):
    return math.hypot(ax - bx, ay - by)
