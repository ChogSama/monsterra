# MONSTERRA — Release Notes

**Version:** 1.0-SNAPSHOT (release candidate)
**Task:** R01 — Stabilization, game balancing & release preparation
**Date:** 2026-12-14

---

## 1. Build status

| Check | Command | Result |
|---|---|---|
| Compile | `.\mvnw.cmd compile` | Pass |
| Full test suite | `.\mvnw.cmd test` | Pass (see §4) |
| Package | `.\mvnw.cmd package` | Pass |
| CI | `xvfb-run ./mvnw verify` (GitHub Actions, Java 21) | Required before merge |

The suite is expected to be green before any demo. JavaFX tests print headless/ toolkit warnings on
some machines; they do not affect the result.

## 2. Gameplay balance changes

### 2.1 Wild encounter rarity

Encounter tables weight rarity, so an entry with `"weight": 12` is roughly four times as common as
one with `"weight": 3`. The Highland tables had **Elite** species at `weight 12` next to
`weight 2-3` common encounters, which inverted the rarity curve: Elites were the *default*
encounter in the mid-game.

| Area | Level band | Elite share before | Elite share after |
|---|---|---|---|
| Verdant Trail | 2–4 | 0 % | 0 % |
| Whispering Woods & Cavern | 4–6 | 0 % | 0 % |
| Highland Pass | 7–10 | 54.8 % | 27.6 % |
| Highland Peak | 9–12 | 75.2 % | 27.6 % |
| Skyfall Summit (post-game) | 12–16 | 71.4 % | 44.4 % |

Rules now enforced by data:

- A single Elite entry never exceeds `weight 4` (common staples stay at `10–12`).
- Elite weight share stays at or below **30 %** in story areas and **50 %** in the post-game zone.
- Highland Peak gained common encounters (Sootlamb, Sparkfly, Terratort, Umbralynx) so the table is
  no longer almost entirely Elites.

### 2.2 Curated challenge curve

The difficulty curve had a spike and then dropped off:

| Challenge | Before | After |
|---|---|---|
| Verdant Gym — Fern | 3 Monsters, Lv. 6–8 | unchanged |
| Whisper Gym — Nyx | **6 Monsters, Lv. 9–11** (incl. Elite Cragtortoise) | 4 Monsters, Lv. 8–10 |
| Valley Warden (region Boss) | **2 Monsters, Lv. 12** | 4 Monsters, Lv. 10–11 |
| Highland Gym — Garrick | **2 Monsters, Lv. 12–13** | 4 Monsters, Lv. 12–13 |
| Skyfall Tyrant (final Boss) | 3 Monsters, Lv. 15–16 | 6 Monsters, Lv. 15–16 |

Why it matters:

- The second Gym was the hardest fight in the game while the third was the easiest, so the stamina
  and level curve read backwards.
- The Valley Warden sat at **Lv. 12** while the only areas unlocked before it cap at **Lv. 6**, and
  beating it is what unlocks the Lv. 7–10 Highland region. That forced a long grind against low-level
  wilds before the story could continue. It now sits at Lv. 10–11, one step above the Whisper Gym.
- The final Boss now fields a full six-Monster team, matching its role as the last gate.

### 2.3 Collection completeness

- `sp_gillup` (Water) and `sp_thornex` (Grass) existed in `species.json` but appeared in no
  encounter table, Gym, Boss, or starter list, leaving two permanent holes in the collection.
  Both are now valid catches on the Verdant Trail.
- All **70 species** in the catalog are now obtainable.

## 3. Stabilization work

- Added `GameBalanceDataTest`, a data-contract suite that fails the build when:
  - an encounter table repeats a species, references an unknown species, or gives an Elite more
    than `weight 4`;
  - Elite share exceeds the area ceiling;
  - any species becomes unobtainable;
  - a Gym/Boss team shrinks or drops in level along the story order, uses fewer than 3 or more than
    6 Monsters, repeats a species, or spreads more than 4 levels internally;
  - a Gym's required level is unreachable or lags its leader's team;
  - a Region/Gym/Boss/area/badge reference does not resolve, or an area belongs to 0 or 2 regions;
  - base-stat totals drift from the tier envelope (COMMON 300, ELITE 360, EPIC 420,
    LEGENDARY 480, MYTHICAL 510).
- Renamed `DefaultProgressionServiceEvolutionTest.java` to
  `DefaultProgressionServiceAscensionTest.java` so the file name matches the class it contains
  (Surefire/reporting and IDE navigation were misleading).
- The guards were validated against the pre-fix data: three of the new tests fail on the old
  encounter tables and challenge teams, and pass on the shipped data.

## 4. Test summary

| Suite | Tests |
|---|---|
| Pre-existing suite | 200 |
| `GameBalanceDataTest` (new) | 7 |
| **Total** | **207** |

## 5. Known limitations (not release blockers)

1. **No evolution lineages.** `Species` has no evolution-target field and `species.json` ships no
   evolution links; progression currently covers Ascension phases. The README lists evolution as a
   core feature — treat it as Ascension until lineage data lands.
2. **AIR type is content-incomplete.** It has one skill and no species, so it only appears as a
   skill type.
3. **Duplicate item IDs are intentional.** `battle_potion`/`potion`, `potion_super`/`super_potion`,
   and `capture_orb`/`pokeball` are combat aliases; the shop hides the aliases through
   `ItemCatalog.ALIASES`. Merging them would break existing saves.
4. **Bosses are gated by badges only.** Gyms also check the player's highest level; Bosses do not.
   Balance currently relies on the badge chain.
5. **Balance is guarded by data contracts, not by a combat simulator.** The tests prove the curve is
   ordered and the rarity rules hold; they do not play the fights.

## 6. How to verify

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd javafx:run
```

Saves live in `%USERPROFILE%\.monsterra\saves.sqlite` (macOS/Linux: `~/.monsterra/saves.sqlite`).
New-game data is written per slot, so use a fresh slot when demoing balance changes.
