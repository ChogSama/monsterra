"""Build the overworld sprite set from the "Ninja Adventure" asset pack.

Asset pack: Ninja Adventure by Pixel-boy & AAA — https://pixel-boy.itch.io/ninja-adventure-asset-pack
License: CC0 1.0 (public domain). Credit is not required but appreciated.

Usage (from the repository root):
    python3 tools/sprites/import_ninja_adventure.py [path/to/"Ninja Adventure - Asset Pack"]
Default source: refs/ninja_adventure (kept out of git by .gitignore).
Output: src/main/resources/media/image/overworld/valley/ (same file names the renderer loads).

Autotiles are written as 80x64 "blob" sheets (5x4 tiles of 16 px):
    cols 0-2 / rows 0-2  island: corners, edges, centre
    col 3 / rows 0-2     1-tile-wide vertical strip (top, middle, bottom)
    cols 0-2 / row 3     1-tile-tall horizontal strip (left, middle, right)
    col 3 / row 3        single isolated tile
    col 4 / row 0        inner-corner tile (each 8x8 quadrant = one inner corner)
"""
import os
import shutil
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
SRC = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else os.path.join(ROOT, 'refs', 'ninja_adventure')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'media', 'image', 'overworld', 'valley')
T = 16

_cache = {}


def sheet(rel):
    if rel not in _cache:
        _cache[rel] = Image.open(os.path.join(SRC, rel)).convert('RGBA')
    return _cache[rel]


def ts(name):
    return sheet(os.path.join('Backgrounds', 'Tilesets', name))


def tile(img, c, r, w=1, h=1):
    return img.crop((c * T, r * T, (c + w) * T, (r + h) * T))


def save(img, rel):
    path = os.path.join(OUT, rel + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def over(base, top, dx=0, dy=0):
    out = base.copy()
    out.alpha_composite(top, (dx, dy))
    return out


def pad_bottom(img, w=T, h=T):
    out = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    out.alpha_composite(img, ((w - img.width) // 2, h - img.height))
    return out


def quad(img, qx, qy):
    return img.crop((qx * 8, qy * 8, qx * 8 + 8, qy * 8 + 8))


def blob_sheet(src, island, vstrip, hstrip, single, inner_quads):
    """island: (c, r) top-left of a 3x3 block; vstrip: 3 (c, r); hstrip: 3 (c, r); single: (c, r);
    inner_quads: source tiles for the TL, TR, BL, BR inner-corner quadrants."""
    out = Image.new('RGBA', (80, 64), (0, 0, 0, 0))
    for j in range(3):
        for i in range(3):
            out.alpha_composite(tile(src, island[0] + i, island[1] + j), (i * T, j * T))
    for j, (c, r) in enumerate(vstrip):
        out.alpha_composite(tile(src, c, r), (3 * T, j * T))
    for i, (c, r) in enumerate(hstrip):
        out.alpha_composite(tile(src, c, r), (i * T, 3 * T))
    out.alpha_composite(tile(src, *single), (3 * T, 3 * T))
    inner = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for q, (c, r) in enumerate(inner_quads):
        qx, qy = q % 2, q // 2
        inner.alpha_composite(quad(tile(src, c, r), qx, qy), (qx * 8, qy * 8))
    out.alpha_composite(inner, (4 * T, 0))
    return out


def build():
    floor = ts('TilesetFloor.png')
    water = ts('TilesetWater.png')
    relief = ts('TilesetRelief.png')
    house = ts('TilesetHouse.png')
    temple = ts('TilesetTemple.png')
    nature = ts('TilesetNature.png')
    detail = ts('TilesetFloorDetail.png')
    wf = lambda n: sheet(os.path.join('Backgrounds', 'Animated', 'Waterfall', n))

    # ---------------------------------------------------------------- ground
    grass = tile(floor, 11, 12)
    save(grass, 'tiles/grass_0')
    for i, c in enumerate((12, 13, 14)):
        save(tile(floor, c, 12), f'tiles/grass_{i + 1}')
    save(grass, 'tiles/jungle_floor')

    tall = tile(nature, 3, 10)  # spiky tall-grass tuft
    save(over(grass, tall), 'tiles/tallgrass_0')
    save(over(grass, tall, 0, 1), 'tiles/tallgrass_1')
    overlay = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    overlay.alpha_composite(tall.crop((0, 9, T, T)), (0, 9))
    save(overlay, 'tiles/tallgrass_overlay')

    for i, (c, r) in enumerate(((5, 2), (3, 0), (2, 0))):
        save(over(grass, tile(detail, c, r)), f'tiles/flowers_{i}')

    save(tile(temple, 5, 1), 'tiles/ruins_floor_0')
    save(tile(temple, 6, 1), 'tiles/ruins_floor_1')
    save(tile(temple, 4, 7), 'tiles/ruins_wall')

    # Cliffs (orange "red rock" relief): 3x3 face variants, ramp used as stairs
    save(tile(relief, 4, 5, 3, 3), 'tiles/cliff_face')
    for i in range(3):
        save(tile(relief, 7, 5 + i), f'tiles/stairs_{i}')
    save(tile(relief, 7, 6), 'tiles/stairs')

    ledge = grass.copy()
    lip = tile(relief, 5, 7).crop((0, 9, T, T))
    ledge.alpha_composite(lip, (0, 9))
    save(ledge, 'tiles/ledge')

    bridge = tile(water, 4, 13)
    save(bridge, 'tiles/bridge_h')
    save(bridge.transpose(Image.ROTATE_90), 'tiles/bridge_v')

    top, mid, bot = wf('TopSheet16x16.png'), wf('MiddleSheet16x16.png'), wf('BottomSheet16x16.png')
    for f in range(mid.width // T):
        save(tile(mid, f, 0), f'tiles/waterfall_{f}')
    for f in range(top.width // T):
        save(tile(top, f, 0), f'tiles/waterfall_top_{f}')
    for f in range(bot.width // T):
        save(tile(bot, f, 0), f'tiles/foam_{f}')

    # ------------------------------------------------------------- autotiles
    save(blob_sheet(floor, (11, 7), [(14, 7), (14, 8), (14, 9)], [(11, 10), (12, 10), (13, 10)], (14, 10),
                    [(17, 9), (16, 9), (17, 8), (16, 8)]), 'tiles/path_blob')
    save(blob_sheet(water, (0, 6), [(3, 6), (3, 7), (3, 8)], [(0, 9), (1, 9), (2, 9)], (3, 7),
                    [(6, 8), (5, 8), (6, 7), (5, 7)]), 'tiles/water_blob')
    # plateau top: rows reuse the middle for the (never visible) bottom edge, cliffs sit below it
    high = Image.new('RGBA', (80, 64), (0, 0, 0, 0))
    rows = (5, 6, 6)
    for j, r in enumerate(rows):
        for i in range(3):
            high.alpha_composite(tile(relief, 1 + i, r), (i * T, j * T))
        high.alpha_composite(tile(relief, 0, r), (3 * T, j * T))
    for i in range(3):
        high.alpha_composite(tile(relief, 1 + i, 5), (i * T, 3 * T))
    high.alpha_composite(tile(relief, 0, 5), (3 * T, 3 * T))
    high.alpha_composite(tile(relief, 2, 6), (4 * T, 0))
    save(high, 'tiles/high_blob')
    plaza = Image.new('RGBA', (80, 64), (0, 0, 0, 0))
    for j in range(4):
        for i in range(5):
            plaza.alpha_composite(tile(temple, 5 + (i + j) % 2, 1), (i * T, j * T))
    save(plaza, 'tiles/cobble_blob')

    # ----------------------------------------------------------------- props
    save(tile(nature, 11, 8, 1, 3), 'props/palm_0')      # bamboo
    save(tile(nature, 2, 0, 2, 2), 'props/palm_1')       # dark leafy tree
    save(tile(nature, 11, 8, 1, 3), 'props/palm_2')
    save(tile(nature, 16, 0, 2, 2), 'props/jungle_tree_0')
    save(tile(nature, 0, 0, 2, 2), 'props/jungle_tree_1')
    save(tile(nature, 6, 8, 2, 2), 'props/jungle_tree_2')
    save(tile(nature, 0, 10), 'props/bush')
    save(tile(nature, 4, 8), 'props/bush_cut')
    save(tile(nature, 3, 11), 'props/berry_full')
    save(tile(nature, 1, 10), 'props/berry_empty')
    save(tile(detail, 2, 2), 'props/fern')
    save(tile(nature, 1, 10), 'props/shrub_0')
    save(tile(nature, 2, 10), 'props/shrub_1')
    save(tile(nature, 8, 12), 'props/boulder')
    save(tile(nature, 4, 13), 'props/rock')
    save(tile(house, 9, 4), 'props/fence')
    save(tile(nature, 5, 8), 'props/sign')
    chest = sheet(os.path.join('Items', 'Treasure', 'BigTreasureChest.png'))
    save(pad_bottom(chest.crop((0, 0, 16, chest.height))), 'props/chest_closed')
    save(pad_bottom(chest.crop((16, 0, 32, chest.height))), 'props/chest_open')
    save(tile(temple, 0, 0, 1, 2), 'props/pillar')
    statue = tile(house, 1, 15, 2, 3)
    for g in range(3):
        save(statue, f'props/altar_{g}')
    save(tile(house, 0, 8, 3, 2), 'props/cave')

    # ------------------------------------------------------------- buildings
    save(tile(house, 12, 0, 4, 3), 'buildings/healing_center')
    save(tile(house, 16, 0, 3, 3), 'buildings/shop')
    save(tile(house, 0, 0, 4, 3), 'buildings/cabin_0')
    save(tile(house, 4, 0, 4, 3), 'buildings/cabin_1')

    # ------------------------------------------------------------ characters
    # Sprite sheets: 4 columns (down, up, left, right) x rows (row 0-3 = walk cycle).
    dirs = ('down', 'up', 'left', 'right')
    hero = sheet(os.path.join('Actor', 'Character', 'Boy', 'SpriteSheet.png'))
    for d, col in zip(dirs, range(4)):
        for f, row in enumerate((0, 1, 3)):
            save(tile(hero, col, row), f'chars/hero_{d}_{f}')
    for name, src in (('villager', 'Villager'), ('elder', 'OldWoman'), ('hiker', 'OldMan')):
        s = sheet(os.path.join('Actor', 'Character', src, 'SpriteSheet.png'))
        for d, col in zip(dirs, range(4)):
            save(tile(s, col, 0), f'chars/{name}_{d}')
    save(sheet(os.path.join('Ui', 'Emote', 'emote1.png')), 'chars/emote_alert')

    lic = os.path.join(SRC, 'LICENSE.txt')
    if os.path.exists(lic):
        shutil.copy(lic, os.path.join(OUT, 'LICENSE-ninja-adventure-CC0.txt'))
    with open(os.path.join(OUT, 'CREDITS.md'), 'w', encoding='utf-8') as fh:
        fh.write('# Overworld art credits\n\n'
                 'Tiles, props, buildings and characters in this folder come from **Ninja Adventure** '
                 'by Pixel-boy & AAA (https://pixel-boy.itch.io/ninja-adventure-asset-pack), '
                 'released under **CC0 1.0** (see LICENSE-ninja-adventure-CC0.txt).\n\n'
                 'They were cut and arranged by `tools/sprites/import_ninja_adventure.py`. '
                 '`chars/shadow.png` and the UI panels in `media/image/ui/` are MONSTERRA originals.\n')
    print('imported Ninja Adventure sprites into', OUT)


if __name__ == '__main__':
    build()
