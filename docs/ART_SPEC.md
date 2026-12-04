# MONSTERRA — Chuẩn đồ họa pixel-art (ART SPEC)

Tài liệu này quy định kích thước, cấu trúc file và bảng màu cho mọi hình ảnh trong game.
Thông số được **đo từ `refs/pokeruby/graphics/`** (bản dịch ngược Pokémon Ruby, commit `5784633`) và chỉ dùng làm **tham khảo kỹ thuật**.

> 🎨 **Nguồn hình hiện tại của bản đồ:** gói **Ninja Adventure** của Pixel-boy & AAA, giấy phép **CC0** (https://pixel-boy.itch.io/ninja-adventure-asset-pack). Gói gốc nằm ở `refs/ninja_adventure/` và không đưa lên git. Script `tools/sprites/import_ninja_adventure.py` cắt và sắp xếp hình vào `media/image/overworld/valley/`, kèm `CREDITS.md` và file giấy phép. Các mục dưới đây đã được chỉnh theo kích thước thật của gói này.
>
> ⚠️ **Không chép, đồ lại hay chỉnh sửa trực tiếp** bất kỳ file ảnh nào trong `refs/pokeruby/`. Toàn bộ hình ảnh trong đó thuộc bản quyền Nintendo / Game Freak / Creatures. Repo tham khảo chỉ dùng để đo tỉ lệ, cấu trúc khung hình và cách tổ chức dữ liệu. Mọi sprite của MONSTERRA phải là hình tự vẽ (hiện tại được vẽ bằng `tools/sprites/`), hoặc lấy từ nguồn có giấy phép CC0 / CC-BY và ghi rõ nguồn.
>
> Không nên để `refs/` trong repo nhóm. Thêm `refs/` vào `.gitignore`.

---

## 0. Số liệu đo được từ bản tham khảo

| Nhóm | Đường dẫn | Kích thước file | Ghi chú đo được |
|---|---|---|---|
| Nhân vật overworld | `object_events/pics/people/*.png` (96 file) | **144×32** (70 file), 48×32 (15), 144×16 (7), 288×32 (2) | Khung **16×32**. File 144×32 = **9 khung**. Phần nhìn thấy cao **19–21 px** (phổ biến nhất 20 px), rộng 12–16 px. Mép trên trống khoảng 12 px, chân chạm đáy khung. |
| Thứ tự 9 khung | `boy_1.png` | 144×32 | 0–2: đứng nhìn xuống / lên / trái. 3–4: đi xuống. 5–6: đi lên. 7–8: đi trái. Hướng phải = **lật ngang** hướng trái. |
| Quái vật trong trận | `pokemon/*/front.png` (386 file) | **64×64** (100%) | Phần nhìn thấy: trung vị **48×48**, tối đa 64×64. Dùng **13–16 màu**. |
| Icon quái vật | `pokemon/*/icon.png` (387 file) | **32×64** | Gồm **2 khung 32×32** xếp dọc (nhún nhảy). Phần nhìn thấy khoảng 22–26 px. |
| Khung hội thoại | `text_window/*.png` (20 kiểu) | **24×24** | Lưới **3×3 ô 8 px**, tức 9-slice với góc 8×8. Hàng 0 và cột 0–1 trống, nên góc được bo. Viền khoảng 5 px: tối, chuyển dần sang sáng, rồi nền trắng. Mỗi kiểu dùng 2–16 màu. |
| Mũi tên "tiếp tục" | `fonts/down_arrow.png` | 8×64 | **8 khung 8×8**, hoạt ảnh nhấp nhô. |
| Font | `fonts/font1_lat.png` | 128×128 | Ô ký tự **8×16**, chữ cao 15 px, chỉ dùng **2–3 màu** (chữ + bóng). |
| Giao diện | `interface/*.png` (40 file) | Đều là bội số của 8 (8, 16, 32, 48, 64, 128, 256) | Màn hình GBA là 240×160 px, tức **15×10 ô 16 px**. |
| Bảng màu | Mọi file | Ảnh chỉ mục (mode P) | **Tối đa 16 màu / sprite**, trong đó **màu chỉ mục 0 là nền trong suốt**, nên thực tế còn **15 màu**. |

---

## 1. Lưới và tile

### 1.1 Kích thước gốc
- **Tile (metatile) = 16×16 px.** Theo phần cứng GBA, mỗi metatile gồm 2×2 ô con 8×8. Autotile của MONSTERRA cũng ghép theo góc phần tư 8×8 (xem 1.3).
- Mọi ảnh phải có **kích thước là bội số của 8 px**. Sprite trên bản đồ là bội số của 16 theo chiều ngang.
- Map lưu trong `src/main/resources/data/map/*.map`, mỗi ký tự là một ô 16 px.

### 1.2 Hệ số phóng to khi vẽ
- **Chỉ phóng theo số nguyên** (2×, 3×, 4×). Không phóng 2.5× vì sẽ làm méo điểm ảnh.
- JavaFX phải tắt làm mịn, tương đương `image-rendering: pixelated` trên web:
  - `GraphicsContext.setImageSmoothing(false)`
  - `ImageView.setSmooth(false)`
- Mọi tọa độ vẽ được làm tròn về pixel màn hình (`Math.round`) để không bị khe giữa các tile.
- Công thức zoom hiện tại: `zoom = max(2, round(chiềuCaoCửaSổ / (16 × 13)))`.

| Cửa sổ | Zoom | Số ô nhìn thấy (gần đúng) |
|---|---|---|
| 1080×680 (mặc định) | 3× | 22×14 |
| 1280×800 | 4× | 20×12 |
| 1920×1080 | 5× | 24×13 |

GBA gốc hiển thị 15×10 ô. MONSTERRA cố ý cho nhìn rộng hơn vì là game desktop.

### 1.3 Quy tắc autotile
Mỗi loại địa hình nối liền (nước, đường đất, đá lát, viền cao nguyên) dùng **một sheet 48×64 px**:

```
cột:   0      1      2         (mỗi ô 16×16)
hàng0  ┌góc   ─cạnh  góc┐
hàng1  │cạnh  ■giữa  cạnh│
hàng2  └góc   ─cạnh  góc┘
hàng3  ◣góc-trong (4 góc trong ở 4 phần tư)
```

Khi vẽ, mỗi ô được ghép từ **4 phần tư 8×8**. Mỗi phần tư xét 3 ô lân cận: ngang, dọc và chéo.

| Ngang cùng loại | Dọc cùng loại | Chéo cùng loại | Lấy phần tư từ |
|---|---|---|---|
| ✔ | ✔ | ✔ | ô giữa (1,1) |
| ✔ | ✔ | ✘ | ô góc trong (0,3) |
| ✔ | ✘ | – | cạnh trên/dưới (1,0) hoặc (1,2) |
| ✘ | ✔ | – | cạnh trái/phải (0,1) hoặc (2,1) |
| ✘ | ✘ | – | góc ngoài (0,0), (2,0), (0,2), (2,2) |

Quy tắc vẽ sheet:
- Hoa văn bên trong phải **lặp lại theo chu kỳ 16 px** (hàm của `x mod 16`, `y mod 16`), để các phần tư ghép ở bất kỳ đâu cũng không lộ đường nối.
- Mép viền phải **thẳng hoặc lặp chu kỳ 8 px** dọc theo cạnh. Góc ngoài bo trong phạm vi tối đa 8 px.
- Ô ngoài biên bản đồ được coi là "cùng loại", để không hiện bờ ở mép map.

| Địa hình | Sheet | Khung hình | "Cùng loại" gồm |
|---|---|---|---|
| Nước | `tiles/water_auto_0..3.png` | **4 khung**, khoảng 5 fps. Sóng dịch 4 px mỗi khung nên lặp đúng sau 16 px. | nước, cầu, thác |
| Đường đất | `tiles/path_auto.png` | 1 | đường, cầu, cầu thang |
| Đá lát | `tiles/cobble_auto.png` | 1 | đá lát |
| Viền cao nguyên | `tiles/high_auto.png` (chỉ có viền, ruột trong suốt) | 1 | cao nguyên, vách, thác, núi, nước |
| Cỏ | `tiles/grass_0..3.png` | 1 | Không cần autotile, 4 biến thể chọn theo băm vị trí |

**Vách đá** (`tiles/cliff_face.png`, 48×48) không dùng autotile 4 phần tư mà dùng **lưới 3×3 biến thể**:
- Cột: đầu trái / giữa / đầu phải, tùy ô bên trái/phải có phải vách không.
- Hàng: trên (có mép cỏ phủ xuống) / giữa / dưới (có viền chân vách).
- Vách cao ít nhất 2 ô. Cầu thang (`stairs.png`) và thác (`waterfall_*.png`) được đặt chèn vào mặt vách.

### 1.3b Autotile dạng "blob" (đang dùng với gói Ninja Adventure)
Nước, đường đất, sân đá và mặt cao nguyên dùng sheet **80×64** (`*_blob.png`, 5×4 ô):

| Vị trí ô | Nội dung |
|---|---|
| cột 0–2, hàng 0–2 | Đảo 3×3: góc, cạnh, giữa |
| cột 3, hàng 0–2 | Dải dọc rộng 1 ô (đầu / giữa / cuối) |
| cột 0–2, hàng 3 | Dải ngang cao 1 ô (trái / giữa / phải) |
| cột 3, hàng 3 | Ô đứng riêng lẻ |
| cột 4, hàng 0 | Ô góc trong (mỗi phần tư 8×8 là một góc trong) |

Renderer chọn **nguyên ô 16×16** theo 4 ô kề (trái/phải/trên/dưới), sau đó vá góc trong bằng phần tư 8×8 khi ô chéo khác loại. Cách này giữ nguyên nét vẽ của họa sĩ (không cắt ghép giữa các ô khác nhau như sheet 48×64 cũ).

### 1.4 Lớp vẽ
1. Nền: cỏ, đất, nước, vách.
2. Phủ nền: autotile, bọt chân thác, cầu.
3. Phông xa: núi, núi lửa.
4. Vật thể sắp theo đáy Y: cây, nhà, NPC, người chơi. Vật có đáy thấp hơn được vẽ đè lên.
5. Cỏ cao phủ lên chân nhân vật (`tallgrass_overlay.png`).
6. HUD và hộp thoại (JavaFX).

---

## 2. Nhân vật và quái vật

### 2.1 Nhân vật trên bản đồ
| Thuộc tính | Chuẩn |
|---|---|
| Khung | **16×16 px** (kiểu chibi của gói Ninja Adventure). Bản tham khảo GBA dùng 16×32; renderer hỗ trợ cả hai vì luôn đặt đáy khung tại chân. |
| Phần nhìn thấy | Cả khung 16×16, chân chạm đáy khung. |
| Hướng | 4 hướng: xuống, lên, trái, phải. **Phải = lật ngang trái** (không vẽ riêng, trừ khi nhân vật bất đối xứng). |
| Khung hình | **3 khung mỗi hướng**: đứng, bước chân trái, bước chân phải. Chu trình đi: đứng → bước A → đứng → bước B. Lấy từ sheet 64×112 của gói: cột = hướng (xuống, lên, trái, phải), hàng 0 / 1 / 3 = đứng / bước A / bước B. |
| Số màu | ≤ 15 + trong suốt |
| Viền | Viền ngoài 1 px màu tối (gói Ninja Adventure dùng viền gần đen) |
| Bóng | Ellipse riêng 12×4 px, alpha khoảng 25%, vẽ dưới chân (`chars/shadow.png`). |

**Cách đặt tên file** (một file một khung, để dễ thay):
```
chars/<tên>_<hướng>_<khung>.png     hướng ∈ {down, up, left, right}, khung ∈ {0,1,2}
chars/<tên>_<hướng>.png             NPC đứng yên (khung 0)
```
Cũng chấp nhận **sheet 144×32** theo đúng thứ tự 9 khung ở mục 0, nếu sau này chuyển sang dùng sheet.

### 2.2 Quái vật trong trận
| Thuộc tính | Chuẩn |
|---|---|
| Khung | **64×64 px** |
| Phần nhìn thấy | Khoảng **48×48** cho quái cỡ vừa. Quái nhỏ 32–40 px, quái lớn hoặc boss được dùng hết 64×64. Quái đứng trên cạnh dưới (không lơ lửng giữa khung), trừ loài bay. |
| Mặt trước / sau | `front.png` (đối thủ) và `back.png` (phe mình), cùng 64×64 |
| Số màu | ≤ 15 + trong suốt. Biến thể màu hiếm dùng **cùng chỉ mục màu, chỉ khác bảng màu**. |
| Hiển thị | Zoom 2× đến 3× trong màn hình trận |

### 2.3 Icon quái vật
| Thuộc tính | Chuẩn |
|---|---|
| File | **32×64 px = 2 khung 32×32** xếp dọc (khung 2 nhún lên 1–2 px) |
| Phần nhìn thấy | Khoảng 24×24, chạm cạnh dưới khung |
| Số màu | ≤ 8 màu để đọc rõ khi nhỏ |

> **Việc cần làm:** `ui/monster_grass.png` (82×71), `monster_water.png` (84×65), `monster_fire.png` (81×84) và `monster_sprout.png` (308×431) đều chưa đúng chuẩn. Cần vẽ lại thành bộ `front/back 64×64` và `icon 32×64`.

**Cấu trúc thư mục đề xuất:**
```
media/image/monsters/<loài>/front.png   64×64
media/image/monsters/<loài>/back.png    64×64
media/image/monsters/<loài>/icon.png    32×64
```

---

## 3. Giao diện và hộp thoại

### 3.1 Khung 9-slice
| Thuộc tính | Chuẩn |
|---|---|
| File nguồn | Vuông, cạnh là bội số của 8. Bản tham khảo dùng **24×24 = 3×3 ô 8 px**. MONSTERRA hiện dùng `ui/panel_dialog.png` **32×32 với góc 8 px**. |
| Góc | **8×8 px**, bo bằng cách bỏ trống pixel ở góc (không khử răng cưa) |
| Viền | Khoảng 4–5 px từ ngoài vào trong: viền tối → màu nhấn → màu nhấn nhạt → nền. Nền phẳng một màu. |
| Phóng to | Góc và cạnh phóng theo **cùng hệ số nguyên** với zoom bản đồ (`createNineSlicePanel(path, content, 8, 3)`). Cạnh và nền được kéo giãn. |
| Lề chữ | Tối thiểu 2 ô (16 px nguồn) tính từ mép ngoài |

Các khung dùng chung trong `ui/`:
- `panel_dialog.png` cho hội thoại, HUD và menu tạm dừng.
- `dialog_arrow.png` cho mũi tên "tiếp tục".
- `menu_cursor.png` cho con trỏ ▶ của menu.
- `hud_*.png` cho nút góc màn hình (24×24, zoom 2×).

### 3.2 Hộp thoại
- Rộng tối đa 820 px màn hình, nằm ở đáy, lề 18–24 px.
- Hiện **2 dòng** mỗi trang (bản gốc cũng 2 dòng). Chữ hiện dần khoảng 55 ký tự/giây. Nhấn E/Space lần một để hiện hết, lần hai để sang trang hoặc đóng.
- Mũi tên đỏ nhấp nháy ở góc dưới phải khi đã hiện hết trang.
- Tên người nói là một dòng nhỏ phía trên, màu nhấn (`#3858A0`).

> **Việc cần làm:** hộp thoại hiện tại hiển thị toàn bộ đoạn văn trong một trang. Cần thêm phần chia trang 2 dòng.

### 3.3 Font pixel tiếng Việt
Cả hai font dưới đây đã có trong `media/font/` và **đủ toàn bộ dấu tiếng Việt** (đã kiểm tra các ký tự như Ắ, ặ, Đ, ơ, ư, ự, ỹ). Font chỉ sắc nét khi cỡ chữ là **bội số của lưới pixel** của font, đo từ file font:

| Font | Lưới (đo từ file) | Cỡ chữ sắc nét | Dùng cho |
|---|---|---|---|
| **VT323** | 80 đơn vị/pixel, em = 12,5 px | **25 px** (2×), 37,5 px (3×) | Nội dung hội thoại, menu, gợi ý |
| **Pixelcraft** | 120 đơn vị/pixel, em = 9 px | **18 px** (2×), **27 px** (3×), 36 px (4×) | Tiêu đề, tên khu vực, nút lớn |
| Press Start 2P | – | – | ❌ **Không dùng cho tiếng Việt** (thiếu dấu, chỉ có 2/24 ký tự đã thử) |

Quy tắc:
- Chữ màu tối `#404048` trên nền sáng, kèm **bóng 1 px lệch xuống phải** màu `#D0D0DC` (giống chữ hai màu của GBA). Không dùng bóng mờ (blur).
- Dòng có dấu chồng (ví dụ "Ắ", "Ệ") cần khoảng cách dòng ≥ 1,15 em để dấu không chạm dòng trên.

> **Việc cần làm:** CSS hiện đặt `.gba-dialog-text` 27 px và `.gba-menu-item` 27 px bằng VT323, không trùng lưới. Cần đổi sang **25 px**.

---

## 4. Bảng màu MONSTERRA: rừng nhiệt đới và khu nghiên cứu

Nguyên tắc (theo tinh thần Gen 3, tông màu riêng):
- **Tươi, tương phản rõ** giữa các vùng: mặt đất sáng, vật cản tối hơn hẳn, nhân vật có màu bão hòa nhất.
- Mỗi chất liệu là một **dải 4–5 bậc** từ tối đến sáng, **đổi sắc theo độ sáng**: bậc tối ngả lạnh (xanh lam/tím), bậc sáng ngả ấm (vàng). Không chỉ tăng giảm độ sáng.
- Ánh sáng chiếu từ **trên-trái**. Bóng đổ xuống dưới-phải.
- Viền ngoài dùng bậc tối nhất của chất liệu hoặc `#26303A`, **không dùng đen thuần**.
- Mỗi sprite ≤ 15 màu. Nên lấy từ các dải dưới đây thay vì tự pha màu mới.

### 4.1 Rêu và tán rừng (chủ đạo)
| Bậc | Hex | Dùng cho |
|---|---|---|
| 0 viền | `#1C3A28` | Viền cây, bóng sâu |
| 1 | `#2C5E3C` | Tán lá phía khuất |
| 2 | `#3E8048` | Tán lá trung |
| 3 | `#5AA458` | Tán lá sáng |
| 4 | `#80C868` | Điểm sáng |
| 5 | `#B0E488` | Ánh nắng trên lá |

### 4.2 Nền cỏ (sáng, dịu, để nhân vật nổi bật)
`#3D7A5A` · `#5E9E7C` · **`#80C49C` (nền chính)** · `#94D4AC` · `#B4E8C4`
Cỏ cao (vùng có quái): `#1C4A2C` · `#2C6A3C` · `#3F8A4C` · `#5CAC60` · `#88D07C` · `#B0E898`

### 4.3 Gỗ ấm (nhà, cầu, hàng rào, rương)
`#4A2C18` · `#7A4C28` · `#A87038` · `#C89458` · `#E4B878`
Mái ngói: `#6A4A20` · `#A07830` · `#C8A048` · `#E8C870`

### 4.4 Đá cổ (di tích, cột, bệ thờ)
`#40485A` · `#6A7286` · `#8E96A8` · `#B0B6C4` · `#D0D4DC`
Rêu bám đá: `#3F7A4A` · `#5A9E5A` · `#80C070`

### 4.5 Đất, vách đá đỏ, núi lửa
Vách: `#3A2018` · `#6A3C26` · `#965A38` · `#B87850` · `#D49C6C` · `#ECC494`
Đường cát: `#9A7848` · `#C8A868` · `#E0C888` · `#ECD8A0` · `#F8ECC4`
Dung nham (chỉ điểm nhấn): `#D84828` · `#F06838` · `#F8B048`

### 4.6 Nước
`#284878` (viền bờ) · `#3868B8` · **`#4E88E0` (mặt nước)** · `#6AA4F0` · `#98C8F8` · `#E8F6FF` (bọt)

### 4.7 Khu nghiên cứu Monstera (công nghệ, điểm nhấn hiện đại)
| Bậc | Hex | Dùng cho |
|---|---|---|
| Kim loại tối | `#3A4250` | Khung máy, viền |
| Kim loại | `#6E7A8C` | Tường, thiết bị |
| Kim loại sáng | `#A8B4C4` | Mặt phản chiếu |
| Sơn trắng | `#EEF2F6` | Tường phòng lab |
| **Xanh ngọc nghiên cứu** | `#2EA89A` · `#4ED8C4` · `#A8FFF0` | Màn hình, đèn, rune, logo khu nghiên cứu |
| Cam cảnh báo | `#E88A2C` | Biển báo, nút bấm |

### 4.8 Giao diện
Viền khung `#384868` · nhấn `#6890D0` · nhấn nhạt `#A8C8F0` · nền `#FFFFFF`
Chữ `#404048` · bóng chữ `#D0D0DC` · tên người nói `#3858A0` · mũi tên `#E84848`

### 4.9 Da và tóc nhân vật (dùng chung)
Da: `#F8D0A8` / `#E0A070` (bóng). Da ngăm: `#D8A070` / `#A86A40`
Tóc: nâu `#4A3424`, đen `#2A2630`, bạc `#C8C8D4`
Viền nhân vật: `#202028`

---

## 5. Hiện trạng so với chuẩn (cập nhật 04/12/2026, sau khi chuyển sang Ninja Adventure)

| Hạng mục | Hiện tại | Trạng thái |
|---|---|---|
| Tile địa hình | 16×16 từ gói CC0, autotile blob 80×64, vách đá 3×3, cầu thang 1×3 | ✅ Đạt |
| Zoom | Số nguyên 2–5×, tắt làm mịn | ✅ Đạt |
| Nhân vật overworld | 16×16 chibi của gói, 4 hướng × 3 khung | ✅ Đạt (chuẩn đã chỉnh theo gói) |
| Nhà | 48–64×48 px (3–4 ô ngang, 3 ô cao), chân nhà chiếm 2 hàng ô | ✅ Đạt |
| Hoạt ảnh | Thác 5 khung, bọt chân thác 3 khung, khoảng 8 fps | ✅ Đạt |
| Quái vật trận / icon | `monsters/*/front.png` 64×64 và `icon.png` 32×64 (thiết kế của nhóm) | ✅ Đạt |
| Mặt sau quái vật | `back.png` vẫn là bản lật ngang | ⚠️ Cần vẽ mặt sau |
| Khung hội thoại, font | 9-slice 32×32 trắng viền xanh, VT323 25 px | ✅ Đạt |
| Bảng màu mục 4 | Gói Ninja Adventure có bảng màu riêng (tông cam, rêu, gỗ). Bảng ở mục 4 vẫn dùng cho hình nhóm tự vẽ thêm, nên chọn màu gần với gói. | ℹ️ Lưu ý |

Ghi chú:
- `chars/shadow.png` là ngoại lệ duy nhất được phép có độ trong suốt một phần (bóng đổ alpha khoảng 25%).
- Cập nhật hình bản đồ: `python3 tools/sprites/import_ninja_adventure.py` (cần gói gốc trong `refs/ninja_adventure/`).
- Tạo lại sprite quái vật từ ảnh nguồn: `python3 tools/sprites/convert_monsters.py`.

## 5b. Bản đồ phân lớp Thung Lũng Thác Đôi (gói "Zelda-like tilesets and sprites", CC0)

Từ 12/2026 `valley.map` là bản đồ **64×48** dựng từ gói CC0 của **ArMM1998** (https://opengameart.org/content/zelda-like-tilesets-and-sprites). Gói gốc nằm ở `refs/zelda_like/` (không đưa lên git). Chạy `python3 tools/sprites/import_zelda_like.py` để dựng lại toàn bộ hình và 3 file map.

| File | Nội dung | Chuẩn |
|---|---|---|
| `media/image/overworld/monstera_valley.png` | Atlas tile **256 px rộng** (16 cột × 16×16 px), đã loại tile trùng, có kênh alpha | gid 0 = ô trống, gid *n* = ô thứ *n−1* theo hàng |
| `media/image/overworld/monstera_valley.anim` | Tile động (nước 4 khung, thác 4 khung, bọt chân thác) | `gid khung… fps×100` |
| `media/image/overworld/monstera/chars/*.png` | Người chơi 16×32 (4 hướng × 4 khung), NPC 16×32 (giáo sư, huấn luyện viên, thương nhân, dân làng, cậu bé) | Chân chạm đáy ảnh, nền trong suốt |
| `media/image/overworld/monstera/props/*.png` | Rương đóng/mở, đài phun nước (3 khung 48×48), lửa trại (7 khung), khúc gỗ, biển báo, bàn | Neo đáy giữa vùng chiếm chỗ |
| `data/map/valley.map`, `lab_inner.map`, `cave_floor_1.map` | Bản đồ phân lớp | Xem `docs/ui/overworld-map.md` |

Điểm lệch so với yêu cầu ban đầu (gói không có sẵn, nên được xử lý như sau):
- `log.png` là quái thân cây, không phải cỏ cao. **Cỏ cao** được vẽ bằng code từ bảng màu của gói; `log.png` chưa dùng.
- `NPC_test.png` chỉ là hình nhân vật hói để thử (không có `NPC.png`). **NPC** là bản đổi màu áo, tóc từ `character.png`.
- Gói không có mái đỏ hay mái xanh lam. **Mái nhà** là bản đổi màu của mái nâu (phía trên đường diềm mái).
- Gói không có tinh thể. **Tinh thể** là tảng đá trong hang đổi sang tông xanh, kèm quầng sáng.
- Bờ nước, đường đất và quảng trường được **tự sinh** bằng thuật toán autotile 8 hướng từ đúng màu của gói (viền trắng bọt nước, mép đất tối).
- Nhà trong gói rộng 5 ô, cao 6 ô; nhân vật cao 2 ô. Đây là tỉ lệ gốc của gói, giữ nguyên.
- Quái vật vẫn là 3 con khởi đầu của nhóm (`monsters/*`), chưa đổi.

Mới: tile hình luôn được vẽ từng ô (cắt riêng từ atlas) và camera làm tròn theo pixel màn hình, nên không có khe sáng giữa các ô ở mọi mức zoom nguyên.

## 6. Kiểm tra trước khi nộp một sprite
- [ ] Kích thước đúng chuẩn và là bội số của 8 (tile, nhân vật, quái, icon).
- [ ] Nền trong suốt thật (alpha 0), không có viền nhòe nửa trong suốt.
- [ ] ≤ 15 màu khác nhau (không tính trong suốt).
- [ ] Không khử răng cưa, không có gradient mịn.
- [ ] Màu lấy từ bảng ở mục 4.
- [ ] Nhân vật có chân chạm đáy khung, đủ 4 hướng × 3 khung, đúng tên file.
- [ ] Đã xem trong game ở zoom 3× (`./mvnw javafx:run`).
- [ ] Là hình tự vẽ hoặc có giấy phép rõ ràng. **Không lấy từ `refs/`.**
