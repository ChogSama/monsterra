"""lab_inner (from Inner.png) and cave_floor_1 (from cave.png)."""
import numpy as np
from PIL import Image

from zelda_kit import T, glow, recolor, rgb, shade, steps_tile, tile, trim, pad_to_tiles

from author_valley import GameMap, hsh


def _st(art, sheet, c, r, w, h):
    return art.atlas.stamp(sheet.crop((c * T, r * T, (c + w) * T, (r + h) * T)))


def _wood_floor(I):
    """Seamless plank floor sampled from the pack's plank colours (the sheet only has bordered panels)."""
    base = I.getpixel((5, 72))[:3]
    seam = I.getpixel((1, 72))[:3] if I.getpixel((1, 72))[3] else (base[0] - 40, base[1] - 34, base[2] - 30)
    dark = tuple(max(0, v - 18) for v in base)
    out = []
    for v in range(3):
        im = Image.new('RGBA', (T, T), base + (255,))
        px = im.load()
        for y in range(T):
            px[0, y] = dark + (255,)
            px[8, y] = dark + (255,)
        for k in range(3):
            x = 2 + (hsh(v, k) % 5) + (8 if k == 1 else 0)
            y = (hsh(k, v * 7) % 12) + 1
            for dy in range(2):
                px[x, min(15, y + dy)] = dark + (255,)
        out.append(im)
    return out


def build_lab(art, kit):
    I = art.I
    A = art.atlas
    W, H = 18, 12
    m = GameMap('lab_inner', 'Viện Nghiên Cứu', W, H)
    wood = [A.add(f) for f in _wood_floor(I)]
    wall = [[A.add(tile(I, c, r)) for c in (5, 6, 7)] for r in (6, 7, 8)]
    for r in range(H):
        for c in range(W):
            m.G[r][c] = wood[hsh(c, r) % len(wood)]
    for r in range(H):
        for c in range(W):
            edge = r <= 2 or r == H - 1 or c == 0 or c == W - 1
            if edge:
                rr = 0 if r == 0 else 1 if r in (1, 2) and r != 2 else 2 if r == 2 else 1
                if r == H - 1:
                    rr = 1
                m.G[r][c] = wall[rr][c % 3]
                m.C[r][c] = 'X'
    # back wall furniture
    def put(stamp, c, r, ch='X', layer=None):
        layer = m.D if layer is None else layer
        m.put(layer, stamp, c, r, ch)
    put(_st(art, I, 3, 12, 3, 2), 2, 1)                      # bookshelf
    put(_st(art, I, 3, 12, 3, 2), 13, 1)
    put(_st(art, I, 9, 4, 2, 2), 6, 0, 'X')                   # windows
    put(_st(art, I, 9, 4, 2, 2), 10, 0, 'X')
    put(_st(art, I, 12, 10, 2, 3), 8, 0)                     # fireplace
    put(_st(art, I, 0, 12, 3, 3), 7, 4)                      # professor's desk
    put(_st(art, I, 14, 7, 3, 3), 12, 6)                     # long table
    put(_st(art, I, 8, 12, 1, 2), 1, 3)                      # plants
    put(_st(art, I, 8, 12, 1, 2), 16, 3)
    m.put(m.D, _st(art, I, 0, 7, 3, 3), 3, 6, '.')           # rug (decoration layer so its rounded corners show the floor)
    # exit door on the bottom wall
    door = pad_to_tiles(trim(I.crop((7 * T, 4 * T + 6, 9 * T, 6 * T))))
    st = A.stamp(door)
    for j, row in enumerate(st):
        for i, g in enumerate(row):
            if g:
                m.D[H - len(st) + j][8 + i] = g
    m.C[H - 1][8] = m.C[H - 1][9] = '.'
    m.sprite_draws = []
    objs = [
        'spawn 9 9 dir=up',
        'warp 8 11 to=valley at="{dc},{dr1}" dir=down',
        'warp 9 11 to=valley at="{dc},{dr1}" dir=down',
        'npc professor 8 7 dir=down title="GIÁO SƯ" action=starter text="Giáo sư: Chào mừng đến Viện Nghiên Cứu! Hãy chọn một Monstera đầu tiên để cùng bạn khám phá thung lũng."',
        'prop shelf_a 2 1 w=3 h=2 title="TỦ SÁCH" text="Hàng trăm cuốn sổ ghi chép về quái thú Thung Lũng Thác Đôi."',
        'prop shelf_b 13 1 w=3 h=2 title="TỦ SÁCH" text="Sổ tay nghiên cứu: Monstera ưa nước, sợ lửa, rất thích ánh nắng."',
        'prop fireplace 8 1 w=2 h=2 title="LÒ SƯỞI" text="Lò sưởi đang cháy ấm áp. Có mùi gỗ thông."',
        'prop desk 7 4 w=3 h=3 title="BÀN GIÁO SƯ" text="Chồng giấy tờ ghi chép về ba giống Monstera khởi đầu."',
    ]
    zones = ['zone "VIỆN NGHIÊN CỨU" 0 0 17 11']
    # entities are filled in by author_objects (needs valley door coords)
    m.entity_lines = objs
    return m, zones


def _crystal(img, tint):
    a = np.array(img.convert('RGBA')).astype(int)
    out = a.copy()
    lum = (a[:, :, 0] * 0.3 + a[:, :, 1] * 0.59 + a[:, :, 2] * 0.11)
    for k in range(3):
        out[:, :, k] = np.clip(lum * 1.6 * tint[k] / 255 + 30, 0, 255)
    out[:, :, 3] = a[:, :, 3]
    return Image.fromarray(out.astype(np.uint8), 'RGBA')


def build_cave(art, kit):
    C = art.C
    A = art.atlas
    W, H = 20, 16
    m = GameMap('cave_floor_1', 'Hang Thác Nước - Tầng 1', W, H)
    f0 = shade(tile(C, 0, 0), 0.62)
    floor = [A.add(f0), A.add(f0.transpose(Image.Transpose.FLIP_LEFT_RIGHT)),
             A.add(f0.transpose(Image.Transpose.FLIP_TOP_BOTTOM))]
    dark = A.add(tile(C, 2, 1))
    wallf = [[A.add(shade(tile(C, c, r), 0.72)) for c in (1, 2, 3)] for r in (3, 5, 4)]
    for r in range(H):
        for c in range(W):
            m.G[r][c] = dark
            m.C[r][c] = 'X'
    # room interior cols 3-16, rows 3-14; back wall face rows 1-2
    for r in range(3, 15):
        for c in range(3, 17):
            m.G[r][c] = floor[hsh(c, r) % 3]
            m.C[r][c] = '.'
    for r, rr in ((1, 0), (2, 1)):
        for c in range(3, 17):
            m.G[r][c] = wallf[rr][c % 3]
    # side walls: face tile, blocked
    for r in range(3, 15):
        m.G[r][2] = wallf[2][1]
        m.G[r][17] = wallf[2][1]
        m.C[r][2] = m.C[r][17] = 'X'
    for c in range(3, 17):
        m.G[15][c] = wallf[2][c % 3]
    # rear dais (stone, raised) with stone steps
    stone = [A.add(shade(im, 0.55)) for im in art.stone]
    for r in range(3, 6):
        for c in range(6, 14):
            m.G[r][c] = stone[(c + r) % 4]
    for c in range(6, 14):
        m.D[6][c] = A.add(steps_tile(rgb('#9a8f86'), rgb('#7a6e68'), rgb('#5a4e4a'), rgb('#3a2f30'),
                                      left_rail=False, right_rail=False))
        m.C[6][c] = 'T'
    # torches on the back wall
    tstamp = _st(art, C, 0, 5, 1, 2)
    for c in (4, 8, 11, 15):
        m.put(m.D, tstamp, c, 1)
    # statues flanking the dais
    for c, k in ((5, 0), (14, 1)):
        st = _st(art, C, 6 + (k * 2), 0, 1, 3)
        m.put(m.D, st, c, 3, 'X')
    # crystals: tinted rocks with a glow underneath
    crystals = [(4, 8, 'c'), (15, 9, 'c'), (7, 12, 'b'), (12, 12, 'b'), (3, 4, 'c'), (16, 4, 'b')]
    gl = {'c': (90, 220, 255), 'b': (150, 140, 255)}
    for (c, r, k) in crystals:
        base = tile(C, 5 + (c % 2), 4)
        cr = _crystal(base, gl[k])
        halo = Image.new('RGBA', (T, T), (0, 0, 0, 0))
        g = glow(7, gl[k], 80)
        halo.alpha_composite(g.crop(((g.width - T) // 2, (g.height - T) // 2, (g.width + T) // 2,
                                     (g.height + T) // 2)), (0, 0))
        halo.alpha_composite(cr, (0, 0))
        m.D[r][c] = A.add(halo)
        m.C[r][c] = 'X'
    # a pool in the front-left corner
    for r in range(11, 14):
        for c in range(4, 7):
            pass
    # exit: dark arch at the bottom centre
    for c in (9, 10):
        m.G[15][c] = floor[0]
        m.C[15][c] = '.'
    objs = [
        'spawn 9 13 dir=up',
        'warp 9 15 to=valley at="{cx},{cy}" dir=down',
        'warp 10 15 to=valley at="{cx},{cy}" dir=down',
        'chest 8 3 item=exp_candy qty=1 title="RƯƠNG TINH THỂ"',
        'chest 11 3 item=capture_ball qty=5 title="RƯƠNG TINH THỂ"',
        'npc boss 9 4 dir=down action=location:cave_boss title="THỦ LĨNH HANG ĐỘNG" text="Thủ Lĩnh: Ngươi đã vượt qua cả thung lũng để tới đây. Ta là kẻ canh giữ hang này. Muốn mở những chiếc rương kia thì hãy đánh bại ta trước!"',
        'sign 9 11 title="BIỂN ĐÁ" text="Ánh sáng xanh từ các tinh thể soi đường. Phía trước là bệ đá cổ."',
    ]
    m.entity_lines = objs
    m.sprite_draws = []
    return m, ['zone "HANG THÁC NƯỚC" 0 0 19 15']
