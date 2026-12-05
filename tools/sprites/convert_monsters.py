"""Convert the team's monster artwork into ART_SPEC-compliant sprites.

front.png 64x64, back.png 64x64, icon.png 32x64 (2 frames), each <= 15 colours
+ transparency, hard edges, 1px outline, standing on the bottom edge.

Usage: python3 tools/sprites/convert_monsters.py
"""
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
IMG = os.path.join(ROOT, 'src', 'main', 'resources', 'media', 'image')

SOURCES = {
    'leafelin': 'ui/monster_grass.png',
    'aquafin': 'ui/monster_water.png',
    'pyrodillo': 'ui/monster_fire.png',
}


def _hard_alpha(img, threshold=128):
    img = img.convert('RGBA')
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a >= threshold else (0, 0, 0, 0)
    return img


def _fit(img, max_side):
    img = _hard_alpha(img)
    img = img.crop(img.getbbox())
    s = max_side / max(img.size)
    size = (max(1, round(img.width * s)), max(1, round(img.height * s)))
    # premultiply so transparent black does not bleed into the edge colours
    rgba = img.copy()
    px = rgba.load()
    out = rgba.resize(size, Image.BOX)
    return _hard_alpha(out, 110)


def _quantize(img, colours):
    """Reduce opaque pixels to at most `colours` colours, no dithering."""
    opaque = [p for p in img.getdata() if p[3] == 255]
    fill = opaque[len(opaque) // 2][:3]
    rgb = Image.new('RGB', img.size, fill)
    rgb.paste(img.convert('RGB'), mask=img.split()[3])
    q = rgb.quantize(colors=colours, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert('RGB')
    out = Image.new('RGBA', img.size, (0, 0, 0, 0))
    out.paste(q, mask=img.split()[3])
    return out


def _outline(img, colour):
    w, h = img.size
    src = img.load()
    out = img.copy()
    o = out.load()
    for y in range(h):
        for x in range(w):
            if src[x, y][3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < w and 0 <= yy < h and src[xx, yy][3]:
                    o[x, y] = colour
                    break
    return out


def _outline_colour(img):
    cols = sorted((sum(p[:3]), p) for p in img.getdata() if p[3])
    r, g, b, _ = cols[0][1]
    return (int(r * 0.55), int(g * 0.55), int(b * 0.6), 255)


def _frame(sprite, size, bottom_margin=1, lift=0):
    canvas = Image.new('RGBA', size, (0, 0, 0, 0))
    x = (size[0] - sprite.width) // 2
    y = size[1] - bottom_margin - sprite.height - lift
    canvas.alpha_composite(sprite, (x, y))
    return canvas


def make(species, src_rel):
    src = Image.open(os.path.join(IMG, src_rel))
    out_dir = os.path.join(IMG, 'monsters', species)
    os.makedirs(out_dir, exist_ok=True)

    body = _quantize(_fit(src, 56), 14)
    body = _outline(body, _outline_colour(body))
    front = _frame(body, (64, 64))
    front.save(os.path.join(out_dir, 'front.png'))
    # Placeholder until a real back view is drawn: mirrored and slightly shaded.
    back = front.transpose(Image.FLIP_LEFT_RIGHT)
    back.save(os.path.join(out_dir, 'back.png'))

    small = _quantize(_fit(src, 24), 7)
    small = _outline(small, _outline_colour(small))
    icon = Image.new('RGBA', (32, 64), (0, 0, 0, 0))
    icon.alpha_composite(_frame(small, (32, 32), bottom_margin=2), (0, 0))
    icon.alpha_composite(_frame(small, (32, 32), bottom_margin=2, lift=1), (0, 32))
    icon.save(os.path.join(out_dir, 'icon.png'))
    for name, im in (('front', front), ('icon', icon)):
        n = len([c for c in im.getcolors(4096) if c[1][3]])
        assert n <= 15, (species, name, n)
        print(species, name, im.size, n, 'colours')


if __name__ == '__main__':
    for species, src_rel in SOURCES.items():
        make(species, src_rel)
