# MONSTERRA — Kịch bản thuyết trình

> Bản gợi ý 8 slide, thời lượng khoảng 8–10 phút. Có thể đọc trực tiếp từ speaker notes trong file PPTX.

## Slide 1 — Bìa: MONSTERRA

Chào thầy và các bạn. Nhóm 1 trình bày đề tài MONSTERRA — game nhập vai chiến thuật thu thập, huấn luyện và tiến hóa quái thú, viết bằng Java 21 và JavaFX. Điểm nhấn của đồ án là dùng một hệ thống nhiều thực thể tương tác để vận dụng OOP: từ Monster, Skill, Stats đến Battle Engine, AI thích nghi và lớp lưu trữ SQLite. Hôm nay nhóm sẽ đi qua đội ngũ, cách chia việc, kiến trúc, kết quả chạy thật và những gì học được từ OOP.

## Slide 2 — Đội ngũ & vai trò

Nhóm có 5 thành viên, chia theo 5 workstream độc lập nhưng giao tiếp qua interface đã chốt trước. Mỗi bạn phụ trách một mảng có sản phẩm bàn giao rõ ràng: gameplay và tài liệu, battle system, monster và progression, AI và dữ liệu, cuối cùng là UI và kiến trúc. Cách chia này giúp các nhánh phát triển song song, hạn chế giẫm chân và mỗi PR đều có người review.

## Slide 3 — Nhiệm vụ & cách làm

Đây là cách nhóm biến phân công thành quy trình hằng ngày. Mỗi task có mã A01–E07, đi kèm tiêu chí hoàn thành. Buổi stand-up chốt việc hôm nay, sau đó tạo nhánh, code, viết unit test, mở PR, review chéo, merge và để CI chạy trên Java 21. Definition of Done không phải 'code xong' mà là code có test, có review và CI xanh. Nhờ vậy, con số cuối cùng là 156 tệp Java nguồn, khoảng 23.100 dòng mã và 207 bài test.

## Slide 4 — Kiến trúc & công nghệ

Kiến trúc đi theo hướng DDD phân lớp. UI JavaFX chỉ gọi application use case; application điều phối domain và định nghĩa port; domain chứa luật chơi thuần và không được import javafx, infra hay ui; infra cài đặt port bằng JSON loader và SQLite adapter. Main.java là composition root duy nhất, nơi new các implementation và tiêm qua constructor. Quy tắc một chiều này là thứ cho phép test domain chạy headless, không cần khởi tạo giao diện.

## Slide 5 — Kết quả

Kết quả là một vòng chơi hoàn chỉnh: New Game, khám phá overworld, gặp quái, chiến đấu theo lượt, bắt quái, nhận EXP, lên cấp, đánh Gym/Boss và lưu tiến trình. Nội dung gồm 70 loài, 27 kỹ năng, 9 hệ, 5 bậc hiếm, 6 khu vực, 3 Gym và 2 Boss. AI có 4 mức từ EASY đến BOSS. Toàn bộ 207 test pass, 0 failure, 0 error. Ảnh bên phải là ảnh chụp màn hình trận đấu thực tế trong bản build R01, không phải hình ghép.

## Slide 6 — Ứng dụng OOP (1/2): bốn trụ cột

Phần này là trọng tâm môn học. Đóng gói thể hiện ở Monster: field private, HP bị clamp, danh sách kỹ năng trả ra dưới dạng unmodifiable. Trừu tượng hóa thể hiện ở 18 interface như BattleEngine, DamageCalculator, BattleAI, SavePort. Kế thừa thể hiện ở hệ GameException và các exception con. Đa hình thể hiện ở chỗ Battle Engine chỉ biết interface, có thể thay AI hoặc calculator mà không sửa nơi gọi. Nhóm cũng ưu tiên composition: Monster có Stats, Skill, StatusEffect thay vì kế thừa sâu.

## Slide 7 — Ứng dụng OOP (2/2): design pattern & SOLID

Các mẫu thiết kế xuất hiện tự nhiên từ bài toán, không phải gắn cho có. Strategy cho AI và các calculator; Factory cho BattleAIFactory và MonsterFactory; State cho vòng đời trận đấu; Port–Adapter cho lưu trữ; composition và generic cho mô hình dữ liệu. Nguyên lý SOLID được nhìn thấy rõ nhất ở chữ D: application phụ thuộc SavePort, còn SQLite chỉ là một adapter cắm vào. Nhờ đó thay đổi lưu trữ không kéo theo thay đổi luật chơi.

## Slide 8 — Tổng kết, Q&A

Tổng kết: điều nhóm học được nhiều nhất là thiết kế bằng hợp đồng, bảo vệ bất biến và viết test cho domain trước khi ghép UI. Thách thức lớn nhất là merge conflict khi tách lớp, các lỗi NPE nhỏ và cân bằng độ khó; nhóm xử lý bằng nhánh nhỏ, test hồi quy và data-contract test. Hướng phát triển gồm evolution lineage, combat simulator, thêm nội dung và PvP. Nhóm sẵn sàng nhận câu hỏi của thầy và các bạn. Cảm ơn mọi người đã lắng nghe.
