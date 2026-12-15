# MONSTERRA — Hồ sơ chuẩn bị bảo vệ đồ án

> Tài liệu này trả lời trực tiếp 10 câu hỏi mẫu trong `docs/final-project-defense/MOCK_QUESTIONS.md`,
> bám theo cấu trúc `TEMPLATE.md`, và **chỉ sử dụng bằng chứng có thật trong source code**.
> Mọi con số dưới đây đã được kiểm chứng lại trên nhánh `docs/final-defense-preparation`
> tại commit `a336771` (ngày 15/12/2026).

---

## 1. Thông tin tài liệu

| Trường | Nội dung |
|---|---|
| Dự án | **MONSTERRA** — game nhập vai quái thú theo lượt, JavaFX + Java 21 |
| Hình thức | Bảo vệ đồ án cuối kỳ (Final Project Defense) |
| Nhóm | Nhóm 1 |
| Ngày / Phiên bản | 15/12/2026 — v1.0 |
| Công nghệ chính | Java 21, JavaFX 21, Maven Wrapper, Gson, SQLite (JDBC), JUnit 5 |
| Kiến trúc | DDD 4 lớp: `domain` / `application` / `infra` / `ui`, hàn nối tại `Main.java` |
| Điểm nhấn kỹ thuật | Tách domain khỏi UI, Strategy cho mọi quy tắc chiến đấu, AI thích ứng, lưu game transaction + schema version |

### 1.1. Ảnh chụp kỹ thuật đã kiểm chứng

| Hạng mục | Giá trị | Cách kiểm chứng |
|---|---|---|
| File Java production | **156** | `mvnw clean test` → `Compiling 156 source files` |
| File Java test | **46** | `mvnw clean test` → `Compiling 46 source files` |
| Tổng test | **207 — 0 failures, 0 errors, 0 skipped** | `mvnw -B clean test`, BUILD SUCCESS (36,5 s) |
| Interface trong `src/main` | **17** | `Select-String '^public interface'` |
| Abstract class trong `src/main` | **0** | `Select-String 'abstract class'` → không có kết quả |
| `instanceof` trong `src/main` | **4** | chỉ ở `AdaptiveBattleAI`, `IconFactory`, `LevelUpScreen` |
| Reflection (`Class.forName`, `newInstance`) | **0** | không có kết quả tìm kiếm |
| Import JavaFX/UI/Infra trong `domain` | **0** | quét toàn bộ `src/main/java/com/monsterra/domain` |
| Import JavaFX/UI/Infra trong `application` | **0** | quét toàn bộ `src/main/java/com/monsterra/application` |
| Loài (species) | **70** | `src/main/resources/data/entity/species.json` |
| Kỹ năng (skills) | **27** | cùng file |
| Hệ nguyên tố | **9** | `Type.java`: NORMAL, FIRE, WATER, GRASS, ELECTRIC, EARTH, AIR, LIGHT, DARK |
| Độ hiếm | **5** | `Tier.java`: COMMON, ELITE, EPIC, LEGENDARY, MYTHICAL |
| Starter | **6** | `species.json` → `starterSpeciesIds` |
| Khu vực | **6** | `src/main/resources/data/map/areas.json` |
| Gym / Boss / Region | **3 / 2 / 2** | `src/main/resources/data/map/progression.json` |

> **Lưu ý khi trả lời:** không nói "chúng em có 8 tier" — con số đúng là **5 tier**.
> Nếu bị hỏi về độ phủ test: 207 test là con số chạy được, không phải con số ước lượng.

---

## 2. Tổng quan dự án

### 2.1. Mô tả ngắn

MONSTERRA là game nhập vai quái thú theo lượt, người chơi chọn một Starter, khám phá bản đồ
pixel 8-bit, bắt quái, luyện cấp, đánh Gym Leader và Boss để mở khóa vùng mới.
Toàn bộ luật chơi (sát thương, bắt quái, chạy trốn, thứ tự lượt, trạng thái, tiến trình)
nằm trong lớp `domain` **không phụ thuộc JavaFX**, còn giao diện chỉ hiển thị và chuyển tiếp
sự kiện. Dữ liệu tĩnh (70 loài, 27 kỹ năng, bản đồ, Gym/Boss) nằm trong JSON; tiến trình
người chơi lưu trong SQLite.

### 2.2. Mục tiêu và phạm vi

- **Mục tiêu chính:** chứng minh một vertical slice chơi được trọn vòng
  (New Game → Explore → Battle → Reward → Save/Load → Gym/Boss → Region unlock),
  với kiến trúc tách lớp kiểm thử được.
- **Đối tượng:** sinh viên/giảng viên đánh giá kiến trúc phần mềm; người chơi thích RPG pixel.
- **Trong phạm vi:** battle theo lượt, 9 hệ, 5 tier, capture, item, status effect,
  level up, Ascension (thay cho evolution tuyến tính), 3 Gym, 2 Boss, 2 Region, save/load SQLite.
- **Ngoài phạm vi:** multiplayer, network, engine vật lý thời gian thực, nội dung AIR hoàn chỉnh,
  evolution theo dòng tiến hóa.

### 2.3. Kiến trúc tổng thể

```
┌────────────────────────────────────────────────────────────┐
│ ui/            JavaFX: screen, component, navigation        │
│                (chỉ hiển thị + chuyển tiếp sự kiện)         │
├────────────────────────────────────────────────────────────┤
│ application/   Use case, port (GameCatalog, SavePort),      │
│                GameSessionUseCase, Reward, Progression      │
├────────────────────────────────────────────────────────────┤
│ domain/        Model + mechanic thuần Java                  │
│                (battle engine, AI, calculator, rules)       │
├────────────────────────────────────────────────────────────┤
│ infra/         JsonGameCatalog, SqliteSaveAdapter           │
└────────────────────────────────────────────────────────────┘
                 ▲ mũi tên phụ thuộc chỉ hướng lên trên
```

- `Main.java` là **composition root duy nhất**: khởi tạo catalog, save adapter, use case,
  battle engine rồi tiêm vào `SceneNavigator` (xem `Main.java:47-74` và `Main.java:100-111`).
- `domain` không import `javafx`, `ui`, `infra` hay `application` — đã kiểm chứng bằng grep.
- `application` không import `javafx`, `ui`, `infra` — giao tiếp qua port
  (`GameCatalog`, `SavePort`), hiện thực nằm ở `infra`.
- UI gọi use case qua `SceneNavigator`; logic gọi ngược lại UI bằng callback
  `OverworldEvents` với **null object** `OverworldEvents.NONE`.

### 2.4. Quyết định thiết kế quan trọng

| Quyết định | Lý do | Đánh đổi / giới hạn |
|---|---|---|
| DDD 4 lớp, dependency một chiều | Domain test được không cần JavaFX; thay UI không đụng luật chơi | Nhiều interface/port hơn, cần kỷ luật khi thêm tính năng |
| Strategy cho calculator (damage, capture, run, turn order…) | Mỗi luật thay thế độc lập, test bằng đối tượng giả | Nhiều class nhỏ; đọc code phải lần theo constructor injection |
| AI thích ứng theo `BattleType` → `Difficulty` | Một implementation phục vụ Wild/NPC/Gym/Boss | Hành vi AI phụ thuộc dữ liệu snapshot, khó debug hơn AI cố định |
| Dữ liệu JSON trên classpath, map thủ công bằng Gson DTO | Type-safe, fail-fast, không cần reflection | Thêm loại nội dung mới phải sửa code loader |
| SQLite + transaction + `schema_version` | Lưu/khôi phục atomic, phát hiện save cũ | Chưa có backup/SHA ngoài file DB |
| Ascension thay evolution tuyến tính | Tránh nổ số lượng sprite/lineage trong thời gian đồ án | Khác kỳ vọng "tiến hóa" quen thuộc của người chơi |
| Không dùng abstract class | Ưu tiên composition; interface + record/enum đủ biểu đạt | Không có Template Method "chuẩn" để trình diễn (xem Câu 3) |

---

## 3. Trả lời 10 câu hỏi bảo vệ

### Câu 1 — Tách domain khỏi presentation như thế nào? Lợi ích?

**Trọng tâm đánh giá:** kiến trúc phân lớp, SRP, khả năng test không cần UI.

**Trả lời ngắn (nói trong ~30 giây):**
> "MONSTERRA chia 4 lớp `domain`, `application`, `infra`, `ui`. Domain là Java thuần, không có
> một dòng import JavaFX nào. UI chỉ gọi use case và hiển thị kết quả; mọi quyết định
> sát thương, thứ tự lượt, bắt quái đều nằm trong domain. Nhờ vậy 207 test chạy được
> mà không cần mở cửa sổ game."

**Giải thích và bằng chứng**

1. **Cấu trúc package thể hiện vai trò:**
   - `domain/model` — thực thể: `Monster`, `Species`, `Skill`, `Battle`, `Trainer`, `Team`, `Inventory`.
   - `domain/mechanic` — luật: `battle/engine`, `battle/calculator`, `battle/ai`, `battle/rules`,
     `progression`, `collection`, `reward`.
   - `application/usecase` + `application/port` — điều phối và hợp đồng.
   - `infra/loader`, `infra/persistence` — hiện thực port.
   - `ui/screen`, `ui/navigation`, `ui/component`, `ui/overworld`, `ui/board`, `ui/battle` — JavaFX.

2. **Bằng chứng "không phụ thuộc":** quét toàn bộ `src/main/java/com/monsterra/domain`
   với mẫu `import javafx|import com.monsterra.(ui|infra|application)` → **0 kết quả**.
   Tương tự với `application` → **0 kết quả**.

3. **Composition root duy nhất:** `Main.java` khởi tạo `JsonGameCatalog`, `SqliteSaveAdapter`,
   các use case, rồi `new SceneNavigator(settings, sessionService)` (`Main.java:47-74`).
   Không screen nào tự `new` repository hay tự đọc file.

4. **UI chỉ chuyển tiếp sự kiện:** `OverworldEvents` là interface callback
   (`OverworldEvents.java:9-37`), `SceneNavigator` nối nó với `GameSessionUseCase`
   (`SceneNavigator.java:77`, `SceneNavigator.java:110-151`).

5. **Lợi ích test:** `VerticalSliceIntegrationTest` chạy trọn vòng New Game → battle → reward →
   save/load mà không khởi tạo JavaFX. Các test UI (`PixelBattleScreenLayoutTest`,
   `SceneNavigatorTest`) là nhóm riêng, không trộn với test luật chơi.

**Mã minh họa — chiều phụ thuộc**

```java
// Main.java:47-51 — infra được tạo ở rìa, không rò vào domain
GameSettings settings = new GameSettings();
GameCatalog catalog = JsonGameCatalog.loadDefault();
ProgressionService progressionService = new DefaultProgressionService();
SavePort savePort = new SqliteSaveAdapter(...);
```

**Khái niệm cần nắm:** N-Tier/Layered Architecture, Dependency Inversion, Port–Adapter,
Single Responsibility Principle, testability.

**Câu hỏi tiếp theo có thể bị hỏi**

1. "Nếu đổi JavaFX sang LibGDX thì sửa bao nhiêu file?" → Chỉ lớp `ui` và `Main`;
   domain/application/infra giữ nguyên vì không có import UI.
2. "UI có được gọi thẳng `SqliteSaveAdapter` không?" → Không. UI chỉ thấy `GameSessionUseCase`;
   `SavePort` được tiêm từ `Main`.
3. "Làm sao chứng minh không có phụ thuộc ngược?" → Chạy lệnh grep trong phần bằng chứng,
   hoặc chỉ vào `pom.xml` không có module vòng.

**Giới hạn / phương án khác:**
- Chưa có công cụ kiểm tra kiến trúc tự động (ArchUnit). Đây là hướng nâng cấp rõ ràng:
  thêm test ArchUnit để CI chặn import sai về sau.
- `SceneNavigator` khá lớn (544 dòng) vì vừa điều hướng vừa gắn callback; có thể tách
  `SessionOverworldBridge` thành class riêng.

---

### Câu 2 — Strategy + Null Object loại bỏ null check như thế nào?

**Trọng tâm:** áp dụng design pattern để giảm rẽ nhánh và tăng độ bền.

**Trả lời ngắn:**
> "Mỗi quy tắc chiến đấu là một interface Strategy: `DamageCalculator`, `CaptureCalculator`,
> `RunCalculator`, `TurnOrderResolver`, `BattleActionValidator`, `BattleAI`… Engine nhận chúng
> qua constructor và gọi như nhau, không cần `if (calculator != null)`. Ở tầng UI, thay vì trả
> `null` khi chưa có logic, chúng em trả `OverworldEvents.NONE` — một null object no-op."

**Giải thích và bằng chứng**

1. **17 interface** trong `src/main`, tiêu biểu:
   - `BattleEngine`, `BattleAI`, `PatternAnalyzer`, `ActionEvaluator`
   - `DamageCalculator`, `CaptureCalculator`, `RunCalculator`, `TurnOrderResolver`,
     `BattleActionValidator`, `ItemResolver`
   - `GameCatalog`, `SpeciesRegistry`, `SavePort`, `ProgressionService`, `OverworldEvents`.

2. **11 implementation Strategy** đã xác nhận:
   `AdaptiveBattleAI`, `DefaultActionEvaluator`, `DefaultPatternAnalyzer`,
   `DefaultTurnOrderResolver`, `StandardCaptureCalculator`, `StandardDamageCalculator`,
   `StandardRunCalculator`, `DefaultBattleActionValidator`, `DefaultBattleEngine`,
   `InMemoryItemResolver`, `DefaultProgressionService`.

3. **Null Object thật trong code:**

```java
// OverworldEvents.java:9-12
public interface OverworldEvents {
    OverworldEvents NONE = new OverworldEvents() {
    };
```

4. **Ba điểm chuẩn hóa null, không cần null check rải rác:**
   - `SceneNavigator.java:77` — không có session thì dùng `OverworldEvents.NONE`.
   - `SceneNavigator.java:157` — `setOverworldEvents(null)` được chuẩn hóa thành `NONE`.
   - `OverworldScreen.java:102` — `events == null ? OverworldEvents.NONE : events`.

5. **Không có null check trong engine:** `DefaultBattleEngine` nhận calculator qua constructor
   (`Main.java:100-111`) và gọi trực tiếp; không có `if (damageCalculator != null)`.

**Mã minh họa — Strategy injection**

```java
// Main.java:103-111 (rút gọn)
return new DefaultBattleEngine(
        ...,
        new StandardDamageCalculator(random),
        new DefaultTurnOrderResolver(random),
        new StandardCaptureCalculator(random),
        new StandardRunCalculator(random),
        ...);
```

**Khái niệm:** Strategy Pattern, Null Object Pattern, Dependency Injection,
Program to an interface, Open/Closed Principle.

**Câu hỏi tiếp theo**

1. "Strategy khác gì với `if/else`?" → `if/else` buộc engine biết mọi biến thể; Strategy
   đẩy quyết định ra ngoài, thêm biến thể chỉ cần thêm class + wiring.
2. "Null Object có che giấu bug không?" → Có trade-off: no-op im lặng. Vì vậy `NONE` chỉ dùng cho
   callback UI, nơi "không làm gì" là hành vi hợp lệ; các port bắt buộc (`SavePort`, `GameCatalog`)
   **không** có null object, thiếu là lỗi khởi tạo ngay.
3. "Có chỗ nào còn `instanceof`?" → 4 chỗ, trong đó `AdaptiveBattleAI.java:122` là
   capability check có chủ đích để dùng API phân tích nâng cao nếu analyzer hỗ trợ.

**Giới hạn:** chưa có `NullBattleAI`/`NullSavePort` (không cần, vì đó là dependency bắt buộc).
Có thể thêm `Objects.requireNonNull` đồng loạt trong constructor — hiện đã có ở nhiều class
(`StandardCaptureCalculator.java:24`, `AdaptiveBattleAI.java:56`).

---

### Câu 3 — Template Method giữ workflow cố định, hook cho subclass?

**Trọng tâm:** đóng gói trình tự xử lý, đa hình qua hook.

**Trả lời ngắn (trung thực):**
> "MONSTERRA **không dùng abstract class** — chúng em chọn composition thay vì inheritance.
> Nhưng ý tưởng Template Method vẫn hiện diện: `DefaultBattleEngine.resolveTurn()` là một
> trình tự cố định gồm validate → xác định thứ tự → thực thi hành động → xử lý hậu quả →
> end-of-turn. Các bước biến thiên được 'hook' bằng Strategy được tiêm vào, không phải
> override phương thức."

**Giải thích và bằng chứng**

1. **Không có abstract class:** tìm `abstract class` trong `src/main` → 0 kết quả.
   Đây là quyết định có chủ đích, không phải thiếu sót.

2. **Trình tự cố định trong `DefaultBattleEngine`:**
   - `resolveTurn(...)` — `DefaultBattleEngine.java:224`
   - `resolveValidEnemyAction(...)` — `:303`
   - `executeSingleAction(...)` — `:352`
   - `executeSkill(...)` — `:387`
   - `applySkillEffects(...)` — `:496`
   - `applyBattleDamage(...)` — `:663`
   - `handleDefenderFainted(...)` — `:692`
   - `executeSwitch(...)` — `:727`, `executeItem(...)` — `:762`,
     `executeCatch(...)` — `:832`, `executeEscape(...)` — `:868`
   - `applyEndOfTurnPhase(...)` — `:891`

3. **Các "hook" là Strategy, không phải abstract method:**
   `DamageCalculator`, `TurnOrderResolver`, `BattleActionValidator`, `CaptureCalculator`,
   `RunCalculator`, `ItemResolver`, `StatusEffectProcessor`.

4. **Vì sao chọn composition:** engine là `class` thường, có thể test với calculator giả
   mà không cần tạo subclass; tránh deep hierarchy — phù hợp Câu 8.

**Mã minh họa — template method "không kế thừa"**

```java
// DefaultBattleEngine.java:224 — trình tự cố định
public BattleResult resolveTurn(Battle battle, BattleAction playerAction, BattleAction enemyAction) {
    // validate → resolve order → execute actions → end-of-turn
}
```

**Khái niệm:** Template Method, Hollywood Principle ("don't call us, we'll call you"),
Composition over Inheritance, Strategy.

**Câu hỏi tiếp theo**

1. "Nếu không có Template Method thì mất gì?" → Mất khả năng thay đổi **một bước** bằng subclass;
   bù lại có thể thay bằng Strategy, linh hoạt hơn vì thay được lúc runtime.
2. "Khi nào sẽ dùng abstract class?" → Khi nhiều loại battle chia sẻ state + trình tự nhưng
   khác hook, ví dụ battle real-time vs turn-based; hiện chỉ có một loại nên không cần.
3. "Làm sao đảm bảo thứ tự bước không bị phá?" → `resolveTurn` là `public` duy nhất;
   các bước là `private`, không thể gọi tắt từ ngoài.

**Giới hạn:** không có test riêng khẳng định "thứ tự bước" (order-of-invocation);
có thể thêm test với spy calculator để chứng minh.

---

### Câu 4 — Vì sao getter trả bản copy / `unmodifiableList`?

**Trọng tâm:** encapsulation, immutable view, chống rò rỉ tham chiếu.

**Trả lời ngắn:**
> "Nếu trả thẳng list nội bộ, bên ngoài có thể `add/remove/clear`, phá bất biến của đối tượng.
> MONSTERRA trả view không sửa được: `Monster.getSkills()`, `Team.getMembers()`,
> `Trainer.getCollection()`, `BattleSessionContext.getEvents()`. Với dữ liệu nhạy cảm như HP,
> chúng em clamp ngay trong setter thay vì tin vào caller."

**Giải thích và bằng chứng**

1. **Unmodifiable view:**
   - `Monster.java:209` — `Collections.unmodifiableList(skills)`
   - `Monster.java:281` — `Collections.unmodifiableSet(EnumSet.copyOf(statusEffects.keySet()))`
   - `Team.java:144` — `Collections.unmodifiableList(members)`
   - `Trainer.java:72` — `Collections.unmodifiableList(collection)`
   - `Trainer.java:117` — `Collections.unmodifiableList(badges)`
   - `BattleSessionContext.java:57` — `Collections.unmodifiableList(events)`

2. **Immutable/copy ở value object:**
   - `Skill.java:78` — `List.copyOf(effects)`
   - `Species.java:38-39` — `List.copyOf(types)`, `List.copyOf(learnableSkills)`
   - `GymDefinition.java:70-76`, `BossDefinition.java:60-63`, `AreaDefinition.java:58`,
     `RegionDefinition.java:46-48` — copy danh sách cấu hình.

3. **Bảo vệ bất biến số học (không chỉ list):**
   - `Monster.java:184` — `currentHp = Math.clamp(currentHp, 0, stats.getMaxHp())`
   - `Monster.java:188` — clamp theo max HP hiệu dụng (buff/debuff)
   - `Monster.java:338` — `int effectiveDamage = Math.min(currentHp, damage)`
   - `Monster.java:352` — heal clamp `[0, effectiveMaxHp]`
   - `Stats.java:17-19` — chặn stat âm ngay constructor.

4. **Đồng bộ bản sao khi battle kết thúc:** `Monster.java:361` đồng bộ HP từ battle copy về
   monster gốc, tránh hai nguồn sự thật.

**Mã minh họa**

```java
// Monster.java:182-188
public void setCurrentHp(int currentHp) {
    this.currentHp = Math.clamp(currentHp, 0, stats.getMaxHp());
}
```

**Khái niệm:** Encapsulation, Defensive Copy, Immutable View, Reference Leakage,
Invariant, Value Object.

**Câu hỏi tiếp theo**

1. "`unmodifiableList` có phải copy không?" → Không, nó là **view**; sửa qua list gốc vẫn thấy.
   Vì vậy với dữ liệu cấu hình dùng `List.copyOf` (copy thật), với list nội bộ dùng unmodifiable
   để tránh chi phí copy mỗi lần gọi.
2. "Nếu caller cần sửa thì sao?" → Phải gọi method nghiệp vụ (`addSkill`, `addMonster`),
   nơi kiểm tra giới hạn (ví dụ `Team.MAX_TEAM_SIZE = 6`).
3. "Vì sao `EnumSet.copyOf` thay vì trả thẳng keySet?" → `keySet()` là view sống; copy + unmodifiable
   cắt mọi đường ghi.

**Giới hạn:** `getSkills()` trả unmodifiable nhưng phần tử `Skill` vẫn mutable ở một số trường;
có thể chuyển `Skill` thành record/bất biến hoàn toàn.

---

### Câu 5 — Đa hình thay cho chuỗi `if-else`/`instanceof`?

**Trọng tâm:** dynamic dispatch, interface, loại bỏ rẽ nhánh kiểu.

**Trả lời ngắn:**
> "Engine không biết 'cách tính sát thương' cụ thể; nó gọi `DamageCalculator.calculateDamage(...)`.
> JVM tự chọn implementation lúc chạy. Cùng cách đó với capture, run, turn order, AI.
> Toàn bộ `src/main` chỉ có 4 `instanceof`, không có chuỗi `if-else` phân loại quái thú."

**Giải thích và bằng chứng**

1. **Dispatch qua interface:**
   - `DefaultBattleEngine` gọi `damageCalculator`, `turnOrderResolver`, `captureCalculator`,
     `runCalculator`, `actionValidator`, `itemResolver` — tất cả là interface.
   - `BattleAI.decideAction(snapshot)` — `AdaptiveBattleAI` chọn action, engine không cần biết
     đó là Wild hay Boss.
   - `ProgressionService` — `DefaultProgressionService` là implementation duy nhất hiện tại,
     nhưng use case chỉ phụ thuộc interface.

2. **`instanceof` chỉ còn 4 chỗ, đều có lý do:**
   - `AdaptiveBattleAI.java:122` — kiểm tra analyzer có hỗ trợ `recordPlayerAction` không.
   - `IconFactory.java:278,282` — nhánh dựng UI cho `ControlsBarText` / `Label`.
   - `LevelUpScreen.java:61` — dọn node `Label` khi refresh.

3. **`BattleAction` dùng enum `ActionType` + `switch`, không phải `instanceof`:**
   đây là trade-off có chủ đích. Tập hành động nhỏ, cố định (SKILL/SWITCH/ITEM/CATCH/ESCAPE),
   `switch` exhaustive dễ đọc hơn 5 subclass rỗng, và thuận lợi khi serialize/validate.
   Đây **không** phải chuỗi `if-else` dài hay `instanceof` — nó là dispatch trên enum.

**Mã minh họa**

```java
// DefaultBattleEngine.java:224 (ý tưởng) — engine chỉ làm việc với abstraction
public BattleResult resolveTurn(Battle battle, BattleAction playerAction, BattleAction enemyAction) {
    // ...
    // damageCalculator.calculateDamage(...)  ← dynamic dispatch
}
```

**Khái niệm:** Dynamic Polymorphism, Interface-based Programming, Liskov Substitution,
Replace Conditional with Polymorphism.

**Câu hỏi tiếp theo**

1. "Vì sao không tạo `SkillAction`, `SwitchAction`…?" → Số lượng nhỏ, ít mở rộng; enum + record
   giữ code gọn và dễ log/validate. Nếu thêm nhiều loại hành động có state riêng, sẽ tách.
2. "Đa hình có làm chậm không?" → Không đáng kể trong game theo lượt; JIT inline dispatch.
3. "Làm sao thêm hệ nguyên tố mới?" → Thêm vào `Type`, cập nhật bảng hiệu quả; không sửa engine.

**Giới hạn:** `TypeEffectivenessMatrix` có thể trở thành nguồn sự thật kép nếu vừa khai báo
trong enum vừa trong JSON; hiện đang kiểm soát bằng test dữ liệu (`GameBalanceDataTest`).

---

### Câu 6 — Đồng bộ thread nền và UI thread thế nào?

**Trọng tâm:** quy tắc single-thread của UI, `Platform.runLater`, tránh race/freeze.

**Trả lời ngắn (trung thực):**
> "MONSTERRA chạy logic trên **JavaFX Application Thread**, không có thread nền. Vòng game dùng
> `AnimationTimer` (`OverworldScreen.java:510`), nên mọi cập nhật UI và state đều tuần tự —
> không có race condition. Những việc cần chạy sau khi layout xong (focus, cuộn danh sách) được
> đẩy qua `Platform.runLater`. Đổi lại, I/O lưu game đang chạy trên FX thread; đây là điểm
> sẽ nâng cấp bằng `Task`/`ExecutorService` nếu save lớn hơn."

**Giải thích và bằng chứng**

1. **Vòng lặp game duy nhất:** `OverworldScreen.java:510` tạo `AnimationTimer`;
   `OverworldScreen.java:598` gọi `loop.stop()` khi rời screen — tránh loop mồ côi.
2. **`Platform.runLater` cho công việc UI phụ thuộc layout:**
   - `MainMenuController.java:76`, `:118`
   - `SceneNavigator.java:482`
   - `PixelBattleScreen.java:234`
   - `BattleScreen.java:739`, `:748`, `:807`, `:866`
   - `BagScreen.java:90`, `:343`
3. **Không có `Task`, `ExecutorService` trong luồng gameplay.** Từ khóa `synchronized` chỉ xuất hiện
   ở 4 method của `BattleRewardUseCase` (`:50, :92, :104, :172`) cho idempotency, không phải
   khóa đa luồng UI; `SceneNavigator.java:45` chỉ là comment mô tả preference.
4. **Tính idempotency thay cho khóa phức tạp:** `BattleRewardUseCase` dùng
   `Set<String> processedBattleIds` và method `synchronized`
   (`BattleRewardUseCase.java:38`, `:113`, `:146`, `:172`) để một battle không thưởng hai lần.
5. **Điểm nghẽn tiềm ẩn đã biết:** `saveGame` là JDBC call đồng bộ
   (`GameSessionUseCase.java:245`, `:279`, `:653-654`, `:806-811`). Với save nhỏ (< vài trăm KB)
   thời gian chấp nhận được; nếu dữ liệu lớn, cần đẩy sang background.

**Mã minh họa**

```java
// OverworldScreen.java:510
AnimationTimer loop = new AnimationTimer() {
    @Override
    public void handle(long now) { /* update + render tuần tự trên FX thread */ }
};
```

**Khái niệm:** JavaFX Application Thread, single-thread rule, `Platform.runLater`,
`AnimationTimer` vs `Timeline`, race condition, deadlock, responsive UI.

**Câu hỏi tiếp theo**

1. "Nếu save mất 2 giây thì sao?" → UI đứng 2 giây. Giải pháp: `Task<GameState>` +
   `ExecutorService`, callback `setOnSucceeded` cập nhật UI trên FX thread.
2. "Vì sao không dùng `synchronized` khắp nơi?" → Không cần khi chỉ một thread; khóa thừa
   làm chậm và tăng nguy cơ deadlock.
3. "`Platform.runLater` khác `AnimationTimer` thế nào?" → `runLater` xếp một việc vào queue;
   `AnimationTimer` chạy mỗi frame (~60 FPS) — dùng cho loop, không dùng cho one-shot.

**Giới hạn:** chưa có test stress/đa luồng; chưa có benchmark thời gian save.

---

### Câu 7 — Vì sao tách dữ liệu ra file cấu hình? Factory + Reflection?

**Trọng tâm:** data-driven design, khả năng cân bằng không cần biên dịch lại.

**Trả lời ngắn (trung thực):**
> "Dữ liệu tĩnh nằm trong JSON trên classpath: 70 loài, 27 kỹ năng, 6 khu vực, 3 Gym, 2 Boss.
> `JsonGameCatalog` đọc bằng Gson vào DTO rồi validate, sau đó trả domain object bất biến.
> Chúng em **không dùng reflection** — map thủ công để type-safe và fail-fast. Cái giá là thêm
> loại nội dung mới phải sửa loader, nhưng đổi cân bằng chỉ cần sửa JSON."

**Giải thích và bằng chứng**

1. **Vị trí dữ liệu:**
   - `src/main/resources/data/entity/species.json` — species + skills + starters.
   - `src/main/resources/data/map/areas.json` — encounter table, map metadata.
   - `src/main/resources/data/map/progression.json` — Gym, Boss, Region.
   - Hằng số đường dẫn: `JsonGameCatalog.java:44-46`.

2. **Luồng load:** `JsonGameCatalog.loadDefault()` → `loadFromResources(...)`
   (`JsonGameCatalog.java:78`, `:92-109`) → `readJson` (`:115-128`) → parse DTO → validate →
   dựng `Species`, `AreaDefinition`, `GymDefinition`, `BossDefinition`, `RegionDefinition`.

3. **Fail-fast, không im lặng:**
   - Thiếu resource → `GameException("Missing seed resource: ...")` (`:118`).
   - JSON rỗng → `GameException("Empty seed resource: ...")` (`:123`).
   - Không có skill → `GameException("Seed data must define at least one skill.")` (`:134`).

4. **Không reflection:** grep `Class.forName|getDeclaredConstructor|newInstance(` → 0 kết quả.
   Factory ở đây là **factory method tường minh**: `BattleAIFactory.adaptive()`,
   `BattleAIFactory.forDifficulty(...)` (`BattleAIFactory.java:22-31`), `MonsterFactory`,
   `MonsterFactory` copy skill (`MonsterFactory.java:39`).

5. **Hiệu quả cân bằng:** đổi `baseStats`, `encounterRate`, `requiredBadges` chỉ sửa JSON;
   `GameBalanceDataTest` kiểm tra tính nhất quán dữ liệu (7 test).

**Mã minh họa**

```java
// JsonGameCatalog.java:115-123 (rút gọn)
try (InputStream stream = JsonGameCatalog.class.getResourceAsStream(resourcePath)) {
    if (stream == null) throw new GameException("Missing seed resource: " + resourcePath);
    T parsed = gson.fromJson(reader, type);
    if (parsed == null) throw new GameException("Empty seed resource: " + resourcePath);
```

**Khái niệm:** Data-Driven Design, External Configuration, Factory Method,
Deserialization/DTO, Fail-Fast, Reflection trade-off.

**Câu hỏi tiếp theo**

1. "Vì sao không dùng reflection như gợi ý?" → Reflection đọc tên class từ file giúp mở rộng
   không cần biên dịch, nhưng mất type-safety, lỗi chỉ hiện lúc runtime, khó refactor và
   tăng thời gian khởi động. Với 70 loài nhưng chỉ vài loại thực thể, map thủ công rẻ hơn.
2. "Nếu designer muốn thêm loài mới?" → Thêm entry JSON + sprite; không sửa Java.
3. "Nếu JSON sai schema?" → Gson trả null/exception → `GameException` với đường dẫn resource.

**Giới hạn:** chưa có JSON Schema/validation file rời; validation nằm trong code.
Có thể thêm `species.schema.json` + test.

---

### Câu 8 — Abstract class vs interface; vì sao "composition over inheritance"?

**Trọng tâm:** so sánh mục đích, loose coupling, tránh bùng nổ subclass.

**Trả lời ngắn:**
> "MONSTERRA có **17 interface và 0 abstract class**. Interface dùng cho capability
> (`DamageCalculator`, `SavePort`, `BattleAI`), còn state dùng chung được đặt trong class
> cụ thể hoặc record. Chúng em ưu tiên composition: engine 'có' calculator thay vì 'là' một
> loại engine. Nhờ vậy không có cây kế thừa sâu, và mọi thứ thay được lúc khởi tạo."

**Giải thích và bằng chứng**

1. **Thống kê:** 17 interface (`BattleEngine`, `BattleAI`, `PatternAnalyzer`, `ActionEvaluator`,
   `DamageCalculator`, `CaptureCalculator`, `RunCalculator`, `TurnOrderResolver`,
   `BattleActionValidator`, `ItemResolver`, `ProgressionService`, `GameCatalog`,
   `SpeciesRegistry`, `SavePort`, `OverworldEvents`, …); 0 `abstract class`.

2. **Cây kế thừa nông:** các `extends` trong `src/main` chỉ là:
   - JavaFX base (`Main extends Application`, `BattlePlate extends Pane`,
     `LogicalBoard extends StackPane`, `NinePanel extends Region`, `PixelBar extends Pane`,
     `ControlsBarText extends TextFlow`, `PlayerHud extends Pane`).
   - Exception hierarchy: `GameException → BattleException → InvalidActionException`,
     `PersistenceException`, `ProgressionException` (độ sâu 2–3, hợp lý cho phân loại lỗi).
   Không có `Monster` subclass theo hệ; `Monster` + `Species` + `Type` mô tả bằng **dữ liệu**,
   không bằng kế thừa. Đây là composition/data-driven thay vì `FireMonster`, `WaterMonster`…

3. **Interface cho capability, record cho dữ liệu:**
   - `SkillEffect` là `record` có compact constructor validate (`SkillEffect.java`).
   - `BattleAction` là class bất biến với factory method (`createSkillAction`, …).

4. **Lợi ích thực tế:** thêm độ khó AI mới = thêm profile + evaluator, không tạo subclass engine;
   thay SQLite bằng storage khác = implement `SavePort`, không đụng use case.

**Mã minh họa**

```java
// OverworldEvents.java — capability interface, không state
public interface OverworldEvents {
    OverworldEvents NONE = new OverworldEvents() { };
    default void onWildEncounter(String encounterAreaId, int col, int row) { }
}
```

**Khái niệm:** Interface vs Abstract Class, Multiple Inheritance of Type,
Composition over Inheritance, Favor Object Composition, Data-Driven Modeling.

**Câu hỏi tiếp theo**

1. "Interface không có state thì đặt state ở đâu?" → Trong class cụ thể (`DefaultBattleEngine`
   giữ calculator; `Battle` giữ participant/state).
2. "Vì sao exception lại dùng inheritance?" → Để `catch (GameException)` bắt nhóm lỗi,
   `catch (BattleException)` bắt hẹp hơn — đúng mục đích phân cấp ngoại lệ.
3. "Có chỗ nào lạm dụng inheritance?" → Không; 7 class JavaFX là bắt buộc bởi framework.

**Giới hạn:** một số model (Monster, Trainer) là mutable class thay vì record vì cần cập nhật
trong battle; có thể tách `MonsterSnapshot` bất biến nếu muốn immutability triệt để.

---

### Câu 9 — Object Pooling / dispose() xử lý memory leak thế nào?

**Trọng tâm:** quản lý heap/native, GC pressure, vòng đời tài nguyên đồ họa/âm thanh.

**Trả lời ngắn (trung thực):**
> "MONSTERRA **không dùng object pool** vì game theo lượt, không sinh hàng nghìn projectile mỗi
> giây. Chúng em xử lý vòng đời tài nguyên theo cách khác: cache `Image` để không decode lại
> PNG, dùng **một** `MediaPlayer` tĩnh và stop trước khi thay bài, và dừng mọi `Timeline`/
> `AnimationTimer` khi rời màn hình. Đó là những nguồn leak thực tế của JavaFX."

**Giải thích và bằng chứng**

1. **Cache ảnh pixel:** `IconFactory.java:37` — `private static final Map<String, Image> CACHE`;
   `:43` — `CACHE.computeIfAbsent(...)`. Ảnh chỉ decode một lần, dùng lại cho mọi screen.
2. **Giữ pixel sắc nét:** `IconFactory.java:62`, `:71`, `:166`, `:196` — `setSmooth(false)`;
   `:33` ghi chú rõ `setSmooth(false) / setImageSmoothing(false)`.
3. **Âm thanh:** `BgmPlayer.java:10` — một `MediaPlayer` static; `:24-27` — stop player cũ trước
   khi tạo mới; `:28` — `INDEFINITE`; `:47-49` — stop khi tắt.
4. **Dừng animation đúng lúc:**
   - `OverworldScreen.java:598` — `loop.stop()`.
   - `TextCrawler.java:127`, `:143`, `:158-165` — stop typing/blink/hold.
   - `Sprites.java:124` — stop bob.
   - `PixelBar.java:109`, `MonsterInfoBox.java:80` — stop animation thanh HP.
   - `BattleScreen.java:1181-1185` — stop toàn bộ animation khi đóng battle.
5. **Không có `dispose()` cho ảnh:** JavaFX `Image` không có `dispose()`; cách đúng là bỏ tham chiếu
   và để GC thu hồi. Cache static là **có chủ đích** (tập ảnh hữu hạn theo nội dung game),
   nên không phải leak tích lũy.

**Mã minh họa**

```java
// IconFactory.java:37-48 (rút gọn)
private static final Map<String, Image> CACHE = new HashMap<>();
...
return CACHE.computeIfAbsent(resourcePath, path -> {
    ...
    return new Image(in);
});
```

**Khái niệm:** GC pressure, native memory (texture/audio), object pool, resource lifecycle,
`dispose()`, strong reference leak, cache có biên.

**Câu hỏi tiếp theo**

1. "Nếu có 10.000 hiệu ứng bay thì sao?" → Cần pool + giới hạn đồng thời; hiện game không có
   hiệu ứng dạng đó (theo lượt, animation ngắn).
2. "Cache ảnh có làm tràn RAM không?" → Tập ảnh bị chặn bởi số sprite trong
   `src/main/resources/media/image` (~710 resource); mỗi ảnh pixel nhỏ.
3. "Vì sao không gọi `System.gc()`?" → Không nên ép GC; quản lý tham chiếu đúng là đủ.

**Giới hạn:** cache không có eviction (LRU). Nếu thêm nội dung lớn (video, sprite sheet 4K),
cần LRU + theo dõi bộ nhớ.

---

### Câu 10 — Transaction/atomicity đảm bảo an toàn khi mất điện?

**Trọng tâm:** ACID, `commit`/`rollback`, atomic write, phục hồi dữ liệu.

**Trả lời ngắn:**
> "Lưu game dùng SQLite với `setAutoCommit(false)`, ghi một câu UPSERT, rồi `commit()`;
> nếu `SQLException` xảy ra thì `rollback()` và ném `PersistenceException`. Mỗi save có
> `schema_version`; load mà version khác sẽ từ chối thay vì parse sai. Nhờ transaction của SQLite,
> mất điện giữa chừng sẽ để lại trạng thái trước đó, không ghi nửa vời."

**Giải thích và bằng chứng**

1. **Transaction thật trong code** (`SqliteSaveAdapter.java:146-164`):

```java
try (Connection connection = openConnection()) {
    connection.setAutoCommit(false);
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
        ...
        statement.executeUpdate();
        connection.commit();
    } catch (SQLException ex) {
        connection.rollback();
        throw ex;
    }
} catch (SQLException ex) {
    throw new PersistenceException("Failed to save game to slot '" + resolvedSaveId + "'.", ex);
}
```

2. **UPSERT theo `save_id`** — `SqliteSaveAdapter.java:134-144`:
   `INSERT ... ON CONFLICT(save_id) DO UPDATE SET ...` → một slot luôn là một bản ghi,
   không sinh bản trùng.

3. **Schema version:** `CURRENT_SCHEMA_VERSION = 1` (`:52`); load kiểm tra
   `schemaVersion != CURRENT_SCHEMA_VERSION` → `PersistenceException` (`:179-182`);
   DTO cũng được validate trước khi dựng lại (`:395`).

4. **Đóng tài nguyên:** mọi `Connection`/`PreparedStatement`/`ResultSet` dùng try-with-resources
   (`:146`, `:172`, `:193`, `:224`, `:279`, `:303`).

5. **Đường lưu từ UI:** `GameSessionUseCase.saveCurrentGame()` (`:806-811`), autosave sau battle/
   item/level (`:653-654`, `:742-743`, `:759-760`), `continueGame()` đọc qua `SavePort`
   (`:286-288`).

6. **Đường dẫn DB:** mặc định `%USERPROFILE%\.monsterra\saves.sqlite`, override bằng
   `-Dmonsterra.save.path=...` (xem `README.md`).

**Mã minh họa — kiểm tra version**

```java
// SqliteSaveAdapter.java:179-182
int schemaVersion = resultSet.getInt("schema_version");
if (schemaVersion != CURRENT_SCHEMA_VERSION) {
    throw new PersistenceException("Unsupported save schema version: " + schemaVersion);
}
```

**Khái niệm:** ACID, Atomicity, transaction boundary, rollback, write-ahead/rollback journal,
schema migration, fail-fast, idempotent save.

**Câu hỏi tiếp theo**

1. "Khác gì so với ghi file `.tmp` + `ATOMIC_MOVE`?" → Cùng mục tiêu atomicity; SQLite đã cung cấp
   transaction + journal ở tầng engine, nên không cần tự viết atomic file. Đổi lại phụ thuộc
   thư viện JDBC/SQLite.
2. "Nếu mất điện đúng lúc `commit()`?" → SQLite journal đảm bảo hoặc commit trọn hoặc rollback;
   lần mở tiếp theo sẽ phục hồi.
3. "Vì sao lưu cả JSON trong cột `payload_json`?" → Linh hoạt schema nội dung, vẫn có cột
   `trainer_name`, `current_area_id` để hiển thị danh sách save mà không parse JSON.
4. "Có chống sửa file save không?" → Chưa. Hiện chỉ validate cấu trúc; chống gian lận cần
   checksum/HMAC — nằm ngoài phạm vi đồ án.

**Giới hạn:** chưa có backup nhiều phiên bản, chưa có migration tự động khi tăng schema version
(hiện từ chối save cũ). Đây là hướng nâng cấp ưu tiên trung bình.

---

## 4. Chỉ mục bằng chứng

| Luận điểm | Loại bằng chứng | Vị trí | Sẵn sàng |
|---|---|---|---|
| Domain không phụ thuộc UI | Grep 0 kết quả | `src/main/java/com/monsterra/domain/**` | ✅ |
| Application không phụ thuộc UI/Infra | Grep 0 kết quả | `src/main/java/com/monsterra/application/**` | ✅ |
| Composition root duy nhất | Code | `Main.java:47-74`, `:100-111` | ✅ |
| 17 interface, 0 abstract class | Đếm bằng grep | `src/main/java/**` | ✅ |
| Strategy injection | Code | `Main.java:103-111`, `DefaultBattleEngine` | ✅ |
| Null Object | Code | `OverworldEvents.java:11`; `SceneNavigator.java:77,157`; `OverworldScreen.java:102` | ✅ |
| Trình tự turn cố định | Code | `DefaultBattleEngine.java:224-891` | ✅ |
| Unmodifiable/defensive copy | Code | `Monster.java:209,281`; `Team.java:144`; `Trainer.java:72,117`; `BattleSessionContext.java:57` | ✅ |
| Clamp HP | Code | `Monster.java:184,188,338,352` | ✅ |
| Dynamic dispatch | Code | `DefaultBattleEngine` + interface calculator | ✅ |
| Chỉ 4 `instanceof` | Grep | `AdaptiveBattleAI.java:122`; `IconFactory.java:278,282`; `LevelUpScreen.java:61` | ✅ |
| Single-thread UI | Code | `OverworldScreen.java:510,598`; `Platform.runLater` (10 điểm) | ✅ |
| Idempotent reward | Code | `BattleRewardUseCase.java:38,113,146,172` | ✅ |
| Data-driven JSON | Code + data | `JsonGameCatalog.java:44-134`; `data/entity/species.json`; `data/map/*.json` | ✅ |
| Không reflection | Grep 0 kết quả | `src/main/java/**` | ✅ |
| Cache ảnh + setSmooth(false) | Code | `IconFactory.java:37,43,62,71,166,196` | ✅ |
| Single MediaPlayer | Code | `BgmPlayer.java:10,24-28,47-49` | ✅ |
| Transaction + rollback | Code | `SqliteSaveAdapter.java:146-164` | ✅ |
| Schema version | Code | `SqliteSaveAdapter.java:52,179-182,395` | ✅ |
| 207 test pass | Log chạy thật | `mvnw -B clean test` ngày 15/12/2026 | ✅ |
| Dữ liệu game | JSON | 70 species / 27 skills / 6 areas / 3 gyms / 2 bosses / 2 regions | ✅ |

---

## 5. Checklist trước khi bảo vệ

### Nội dung
- [x] Mỗi câu có câu trả lời trực tiếp trong 30 giây.
- [x] Mỗi câu có bằng chứng file:line.
- [x] Phân biệt rõ "đã làm" và "chưa làm" (pooling, reflection, background save, migration).
- [x] Có phần giới hạn/thay thế cho từng câu.

### Demo
- [x] Chạy được `.\mvnw.cmd javafx:run` (theo `README.md`).
- [x] Chạy được `.\mvnw.cmd clean test` — 207/207.
- [x] Có kịch bản 10 phút trong `docs/release/DEMO_CHECKLIST.md`.
- [x] Có phương án dự phòng: screenshot/slide nếu live demo lỗi.

### Trình bày
- [x] Slide và speaker notes đã có trong `docs/slide/`.
- [ ] Cả nhóm thuộc phần mình phụ trách (cần tập dượt — xem mục 8).
- [ ] Đã rehearsal ít nhất 2 lần bấm giờ.

---

## 6. Thuật ngữ

| Thuật ngữ | Định nghĩa trong dự án |
|---|---|
| Domain | Lớp chứa luật chơi thuần Java, không phụ thuộc JavaFX |
| Port | Interface ở `application/port` mà infra phải hiện thực (`SavePort`, `GameCatalog`) |
| Adapter | Hiện thực port ở infra (`SqliteSaveAdapter`, `JsonGameCatalog`) |
| Strategy | Interface cho một quy tắc có thể thay thế (`DamageCalculator`, `BattleAI`…) |
| Null Object | Đối tượng no-op thay cho `null` (`OverworldEvents.NONE`) |
| Composition root | Nơi duy nhất lắp ráp dependency (`Main.java`) |
| Snapshot | Ảnh chụp trạng thái battle/người chơi để AI hoặc lưu trữ đọc |
| Idempotent | Gọi lại nhiều lần vẫn cho cùng kết quả (reward theo `battleId`) |
| Schema version | Số phiên bản cấu trúc save, dùng để từ chối save không tương thích |
| Vertical slice | Một vòng chơi hoàn chỉnh xuyên suốt các lớp |
| Ascension | Cơ chế nâng cấp thay cho evolution tuyến tính |
| Tier | Độ hiếm loài, 5 mức: COMMON → MYTHICAL |
| STAB | Bonus khi kỹ năng cùng hệ với quái sử dụng |

---

## 7. Giới hạn đã biết và hướng phát triển

| Giới hạn hiện tại | Ảnh hưởng | Hướng cải thiện | Ưu tiên |
|---|---|---|---|
| Chưa có evolution theo dòng | Người chơi quen Pokémon có thể hụt hẫng | Bổ sung lineage + sprite; giữ Ascension như nhánh phụ | Cao |
| Nội dung hệ AIR chưa đầy đủ | Mất cân bằng hệ | Thêm skill/encounter cho AIR | Cao |
| Không có ArchUnit | Dễ vô tình import sai lớp về sau | Thêm test kiến trúc vào CI | Trung bình |
| Save chạy trên FX thread | Có thể khựng khi DB lớn | `Task` + `ExecutorService`, disable nút khi đang lưu | Trung bình |
| Không migration save cũ | Tăng schema version sẽ từ chối save cũ | Viết migration theo version | Trung bình |
| Không có combat simulator cân bằng | Balance dựa vào data contract | Thêm test mô phỏng hàng nghìn trận | Thấp |
| Cache ảnh không eviction | Rủi ro nếu thêm asset lớn | LRU cache có biên | Thấp |
| Alias item trùng có chủ đích | Dễ nhầm khi đọc dữ liệu | Ghi chú trong schema hoặc chuẩn hóa ID | Thấp |

---

## 8. Kịch bản demo 10 phút (tóm tắt)

| Phút | Nội dung | Bằng chứng cần chỉ |
|---|---|---|
| 0–1 | Giới thiệu MONSTERRA, mục tiêu, kiến trúc 4 lớp | Sơ đồ mục 2.3 |
| 1–2 | New Game, chọn Starter | `GameSessionUseCase.java:192-245` |
| 2–4 | Overworld 8-bit, encounter trong bụi cỏ | `OverworldScreen.java:510`; `OverworldEvents` |
| 4–6 | Battle 16-bit: chọn skill, damage, type effectiveness | `DefaultBattleEngine.java:224`; `StandardDamageCalculator` |
| 6–7 | Bắt quái / dùng item / trạng thái | `StandardCaptureCalculator`; `StatusEffectProcessor` |
| 7–8 | Level up / Ascension | `DefaultProgressionService`; `EvolutionScreen` |
| 8–9 | Save → thoát → Continue | `SqliteSaveAdapter.java:146-164`; `GameSessionUseCase.java:286-288` |
| 9–10 | Chạy test 207/207, mở code chứng minh tách lớp | Terminal + `mvnw clean test` |

**Dự phòng:** nếu live demo lỗi, chuyển sang slide + video/screenshot; test suite vẫn chạy được
độc lập và là bằng chứng mạnh nhất.

---

## 9. Kế hoạch tập dượt 7 ngày

| Ngày | Việc cần làm | Đầu ra |
|---|---|---|
| D-7 | Đọc lại tài liệu này + `ARCHITECTURE.md`; mỗi người chọn 2 câu | Ghi chú cá nhân |
| D-6 | Trả lời thử 10 câu, bấm giờ 30 giây/câu | Bản ghi âm/ghi chú |
| D-5 | Demo khô lần 1 (không khán giả), chạy `clean test` | Checklist demo đã tick |
| D-4 | Phản biện chéo trong nhóm, tập follow-up | Danh sách câu hỏi khó |
| D-3 | Sửa slide theo phản hồi; chốt người trình bày từng phần | Slide v2 |
| D-2 | Demo có khán giả giả lập, bấm giờ 10 phút | Biên bản lỗi |
| D-1 | Tổng duyệt, kiểm tra máy chiếu/Java 21/DB sạch, backup | Sẵn sàng bảo vệ |

**Mẹo trả lời khi bí:** quay về cấu trúc 4 lớp + nguyên tắc "domain không biết UI".
Nếu bị hỏi ngoài phạm vi, nói rõ "phần này chưa triển khai, hướng làm sẽ là…" — trung thực
được điểm cao hơn đoán.

---

## 10. Ghi chú cuối

- **Điểm mạnh nên nhấn:** tách lớp kiểm chứng được bằng grep + 207 test; Strategy ở mọi quy tắc;
  AI thích ứng; save transaction có schema version; UI pixel art dùng PNG sprite thật,
  `setSmooth(false)`.
- **Điểm yếu nên chủ động nêu:** không có background save; không có migration; không có
  object pool (không cần); không dùng reflection (trade-off có chủ đích); chưa có ArchUnit.
- **Không nói:** "8 tier" (đúng là 5); "dùng reflection để load class";
  "đa luồng" (hiện single-thread); không chèn thêm dòng chữ phụ dưới logo ngoài tên MONSTERRA.
- **Số liệu tin được:** 156 file main / 46 file test / 207 test pass / 70 loài / 27 skill /
  9 hệ / 5 tier / 6 starter / 6 area / 3 Gym / 2 Boss / 2 Region.
