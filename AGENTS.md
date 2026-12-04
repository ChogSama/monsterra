# MONSTERRA — Workspace Agent Rules

## UI & Pixel Art Asset Rules (Mandatory)

1. **Bắt buộc dùng ảnh PNG Sprite tách nền cho UI:**
   - Mọi thành phần đồ họa giao diện của game **MONSTERRA** (logo, khung nút bấm, khung hội thoại/panel, icon, con trỏ/linh vật, nhân vật) **phải sử dụng file ảnh `.png` sprite tách nền trong suốt** đặt trong `src/main/resources/media/image/`.
   - Khi hiển thị sprite pixel trong JavaFX, luôn tắt làm mịn (`ImageView.setSmooth(false)`, `GraphicsContext.setImageSmoothing(false)`) để giữ độ sắc nét của điểm ảnh 16-bit.

2. **Tuyệt đối cấm vẽ giả bằng hình học hoặc CSS phẳng:**
   - **KHÔNG** dùng các hình cơ bản của JavaFX (`Circle`, `Polygon`, `Rectangle`, `Canvas.fillOval`, `SVGPath` vector phẳng) để vẽ giả logo, lá cây, nút gỗ/đá hay quái thú.
   - **KHÔNG** tự chấm điểm ảnh thủ công bằng mảng ký tự (`String[]` pixel matrix / `WritableImage` thủ công) để thay thế cho sprite art thật.
   - **KHÔNG** dùng CSS phẳng bo tròn (`-fx-background-radius`, gradient CSS đơn giản) để giả làm nút bấm Pixel Art.

3. **Vai trò của JavaFX & CSS trong UI:**
   - JavaFX và CSS chỉ đảm nhận bố cục (layout layering), nạp ảnh PNG sprite (`ImageView` / `BackgroundImage`), hiển thị text sắc nét, xử lý điều hướng chuột/phím, hiệu ứng hover tinh tế và chuyển cảnh mượt.
   - Tránh lạm dụng hiệu ứng đổ bóng mờ đậm (`dropshadow(gaussian, ...)`).
   - Tên hiển thị của game là **MONSTERRA** (không chèn dòng chữ `PIXEL WORLD`).

4. **Phân tách phong cách Pixel 8-bit & 16-bit theo ngữ cảnh:**
   - **Di chuyển trên bản đồ (Overworld / Map):** sử dụng phong cách **pixel 8-bit** cổ điển (tile bản đồ, nhân vật đi lại, NPC/cây cối trên map gọn nhẹ, bảng màu tối giản chuẩn 8-bit, luôn tắt làm mịn `setImageSmoothing(false)`).
   - **Tương tác & Chiến đấu (Dialogue, Panel tương tác, Battle UI):** sử dụng phong cách **pixel 16-bit** chi tiết và sắc nét (sprite quái thú 16-bit, khung giấy da RPG, chân dung nhân vật, hiệu ứng chiêu thức 16-bit).

5. **Phạm vi công việc:**
   - Ưu tiên tập trung vào lớp **UI/UX** (giao diện, sprite PNG, bố cục, luồng điều hướng, hiệu ứng và callback sạch để ghép với logic của team).
