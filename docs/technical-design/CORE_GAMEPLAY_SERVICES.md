# CORE GAMEPLAY SERVICES — Implementation Notes

Task: **Implement core gameplay services and business logic** (C02, C03, C04, plus the
Battle → Progression reward boundary).

## 1. Scope

The Battle Engine, Monster domain models, and service contracts already exist on `main`. This
change adds the missing business logic that connects them:

| Area | Class | Responsibility |
|---|---|---|
| Progression | `DefaultProgressionService` | EXP curve, consecutive level ups, stat growth, evolution |
| Species data | `SpeciesRegistry`, `InMemorySpeciesRegistry` | Validated lookup of evolution targets |
| Team / Collection | `CollectionService` | Ownership, Active Team limits, storage routing, release |
| Battle rewards | `BattleRewardService`, `RewardResult` | Victory EXP/money, participant eligibility, idempotency |

No JavaFX, database, or persistence types are referenced by these services.

## 2. EXP curve

The curve follows `docs/game-design/gameplay/monster.md` with a Tier Multiplier of 1.0:

| Level | EXP to next level |
|---|---|
| 1 | 100 |
| 2–19 | `75 + 50 × (L − 1)` |
| 20–39 | `525 + 50 × (L − 20)` |
| 40–59 | `1050 + 100 × (L − 40)` |
| 60–79 | `2550 + 100 × (L − 60)` |
| 80–99 | `4550 + 100 × (L − 80)` |
| 100 | — (max level) |

Totals match the design table: 10,000 EXP to level 20, 30,000 to level 40, and 250,000 to
level 100. EXP overflow is carried forward and multiple level ups are processed in order.

## 3. Stat growth

Derived stats are recalculated from the Species base stats for the new level:

```text
Stat(L) = floor(Base × (1 + 0.05 × (L − 1)))
```

This keeps the final stats independent of how many level-ups were applied at once. Missing HP is
preserved when max HP grows; a fainted Monster is not revived by leveling up.

## 4. Evolution

`DefaultProgressionService.evolve` mutates the existing `Monster` instance instead of creating a
second one, so ownership and identity are preserved. It requires:

1. The current Species to declare an evolution level and target.
2. The Monster to be at or above that level.
3. The target Species to exist in the `SpeciesRegistry` and differ from the current Species.

Level, EXP, nickname, skills, and persistent status are retained. Current HP is preserved and
clamped to the new maximum. Failures return `EvolutionResult.failure(...)` without mutating the
Monster.

## 5. Team and Collection rules

- The Collection owns every Monster; the Active Team is a subset of at most six.
- A captured Monster joins the Team when a slot is free, otherwise it is stored.
- The last Team member cannot be moved to storage.
- Releasing a Monster is rejected when it is the Trainer's only Monster; the Team is refilled from
  the Collection if it would otherwise become empty.

## 6. Battle reward rules

- Rewards are granted only for a finished `PLAYER_WIN`.
- Participants are derived from Battle events plus the final active Monster.
- EXP is split evenly; the remainder goes to the first participant.
- Money is granted for Trainer, Gym, and Boss battles, but not Wild battles.
- Processing is idempotent per Battle ID, satisfying the "no duplicate rewards" contract.

Reward multipliers:

| Battle type | EXP multiplier | Money multiplier |
|---|---:|---:|
| Wild | 1.0 | 0.0 |
| Trainer | 1.5 | 1.0 |
| Gym | 2.0 | 2.5 |
| Boss | 3.0 | 5.0 |

Base values are `10` EXP and `20` money per enemy level, exposed as constants for balancing.

## 7. Tests

Added under `src/test/java/com/monsterra/service/`:

- `DefaultProgressionServiceTest`
- `DefaultProgressionServiceEvolutionTest`
- `CollectionServiceTest`
- `BattleRewardServiceTest`
- `InMemorySpeciesRegistryTest`

`./mvnw test` passes (88 tests).
