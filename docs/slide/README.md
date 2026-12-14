# MONSTERRA — Bộ slide báo cáo cuối kỳ

Thư mục này chứa **bộ slide 8 trang** cho bài báo cáo cuối kỳ môn **Lập trình hướng đối tượng**
của nhóm 1 (dự án MONSTERRA).

## Tệp chính

| Tệp | Mô tả |
| --- | --- |
| `MONSTERRA_Nhom1_BaoCaoCuoiKy.pptx` | Bộ slide 8 trang, khổ 16:9, có speaker notes tiếng Việt. |
| `MONSTERRA_Nhom1_BaoCaoCuoiKy.pdf` | Bản PDF để dự phòng khi máy trình chiếu không cài PowerPoint. |
| `MONSTERRA_Nhom1_ThuyetTrinh.md` | Kịch bản thuyết trình chi tiết theo từng slide. |
| `assets/battle_gameplay.png` | Ảnh chụp màn hình trận đấu thực tế (1616×965) dùng cho slide 5. |

## Nội dung 8 slide

1. **Bìa & đề tài** — MONSTERRA, game nhập vai chiến thuật thu thập – huấn luyện – tiến hóa quái thú.
2. **Thành viên nhóm** — 5 thành viên, MSSV, vai trò và phần việc bàn giao.
3. **Nhiệm vụ & tiến độ** — phân rã đầu việc A01–A06, B, C, D, E01–E07 và quy trình làm việc.
4. **Kiến trúc & công nghệ** — kiến trúc phân lớp DDD, quy tắc phụ thuộc, Java 21 / JavaFX / SQLite / Maven.
5. **Kết quả** — số liệu đã kiểm chứng, ảnh chụp màn hình trận đấu thực tế, luồng chơi end-to-end.
6. **Áp dụng OOP** — 4 trụ cột kèm dẫn chứng mã nguồn thật.
7. **Design pattern & SOLID** — Strategy, Factory, State, Port–Adapter, Composition, Generics.
8. **Bài học & Q&A** — bài học, khó khăn, hướng phát triển, lệnh chạy thử.

## Sinh lại bộ slide

Bộ slide được sinh hoàn toàn bằng script, **không chỉnh sửa file template gốc**:

```powershell
python tools/slides/build_monsterra_deck.py
python tools/slides/verify_deck.py
```

Script dùng `python-pptx` và các sprite/ảnh thật trong `src/main/resources/media/image/`
(`ui/logo_monsterra.png`, `monsters/*`), bảng màu lấy từ design token của dự án.
Slide 5 dùng ảnh chụp màn hình thật `docs/slide/assets/battle_gameplay.png`, giữ nguyên
tỉ lệ khung hình (không crop, không kéo giãn).

Yêu cầu: Python 3.11+, `pip install python-pptx Pillow`.

## Lưu ý

- Các tệp `template_slide.pptx` và `template_slide_1..4.pptx` là **bản gốc tham khảo**, giữ nguyên,
  không bị dùng lại hay sửa đổi.
- Số liệu trong slide khớp với `docs/release/RELEASE_NOTES.md`: 207/207 test pass,
  70 loài quái thú, 27 kỹ năng, 9 hệ, 5 bậc tiến hóa, 6 khu vực, 3 Gym, 2 Boss.
