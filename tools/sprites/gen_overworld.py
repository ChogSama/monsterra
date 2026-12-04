"""Regenerate every overworld sprite PNG.

Usage (from the repository root):
    python3 tools/sprites/gen_overworld.py
Output: tools/sprites/out/valley_original/ (reference only) + UI pieces in media/image/ui/
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import gen_terrain  # noqa: E402
import gen_props  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
# The in-game overworld art now comes from tools/sprites/import_ninja_adventure.py.
# This generator keeps producing the original hand-made set for reference only.
OUT = os.path.join(ROOT, 'tools', 'sprites', 'out', 'valley_original')

UI_OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'media', 'image', 'ui')


def dialog_panel():
    """32x32 nine-slice frame for the overworld dialogue box (white, blue double border)."""
    from pixel import Pen, canvas
    img = canvas(32, 32)
    p = Pen(img)
    rings = ['#384868', '#6890d0', '#a8c8f0', '#ffffff']
    for i, c in enumerate(rings):
        r = 4 - i if i < 4 else 0
        for y in range(i, 32 - i):
            for x in range(i, 32 - i):
                # rounded corners: cut a small diagonal at each corner
                cx = min(x - i, 31 - i - x)
                cy = min(y - i, 31 - i - y)
                if cx + cy < max(0, 3 - i):
                    continue
                p.put(x, y, c)
    return img


def dialog_arrow():
    from pixel import Pen, canvas
    img = canvas(9, 6)
    p = Pen(img)
    rows = ['ooooooooo', 'orrrrrrro', '.orrrrro.', '..orrro..', '...oro...', '....o....']
    p.template(0, 0, rows, {'o': '#702028', 'r': '#e84848'})
    return img


HUD_ICONS = {
    'bag': ['....oooo....',
            '...o....o...',
            '..oooooooo..',
            '.oyyyyyyyyo.',
            '.oYYYooYYYo.',
            '.oyyyoyyyyo.',
            '.oyyyyyyyyo.',
            '.oyyyyyyyyo.',
            '.oYYYYYYYYo.',
            '..oooooooo..'],
    'trophy': ['.oooooooooo.',
               'ooyyyyyyyyoo',
               'oyoyyyyyyoyo',
               'oyoyyyyyyoyo',
               '.ooyyyyyyoo.',
               '...oyyyyo...',
               '....oyyo....',
               '....oYYo....',
               '...oyyyyo...',
               '..oYYYYYYo..',
               '..oooooooo..'],
    'gear': ['....oooo....',
             '.oo.oggo.oo.',
             '.ogoogggoogo',
             '..oggggggo..',
             'oogggoooggoo',
             'ogggo..ogggo',
             'ogggo..ogggo',
             'oogggoooggoo',
             '..oggggggo..',
             '.ogoogggoogo',
             '.oo.oGGo.oo.',
             '....oooo....'],
}


def hud_button(icon):
    """24x24 white rounded button with a blue frame and a 12px pixel icon."""
    from pixel import Pen, canvas
    img = canvas(24, 24)
    p = Pen(img)
    rings = ['#384868', '#6890d0', '#a8c8f0', '#ffffff']
    for i, c in enumerate(rings):
        for y in range(i, 24 - i):
            for x in range(i, 24 - i):
                if min(x - i, 23 - i - x) + min(y - i, 23 - i - y) < max(0, 3 - i):
                    continue
                p.put(x, y, c)
    rows = HUD_ICONS[icon]
    ox = (24 - len(rows[0])) // 2
    oy = (24 - len(rows)) // 2
    p.template(ox, oy, rows, {'o': '#303848', 'y': '#f8c838', 'Y': '#c88c20',
                              'g': '#a8b0c0', 'G': '#7880a0'})
    return img


def menu_cursor():
    from pixel import Pen, canvas
    img = canvas(6, 9)
    rows = ['o.....', 'oo....', 'ooo...', 'oooo..', 'ooooo.', 'oooo..', 'ooo...', 'oo....', 'o.....']
    Pen(img).template(0, 0, rows, {'o': '#404048'})
    return img


def enforce_palette_limit(folder, limit=15):
    """ART_SPEC 1/2: every sprite uses at most 15 colours plus transparency."""
    from PIL import Image
    for dirpath, _, files in os.walk(folder):
        for name in files:
            if not name.endswith('.png'):
                continue
            path = os.path.join(dirpath, name)
            img = Image.open(path).convert('RGBA')
            opaque = [c for c in img.getcolors(1 << 16) if c[1][3] > 0]
            if len(opaque) <= limit:
                continue
            alpha = img.split()[3]
            rgb = Image.new('RGB', img.size, max(opaque)[1][:3])
            rgb.paste(img.convert('RGB'), mask=alpha)
            q = rgb.quantize(colors=limit, method=Image.Quantize.MEDIANCUT,
                             dither=Image.Dither.NONE).convert('RGB')
            out = Image.new('RGBA', img.size, (0, 0, 0, 0))
            out.paste(q, mask=alpha)
            out.putalpha(alpha)
            out.save(path)


if __name__ == '__main__':
    gen_terrain.build(os.path.join(OUT, 'tiles'))
    gen_props.build(OUT)
    dialog_panel().save(os.path.join(UI_OUT, 'panel_dialog.png'))
    dialog_arrow().save(os.path.join(UI_OUT, 'dialog_arrow.png'))
    for name in HUD_ICONS:
        hud_button(name).save(os.path.join(UI_OUT, f'hud_{name}.png'))
    menu_cursor().save(os.path.join(UI_OUT, 'menu_cursor.png'))
    enforce_palette_limit(OUT)
    print('sprites written to', OUT)
