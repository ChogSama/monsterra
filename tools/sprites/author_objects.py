"""Entities of the valley: NPCs, signs, chests, props, warps and zones."""
from author_valley import HOUSE_DOORS


def free(m, c, r):
    return m.inb(c, r) and m.C[r][c] in '."*'


def place_objects(m, info, art, kit):
    h = info['houses']
    add = m.add
    ld = HOUSE_DOORS['lab']
    dc, dr = ld
    # ---- spawn and warps -------------------------------------------------------
    add('spawn 15 31 dir=up')
    add(f'warp {dc} {dr} to=lab_inner at="9,10" dir=up')
    add('warp 50 4 to=cave_floor_1 at="9,13" dir=up')
    add('warp 51 4 to=cave_floor_1 at="10,13" dir=up')
    # ---- NW: lab plateau --------------------------------------------------------
    add(f'sign {dc - 2} {dr + 3} title="VIỆN NGHIÊN CỨU" text="Viện Nghiên Cứu Quái Thú Thung Lũng Thác Đôi. Cửa chính mở cho các huấn luyện viên mới."')
    # ---- SW: village -------------------------------------------------------------
    add('prop fountain 19 35 w=3 h=3 sprite=props/fountain_0 anim=props/fountain_ frames=3 fps=4 action=heal '
        'title="ĐÀI PHUN NƯỚC" text="Nước đá mát lành chảy từ đài phun. Đội quái thú của bạn đã hồi phục hoàn toàn!"')
    add('sign 16 32 title="BIỂN CHỈ ĐƯỜNG" text="↑ Viện Nghiên Cứu   → Quảng trường & Cầu   ↓ Trạm nghỉ phía Đông Nam"')
    add('sign 12 29 title="BIỂN LÀNG" text="LÀNG KHỞI ĐẦU — nơi mọi huấn luyện viên bắt đầu hành trình."')
    add('npc villager 21 33 dir=down wander=2 title="DÂN LÀNG" text="Đài phun nước ở quảng trường hồi sức rất tốt. Bãi cỏ cao bên kia sông có quái hoang đấy!"')
    add('npc kid 17 41 dir=up title="CẬU BÉ" text="Mình muốn có Monstera riêng. Cậu ghé viện trên đồi xem sao!"')
    for key, title, text in (
            ('h1', 'NHÀ DÂN', 'Cửa khóa. Có mùi bánh nướng thoang thoảng.'),
            ('h2', 'NHÀ TRƯỞNG LÀNG', 'Trưởng làng đang ngủ trưa.'),
            ('h3', 'NHÀ KHO', 'Kho củi và dụng cụ câu cá.'),
            ('h4', 'NHÀ THỢ SĂN', 'Chủ nhà đi săn chưa về.')):
        c, r = HOUSE_DOORS[key]
        add(f'prop door_{key} {c} {r} title="{title}" text="{text}"')
    # ---- centre: bridges and grass -------------------------------------------------
    add('sign 29 24 title="CẦU GỖ" text="Cầu qua Sông Thanh. Hai bên bờ là bãi cỏ cao, quái hoang hay ẩn nấp."')
    add('sign 29 35 title="CẦU GỖ" text="Cầu phía nam. Đông Nam là Trạm nghỉ và Võ Đài."')
    # ---- SE: camp + arena -----------------------------------------------------------
    add('prop campfire 48 31 w=1 h=1 sprite=props/campfire_0 anim=props/campfire_ frames=7 fps=8 action=heal '
        'title="LỬA TRẠI" text="Ngọn lửa ấm áp. Đội quái thú của bạn đã hồi phục hoàn toàn!"')
    add('prop log_h 47 29 w=3 h=1 sprite=props/log_h')
    add('prop log_h 47 33 w=3 h=1 sprite=props/log_h')
    add('prop log_v 45 30 w=1 h=3 sprite=props/log_v')
    add('prop log_v 51 30 w=1 h=3 sprite=props/log_v')
    add('npc merchant 56 31 dir=down action=shop title="THƯƠNG NHÂN" '
        'text="Thương nhân: Bóng bắt quái, thuốc hồi phục và thảo dược, đủ cả! Xem hàng nhé?"')
    add('prop table 50 28 w=2 h=2 sprite=props/table title="BÀN GỖ" text="Bàn gỗ còn vương vài mẩu bánh mì."')
    add('sign 46 37 title="TRẠM NGHỈ" text="TRẠM NGHỈ — ngồi bên lửa trại để hồi sức. Võ Đài ở phía đông nam."')
    add('npc trainer 56 41 dir=left title="HUẤN LUYỆN VIÊN" '
        'text="Huấn luyện viên: Đây là Võ Đài! Khi nào đội hình đủ mạnh, hãy quay lại thách đấu ta."')
    add('sign 49 40 title="VÕ ĐÀI" text="VÕ ĐÀI THUNG LŨNG — chỉ nhận người thách đấu đã có Monstera."')
    # ---- NE: terraces, chests, cave ---------------------------------------------------
    add('chest 47 8 item=potion qty=2 title="RƯƠNG GỖ"')
    add('chest 56 8 item=capture_ball qty=3 title="RƯƠNG GỖ"')
    add('chest 47 19 item=herb qty=2 title="RƯƠNG GỖ"')
    add('sign 49 6 title="CỬA HANG" text="Hang Thác Nước: tối và trơn. Bên trong có tinh thể phát sáng."')
    add('sign 53 24 title="BIỂN VÁCH ĐÁ" text="Lên cầu thang đá để tới các tầng vách. Rương báu nằm trên đó."')
    # ---- zones --------------------------------------------------------------------------
    zones = [
        'zone "THUNG LŨNG THÁC ĐÔI" 0 0 63 47',
        'zone "THÁC NƯỚC ĐÔI" 22 0 44 13',
        'zone "HỒ GƯƠNG" 25 14 41 23',
        'zone "SÔNG THANH" 28 24 38 47',
        'zone "VIỆN NGHIÊN CỨU" 4 13 23 24',
        'zone "LÀNG KHỞI ĐẦU" 4 25 29 47',
        'zone "TRẠM NGHỈ & VÕ ĐÀI" 39 27 59 47',
        'zone "VÁCH ĐÁ BẬC THANG" 43 2 59 26',
        'encounter grass_west 22 17 28 28',
        'encounter grass_east 37 18 42 35',
    ]
    return zones
