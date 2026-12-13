# MONSTERRA — Demo Checklist (R03)

A 10-minute script for the final project demo. Run it end-to-end once before the defense, then
again immediately before presenting on a clean save.

---

## 1. Pre-demo setup

| Step | Command / action | Expected |
|---|---|---|
| 1 | `java -version` | JDK 21 |
| 2 | `.\mvnw.cmd clean test` | BUILD SUCCESS, 207 tests, 0 failures |
| 3 | Delete `%USERPROFILE%\.monsterra\saves.sqlite` (or use `-Dmonsterra.save.path=<temp file>`) | Fresh slot list |
| 4 | `.\mvnw.cmd javafx:run` | Window titled **MONSTERRA**, 1080×680 |
| 5 | Resize the window once | Layout reflows, no clipped panels |

Keep a terminal open on `.\mvnw.cmd test` in case a live build is requested.

## 2. Demo flow

### Step 1 — Main menu and new game
- Open the main menu. Point out theme, music, and the save-slot screen.
- Choose an empty slot → **New Game** → enter a trainer name → confirm.
- The professor dialogue plays; open the starter picker (**CHỌN QUÁI THÚ ĐẦU TIÊN CỦA BẠN**).
- Pick **Lototter** (Water). The starter replaces the placeholder and appears in the party.
- **Say:** "The UI is JavaFX only; every sprite is a PNG in `src/main/resources/media/image/` and
  the three layers never call domain services directly."

### Step 2 — Overworld and wild encounter
- Walk (WASD) into the tall grass on the Verdant Trail.
- Trigger a wild encounter.
- **Say:** "Encounters roll from `areas.json`: per-species weights, area level band, encounter
  rate. Elites are capped at weight 4, so the mid-game tables stay common-heavy."

### Step 3 — Battle basics
- Fight with a basic attack, then a signature skill.
- Show the type effectiveness message on a super-effective hit.
- Use a **Potion** from the Bag (heals 20 HP) and confirm the item count drops.
- Win the battle → EXP bar fills, level-up card appears, rewards (EXP, money, candy) are applied.
- **Say:** "Damage, capture, run, turn order, and status effects are separate calculators behind
  interfaces, all unit-tested without JavaFX."

### Step 4 — Capture
- Find another wild monster, weaken it to low HP, then throw a ball.
- Confirm the catch: the monster is added to the collection and the ball count drops.
- **Say:** "Capture chance = base rate × HP factor × status factor × ball factor, clamped and
  guaranteed for the Master Orb."

### Step 5 — Menu screens
- Open the pause menu: **Team**, **Collection/Dex**, **Bag**, **Shop** (talk to the shopkeeper NPC).
- Buy a potion, sell one item, and confirm money and stack limits behave.
- **Say:** "Duplicate item IDs such as `battle_potion`/`potion` are combat aliases; the shop hides
  the alias so the list has no duplicates."

### Step 6 — Gym 1 and Gym 2
- Open the location/Gym list and challenge **Verdant Gym — Fern** (3 Monsters, Lv. 6–8).
- Win → badge earned, story step advances.
- Challenge **Whisper Gym — Nyx** (4 Monsters, Lv. 8–10).
- Win → second badge.
- **Say:** "Gym teams ramp 3 → 4 Monsters with Lv. 8–10; the data tests fail the build if a later
  Gym shrinks or drops in level."

### Step 7 — Region Boss and region unlock
- Challenge the **Valley Warden** (4 Monsters, Lv. 10–11).
- Win → Highland Reach unlocks, Highland Pass becomes reachable.
- Travel to Highland Pass and trigger an encounter.
- **Say:** "Boss victory unlocks the next region; Elite share there is 27.6 % instead of the old
  54.8 %."

### Step 8 — Save / load
- Save to the slot, return to the main menu, **Continue**.
- Confirm trainer name, team, badges, inventory, money, and current area are restored.

### Step 9 — Failure paths (optional but persuasive)
- Enter a Gym under its required level → the block reason names the required level.
- Try to run from a Boss battle → refused with a message.
- Let a battle end in defeat → defeat flow runs, no save corruption.

## 3. What to say when asked about balance

- Encounter rarity is a weighted table; Elites are capped at weight 4 and by share per area
  (30 % story, 50 % post-game).
- The curated challenge chain (Gym 1 → Gym 2 → Valley Warden → Gym 3 → Skyfall Tyrant) is asserted
  to grow in team size and level, never shrink.
- Every one of the 70 species is obtainable (starters, wild tables, or curated teams).
- The shipped seed data is validated by `GameBalanceDataTest`; the same tests fail on the pre-fix
  data, which is the evidence that the fix is real and guarded.

## 4. Fallback plan

| Risk | Fallback |
|---|---|
| Projector/window scaling issues | Resize to 1280×720 before the demo; layout is responsive and tested |
| A live encounter refuses to trigger | Keep walking in grass; encounter rate is 75–85 % per step attempt |
| Save slot already used from rehearsal | Delete `saves.sqlite` or start from an empty slot |
| Build runs during the demo | `.\mvnw.cmd test` — suite is ~40 s locally |
| Demo machine has no audio | Game runs normally; mention the bundled BGM track |
