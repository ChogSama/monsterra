#!/usr/bin/env python3
"""Build the Monstera valley art from the CC0 "Zelda-like tilesets and sprites" pack.

    python3 tools/sprites/import_zelda_like.py [--src refs/zelda_like] [--out src/main/resources]

Writes:
  media/image/overworld/monstera_valley.png   (deduplicated 16x16 tile atlas, all maps)
  media/image/overworld/monstera_valley.anim  (animated tile frame lists)
  media/image/overworld/monstera/chars|props  (entity sprites with alpha)
  data/map/valley.map, lab_inner.map, cave_floor_1.map  (via author_valley.py)
"""
import argparse
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from zelda_kit import *  # noqa: E402,F401,F403


class Art:
    """All cut sprites and atlas stamps, keyed by name."""

    def __init__(self, src: str):
        self.O = load(os.path.join(src, 'Overworld.png'))
        self.X = load(os.path.join(src, 'objects.png'))
        self.I = load(os.path.join(src, 'Inner.png'))
        self.C = load(os.path.join(src, 'cave.png'))
        self.H = load(os.path.join(src, 'character.png'))
        self.L = load(os.path.join(src, 'log.png'))
        self.atlas = Atlas()
        self.sprites: dict[str, Image.Image] = {}
        self.stamps: dict[str, list[list[int]]] = {}
        self.t = {}
        self._build()

    # ---------------------------------------------------------------- helpers
    def crop(self, sheet, x0, y0, x1, y1):
        return sheet.crop((x0, y0, x1, y1))

    def reg(self, name, img):
        """Register a tile-aligned image as an atlas stamp."""
        self.stamps[name] = self.atlas.stamp(img)

    def sprite(self, name, img):
        self.sprites[name] = img

    # ------------------------------------------------------------------ build
    def _build(self):
        O, X, I, C = self.O, self.X, self.I, self.C
        A = self.atlas

        # ---- ground textures -------------------------------------------------
        self.grass = [tile(O, 0, 0), tile(O, 0, 9), tile(O, 1, 9), tile(O, 1, 10), tile(O, 0, 10)]
        self.dirt = [tile(O, 1, 30), tile(O, 2, 32)]
        water_cells = [tile(O, c, 1) for c in range(4)]       # wave crests, 4 frames
        self.water = water_cells
        self.forest_floor = shade(tile(O, 0, 0), 0.62)
        self.stone = [tile(O, 23, 1), tile(O, 24, 1), tile(O, 23, 2), tile(O, 24, 2)]
        self.wood_floor = [tile(I, 0, 3), tile(I, 0, 4)]
        self.cave_floor = [tile(C, 7, 3), tile(C, 0, 1)]

        # ---- cliffs ----------------------------------------------------------
        # rows: 11 grass overhang (lip), 12 and 13 face, 14 scalloped foot; cols 4 / 5 / 6 = left cap / mid / right cap
        self.cliff = [[A.add(tile(O, c, r)) for c in (4, 5, 6)] for r in (11, 12, 13, 14)]
        self.reg('cave_wall', C.crop((1 * T, 3 * T, 4 * T, 6 * T)))      # 3x3, bottom row = foot

        # ---- waterfall (3 wide), animated by scrolling the streak texture -----
        fall = O.crop((18 * T, 6 * T, 21 * T, 8 * T))                      # 3x2 streaks
        fall_foam = O.crop((18 * T, 8 * T, 21 * T, 9 * T))
        self.fall_frames = []
        for k in range(4):
            f = Image.new('RGBA', fall.size)
            f.alpha_composite(fall, (0, 8 * k - 32 if k else 0))
            f.alpha_composite(fall, (0, 8 * k))
            f.alpha_composite(fall, (0, 8 * k - 32))
            self.fall_frames.append(f)
        self.fall_foam = fall_foam

        # ---- vegetation ------------------------------------------------------
        tree = O.crop((5 * T, 16 * T, 7 * T, 18 * T))
        self.reg('tree', tree)
        self.round_bush = tile(O, 2, 14)
        self.rocks = [tile(O, c, 5) for c in (8, 9, 10)]
        self.small_rocks = [tile(O, 11, 5)]
        flower = [tile(O, 0, 8), tile(O, 1, 8), tile(O, 3, 11)]
        petal = {rgb('#ffffff')[:3]: None}
        self.flowers = []
        for hexc in ('#ffffff', '#ffd23f', '#e8564a', '#8f5de0'):
            for f in flower:
                self.flowers.append(self._tint_flower(f, hexc))

        # ---- fences ----------------------------------------------------------
        self.fence_h = [tile(O, 0, 19), tile(O, 1, 19)]
        self.fence_v = [tile(O, 0, 17), tile(O, 0, 18)]

        # ---- bridge deck (rotated so planks lie across an east-west span) ------
        deck = trim(O.crop((19 * T, 20 * T, 21 * T, 22 * T)))
        self.deck = plank_deck_tiles(deck)

        # ---- buildings -------------------------------------------------------
        house_a = pad_to_tiles(self._no_green(trim(O.crop((6 * T, 0, 11 * T, 5 * T + 4)))))
        house_b = pad_to_tiles(self._no_green(trim(O.crop((11 * T + 4, 0, 16 * T, 5 * T + 4)))))
        self.house_a_img, self.house_b_img = house_a, house_b
        self.house_red = self._roof(house_a, 'red')
        self.house_blue_a = self._roof(house_a, 'blue')
        self.house_blue_b = self._roof(self._add_door(house_b, house_a), 'blue')

        # ---- furniture / props -------------------------------------------------
        self.stall = pad_to_tiles(trim(O.crop((18 * T, 22 * T, 23 * T + 8, 28 * T))))
        self.log_h = trim(O.crop((3 * T, 5 * T, 6 * T, 6 * T)))
        self.plaza_stone = self.stone
        self.sign = trim(O.crop((34 * T, 2 * T, 35 * T, 3 * T)))
        self.bench = pad_to_tiles(trim(O.crop((28 * T, 6 * T, 31 * T, 8 * T))))
        self.round_table = pad_to_tiles(trim(O.crop((35 * T, 10 * T, 39 * T, 12 * T))))
        self.crate = pad_to_tiles(trim(O.crop((35 * T, 8 * T, 37 * T, 10 * T))))
        self.barrel = pad_to_tiles(trim(O.crop((33 * T, 0, 35 * T, 2 * T))))

        # ---- entity sprites ---------------------------------------------------
        self.sprite('props/chest_closed', trim(tile(X, 0, 0)))
        self.sprite('props/chest_open', trim(tile(X, 1, 0)))
        for i in range(3):
            self.sprite(f'props/fountain_{i}', trim(O.crop(((22 + 3 * i) * T, 9 * T, (25 + 3 * i) * T, 12 * T))))
        for i in range(7):
            self.sprite(f'props/campfire_{i}', trim(tile(X, 4 + i, 3)))
        self.sprite('props/sign', self.sign)
        self.sprite('props/table', self.round_table)
        self.sprite('props/log_h', self.log_h)
        self.sprite('props/log_v', self.log_h.transpose(Image.Transpose.ROTATE_90))
        self.sprite('chars/shadow', Image.new('RGBA', (1, 1), (0, 0, 0, 0)))
        self.sprite('chars/emote_alert', trim(tile(X, 2, 8)))
        self._characters()

    @staticmethod
    def _no_green(img):
        a = np.array(img).copy()
        m = (a[:, :, 1] > 150) & (a[:, :, 0] < 110) & (a[:, :, 2] < 110)
        a[m] = 0
        return trim(Image.fromarray(a, 'RGBA'))

    # ----------------------------------------------------------- recolouring
    @staticmethod
    def _tint_flower(f, hexc):
        if hexc == '#ffffff':
            return f
        return recolor(f, {rgb('#ffffff')[:3]: rgb(hexc)[:3], rgb('#e0caca')[:3]: rgb(hexc)[:3]})

    def _roof(self, house, colour):
        ramp = {
            'red': {'#94785c': '#d9534a', '#79584f': '#a8372f', '#563a3f': '#7a2630'},
            'blue': {'#94785c': '#4f95e0', '#79584f': '#2f6bb0', '#563a3f': '#25477f'},
        }[colour]
        w, h = house.size
        cx = w / 2
        top = h - 5 * T  # building bottom is aligned to the image bottom

        def above_eave(x, y):
            # parabola through the eave line of the sprite (apex near the middle, drops at the sides)
            half = w / 2
            ey = top + 37 + 24 * ((x - cx) / half) ** 2
            return y < ey

        return recolor(house, hexmap(ramp), above_eave)

    def _add_door(self, b, a):
        """Wide barn B has no door: paste the arched door of house A at the bottom centre."""
        ar = np.array(a)
        mask = (ar[:, :, 3] > 0) & (ar[:, :, 0] < 50) & (ar[:, :, 1] < 45) & (ar[:, :, 2] < 60)
        ys, xs = np.where(mask)
        # the door is the biggest dark blob in the bottom-centre of the house
        sel = (ys > a.height * 0.62) & (abs(xs - a.width / 2) < 12)
        x0, x1, y0, y1 = xs[sel].min(), xs[sel].max() + 1, ys[sel].min(), ys[sel].max() + 1
        door = a.crop((x0 - 1, y0 - 1, x1 + 1, y1 + 1))
        out = b.copy()
        out.alpha_composite(door, ((out.width - door.width) // 2, out.height - door.height - 3))
        return out

    # ------------------------------------------------------------ characters
    def _characters(self):
        H = self.H
        # 16x32 cells: columns 0-3 are the walk cycle, rows 0/2/4/6 -> down/left/up/right
        order = {'down': 0, 'right': 1, 'up': 2, 'left': 3}
        cells = {}
        for d, k in order.items():
            for f in range(4):
                cells[(d, f)] = H.crop((f * T, k * 2 * T, (f + 1) * T, (k * 2 + 2) * T))
        self.hero = cells
        looks = {
            'hero': None,
            'professor': {'#6a4834': '#d8d8e0', '#432e27': '#9aa0b0', '#c43c3c': '#f2f2f2',
                          '#882e2e': '#c9cdd6', '#681c1c': '#9ea4b4'},
            'trainer': {'#c43c3c': '#2f6bb0', '#882e2e': '#25477f', '#681c1c': '#1c2f55',
                        '#6a4834': '#2a2b35', '#432e27': '#171717'},
            'merchant': {'#c43c3c': '#2f9a58', '#882e2e': '#1f6b34', '#681c1c': '#154a25',
                         '#6a4834': '#a8742c', '#432e27': '#6b4a1c'},
            'boss': {'#c43c3c': '#5b2a86', '#882e2e': '#3e1c62', '#681c1c': '#26103f',
                     '#6a4834': '#d9d9e4', '#432e27': '#8a8a9c'},
            'villager': {'#c43c3c': '#8f5de0', '#882e2e': '#6a42ab', '#681c1c': '#48297a'},
            'kid': {'#c43c3c': '#e8a23a', '#882e2e': '#b57a1f', '#681c1c': '#7d520f',
                    '#6a4834': '#e8c23a', '#432e27': '#a8861f'},
        }
        for name, mp in looks.items():
            for d in order:
                for f in range(4):
                    im = cells[(d, f)]
                    if mp:
                        im = recolor(im, hexmap(mp))
                    if name == 'hero':
                        self.sprite(f'chars/hero_{d}_{f}', im)
                    elif f == 0:
                        self.sprite(f'chars/{name}_{d}', im)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', default='refs/zelda_like')
    ap.add_argument('--out', default='src/main/resources')
    ap.add_argument('--contact', default=None, help='write a contact sheet of all cut pieces here')
    args = ap.parse_args()
    art = Art(args.src)
    import author_valley
    author_valley.build(art, args.out, args.contact)


if __name__ == '__main__':
    main()
