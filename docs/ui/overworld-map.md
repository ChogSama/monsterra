# Overworld: Thung Lũng MONSTERRA

Bản đồ khám phá chính của game. Phần hình ảnh là sprite PNG, phần bố cục là file dữ liệu, phần luật di chuyển/tương tác là Java thuần (test được).

## File

| Thành phần | Đường dẫn |
|---|---|
| Dữ liệu map phân lớp (64 × 48 ô, ô 16px) | `src/main/resources/data/map/valley.map`, `lab_inner.map` (18 × 12), `cave_floor_1.map` (20 × 16) |
| Atlas tile + tile động | `media/image/overworld/monstera_valley.png`, `monstera_valley.anim` |
| Sprite thực thể (người chơi, NPC, rương, đài phun nước, lửa trại...) | `src/main/resources/media/image/overworld/monstera/` |
| Sprite PNG của bản cũ (chỉ còn dùng cho map `[terrain]` kiểu cũ trong test) | `media/image/overworld/valley/` |
| Luật thế giới (va chạm, độ cao, gờ, đẩy đá, chặt bụi, rương, NPC, gặp quái) | `ui/overworld/OverworldWorld.java` |
| Vẽ (autotile nước/đường/đá lát/viền cao nguyên, vách đá, thác) | `ui/overworld/OverworldRenderer.java` |
| Màn hình (HUD, hội thoại, tạm dừng, phím + chuột) | `ui/screen/OverworldScreen.java` |
| Hook cho gameplay | `ui/overworld/OverworldEvents.java` |
| Công cụ dựng lại hình và 3 map | `tools/sprites/import_zelda_like.py` (+ `author_valley.py`, `author_objects.py`, `author_interiors.py`) |

## Điều khiển

- WASD / mũi tên: đi từng ô. Nhấn nhanh để quay hướng tại chỗ. Giữ Shift để chạy.
- E / Space / Enter: tương tác với ô đang nhìn.
- Nhấp chuột: tự tìm đường tới ô đó. Nhấp vào vật thể thì đi tới cạnh và tương tác luôn.
- ESC: menu tạm dừng.

## Chướng ngại vật và tương tác

| Thứ | Hành vi |
|---|---|
| Nước, thác, vách đá, rừng rậm, hàng rào, cây, tường di tích, nhà | Chặn đường |
| Cao nguyên (`H`) | Chỉ lên/xuống bằng cầu thang (`T`) |
| Gờ đất (`L`) | Chỉ nhảy xuống (đi từ trên xuống), không leo lên được |
| Cầu gỗ (`B`, `I`) | Đi qua sông |
| Cỏ cao (`"`) | Mỗi bước rung cỏ; sau 3 bước có 12% gặp quái hoang |
| Tảng đá (`boulder`) | Bước thẳng vào để đẩy; đá chỉ trượt lên nền cỏ/hoa/di tích, không trượt lên đường để tránh kẹt lối |
| Bụi cây (`bush`) | [E] để chặt, sau đó đi qua được |
| Rương (`chest`), bụi quả (`berry`) | Nhận vật phẩm một lần |
| NPC | Quay mặt về phía người chơi khi nói chuyện; có thể đi lang thang (`wander=n`) |
| Nhà (`building`) | `action=heal` hồi máu, `action=shop` cửa hàng, còn lại là lời thoại |
| Hang, bệ đá | `action=location:<id>` gọi `onLocationTriggered` |

## Định dạng `.map` phân lớp (valley, lab_inner, cave_floor_1)

```
[map]                  name, title, width, height, tileset, sprites
[ground]               mỗi hàng là các gid cách nhau bởi dấu cách (0 = trống)
[decoration]           lớp trên nền: vách đá, thác, cỏ cao, bờ rào, đồ đạc, thân nhà
[collision]            mỗi ký tự là một Terrain (xem bảng bên dưới), giữ nguyên luật di chuyển cũ
[overhead]             vẽ SAU nhân vật: mái nhà, tán cây
[objects]              như định dạng cũ, thêm `prop` và `warp`
```

| Đối tượng | Cú pháp | Hành vi |
|---|---|---|
| `warp` | `warp 10 18 to=lab_inner at="9,10" dir=up` | Bước lên ô là chuyển map (mờ dần). Đứng cạnh nhìn vào rồi nhấn [E] cũng được. Ô đáp xuống không bao giờ là ô warp, nên không bị nảy qua lại. |
| `prop` | `prop fountain 19 35 w=3 h=3 sprite=props/fountain_0 anim=props/fountain_ frames=3 fps=4 action=heal title="..." text="..."` | Vật thể chặn đường, có thể có hoạt ảnh và `action` (`heal`...). Không có `sprite` thì là vùng tương tác vô hình (cửa nhà khóa, tủ sách). |
| `npc ... action=starter` | `npc professor 14 21 dir=left action=starter ...` | Lần đầu tặng quái khởi đầu (gọi `onStarterReceived`), các lần sau chỉ nói chuyện. Chỉ tặng một lần cho cả game. |
| `npc ... action=shop` | `npc merchant 56 31 dir=down action=shop ...` | Mở cửa hàng sau hội thoại (`onOpenShop`). |
| `chest`, `sign` | như cũ | Trạng thái rương đã mở được giữ khi rời map rồi quay lại. |

Ký tự `[collision]`: `.` cỏ, `P` đường đất, `K` đá lát, `"` cỏ cao (gặp quái), `T` cầu thang, `B` cầu gỗ, `C` vách đá, `w` nước, `F` thác, `X` tường/nhà/vật thể, `f` hàng rào, `Y` rừng.

Hình của map được dựng bằng script, **không sửa tay file map**: sửa `tools/sprites/author_valley.py` rồi chạy lại `python3 tools/sprites/import_zelda_like.py --contact /tmp/prev.png` (xuất ảnh xem trước từng map và lớp va chạm).

## Định dạng `.map` kiểu cũ (`[terrain]`)

```
[terrain]
~~~~^^^^HHHH....      mỗi ký tự là một ô (xem chú giải ở đầu file valley.map)
[objects]
kind [loại] cột hàng [khóa=giá_trị | khóa="giá trị có dấu cách"] ...
```

Ví dụ:

```
building healing_center 5 16 w=3 h=2 action=heal title="TRUNG TÂM HỒI PHỤC" text="..."
npc villager 9 20 dir=left wander=2 title="DÂN LÀNG" text="..."
chest 30 6 item=potion qty=2
encounter grass_center 19 17 28 20      vùng gặp quái (id gửi cho Battle)
zone "Cao Nguyên Đá Đỏ" 32 14 43 20      tên khu vực hiện trên HUD
backdrop volcano_0 0 5                   sprite nền, đáy ở hàng 5
```

## Nối với gameplay

```java
navigator.setOverworldEvents(new OverworldEvents() {
    @Override public void onWildEncounter(String areaId, int col, int row) { /* mở màn hình chiến đấu */ }
    @Override public void onItemObtained(String itemId, int qty) { /* thêm vào Inventory */ }
    @Override public void onHeal() { /* hồi máu đội hình */ }
    @Override public void onOpenShop() { /* mở cửa hàng */ }
    @Override public void onLocationTriggered(String id) { /* "cave", "ruins" */ }
});
```

Trạng thái map (vị trí, rương đã mở, bụi đã chặt) được giữ trong bộ nhớ theo ô lưu khi chuyển màn hình. Khi tạo hành trình mới, trạng thái được xóa. Chưa ghi xuống SQLite; khi làm Save/Load cần thêm phần này.

## Sprite

Toàn bộ hình trong `valley/` lấy từ gói **Ninja Adventure** của Pixel-boy & AAA, giấy phép **CC0** (dùng tự do, kể cả thương mại, không bắt buộc ghi tên). Xem `valley/CREDITS.md`.

- Gói gốc (90 MB) để ở `refs/ninja_adventure/`, đã được `.gitignore` bỏ qua. Tải lại tại https://pixel-boy.itch.io/ninja-adventure-asset-pack.
- Cắt và sắp xếp lại hình: `python3 tools/sprites/import_ninja_adventure.py`. Muốn đổi tile nào thì sửa tọa độ trong script này rồi chạy lại.
- Autotile dùng sheet blob 80×64, xem `docs/ART_SPEC.md` mục 1.3b.
- Bộ hình tự vẽ trước đây vẫn tạo lại được bằng `tools/sprites/gen_overworld.py` (xuất ra `tools/sprites/out/`, chỉ để tham khảo).
