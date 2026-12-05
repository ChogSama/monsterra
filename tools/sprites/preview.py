"""Renders map layers with the atlas so the layout can be checked by eye."""
import re
import shlex

import numpy as np
from PIL import Image, ImageDraw

from zelda_kit import T

COLL = {'C': (200, 60, 60), 'w': (60, 120, 220), 'F': (120, 200, 255), 'Y': (20, 90, 20), 'X': (255, 160, 0),
        'f': (200, 200, 0), 'T': (255, 255, 255), '"': (120, 255, 120), 'B': (180, 120, 40), 'P': (200, 150, 90),
        'K': (160, 160, 180)}


def render_map(art, m, collision=False, scale=1):
    tiles = art.atlas.tiles
    im = Image.new('RGBA', (m.w * T, m.h * T), (20, 20, 28, 255))
    for layer in (m.G, m.D, m.O):
        for r in range(m.h):
            for c in range(m.w):
                g = int(layer[r][c])
                if g:
                    im.alpha_composite(tiles[g - 1], (c * T, r * T))
    for r in range(m.h):
        for c in range(m.w):
            pass
    if collision:
        ov = Image.new('RGBA', im.size, (0, 0, 0, 0))
        d = ImageDraw.Draw(ov)
        for r in range(m.h):
            for c in range(m.w):
                col = COLL.get(m.C[r][c])
                if col:
                    d.rectangle([c * T, r * T, c * T + T - 1, r * T + T - 1], fill=col + (90,))
        im.alpha_composite(ov)
    d = ImageDraw.Draw(im)
    for line in m.objs:
        try:
            tk = shlex.split(line)
        except ValueError:
            continue
        kind = tk[0]
        at = dict(t.split('=', 1) for t in tk if '=' in t and not t.startswith('"'))
        nums = [int(t) for t in tk[1:] if re.fullmatch(r'-?\d+', t)]
        if kind in ('zone', 'encounter') or len(nums) < 2:
            continue
        c, r = nums[0], nums[1]
        w, h = int(at.get('w', 1)), int(at.get('h', 1))
        name = None
        if kind == 'npc':
            name = f'chars/{tk[1]}_{at.get("dir", "down")}'
        elif kind == 'chest':
            name = 'props/chest_closed'
        elif kind == 'sign':
            name = 'props/sign'
        elif kind == 'prop':
            name = at.get('sprite')
        if name and name in art.sprites:
            img = art.sprites[name]
            x = c * T + (w * T - img.width) // 2
            y = r * T + h * T - img.height
            im.alpha_composite(img, (x, y))
        if kind == 'warp':
            d.rectangle([c * T, r * T, c * T + T - 1, r * T + T - 1], outline=(255, 0, 255, 255))
        if kind == 'spawn':
            d.ellipse([c * T + 4, r * T + 4, c * T + 11, r * T + 11], outline=(255, 255, 0, 255))
    if scale != 1:
        im = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
    return im


def render(art, maps, path):
    base = path.rsplit('.', 1)[0]
    for m in maps:
        render_map(art, m).convert('RGB').save(f'{base}_{m.name}.png')
        render_map(art, m, collision=True).convert('RGB').save(f'{base}_{m.name}_coll.png')
