# Game Loop

## 1. Core Loop (Moment-to-Moment Gameplay)
This is the fundamental cycle of actions the player repeats throughout the entire game, regardless of their progression stage.
    Explore the map -> Encounter & Battle monsters -> Capture monsters & Gather resources -> Explore further.

## 2. Meta Loop (Long-Term Progression)

### 2.1. Pre-Endgame Loop (Power Optimization & Story Completion)
• Primary Goal: Vertical Progression (stat growth and team optimization).
• Motivation: Overcoming power gates (Gym Leaders, Regional Bosses, and the Final Boss).
• Meta Loop: Spend Core Loop resources → Ascend monsters, upgrade stats, and optimize team → Defeat Gym/Regional Bosses → Unlock new regions with stronger monsters → Gather higher-tier resources.

### 2.2. Post-Endgame Loop (Rare Monster Collection & Bestiary Completion)
• Primary Goal: Horizontal Progression (collection expansion and mastery).
• Motivation: Conquering hidden challenges and achieving 100% completion of the Bestiary/Encyclopedia.
• Meta Loop: Spend excess Core Loop resources → Craft/buy specialized hunting gear (lures, high-rate capture devices, Shiny/variant boosters) → Hunt rare/legendary monsters in hidden zones → Fill the Bestiary & unlock exclusive rewards → Hunt remaining rare targets.

---

# Game Mechanics

## 1. Map Exploration

• Grid Movement & Speed: 4-directional tile-based movement with sprinting and an unlockable Vehicle for faster traversal.
• Terrain Gating: One-way ledges, water bodies, and breakable obstacles guide exploration and gate new regions until specific field abilities are unlocked.
• Fast Travel: Instant teleportation via the World Map to previously visited towns and checkpoints.

## 2. Monster Encounter

• Random Encounters: Wild monsters spawn randomly when walking through specific terrain tiles (e.g., tall grass, caves, water).
• Overworld Encounters: Visible roaming monsters on the map allow players to actively engage or avoid battles.
• Biome & Time Spawning: Monster spawn tables dynamically change based on geographical biomes and day/night cycles.

## 3. Combat System

• Turn-Based Combat: Alternating turns determined by the Speed stat, offering four core actions: Fight, Switch, Bag, and Flee.
• Elemental Type Matchup: Damage multipliers based on elemental strengths and weaknesses (e.g., Fire > Grass > Water).
• Status Effects: Debuffs (Sleep, Paralysis, Poison, Burn) that hinder enemy actions, deal damage over time, and boost capture odds.

## 4. Monster Capture

• Capture Rate Formula: Success probability is calculated from Remaining HP % + Active Status Effects + Capture Device Tier + Base Species Catch Rate.
• Party & Storage Management: Players carry up to 6 active monsters; excess captures are automatically sent to a storage system.

## 5. Resource Acquisition & Progression

• EXP & Ascension: EXP raises monster levels; Ascension at level-cap milestones expands the cap and improves stats.
• Currency & Loot: Victories and map exploration yield currency and items used to buy capture devices, healing supplies, and held gear.
• Bestiary / Encyclopedia: Automatically logs encountered and captured species, granting milestone rewards for completionists (core to Post-Endgame).

## 6. Gym & Boss Encounters

• Badge-Gated Boss Access: Players must defeat all Gyms within a map region to collect the complete set of Regional Badges before unlocking access to challenge the Regional Boss.
• Layered Power Gates: Gym Leaders act as specialized elemental type checks, while the Regional Boss serves as a comprehensive team check gating entry to the next map region.
• Unique Boss Rules: Gym and Boss monsters cannot be captured; Bosses feature curated multi-type teams (or boosted stats) and drop key progression rewards (field abilities, keys to new regions).

---

# Game Control

## 1. Control Philosophy
* **Hybrid Input Support:** Supports both pure keyboard play (retro style) and **Keyboard + Mouse** navigation for quick UI clicks, move selection, and map fast-travel.
* **Direct UI Shortcuts:** Dedicated single-key hotkeys grant instant access to Party, Bag, Bestiary, and Map screens without navigating nested pause menus.
* **Custom Keybinding:** All input keys can be fully remapped in the Settings menu.

## 2. PC Input Mapping Table
| Action | Primary Key | Secondary Key | Mouse Input | Overworld Function | Combat & UI Function |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Move / Navigate** | `W` `A` `S` `D` | `Arrow Keys` | *N/A* | 4-directional grid movement. | Navigate selection highlight across buttons. |
| **Confirm / Interact** | `Space` / `E` | `Enter` / `Z` | **Left Click** | Talk to NPCs, challenge Gyms/Bosses, loot items. | Select skills, throw capture devices, confirm choices. |
| **Cancel / Back** | `Esc` / `Q` | `Backspace` / `X` | **Right Click** | Close dialogue prompts or cancel interactions. | Return to the previous battle menu. |
| **Sprint / Fast-Forward** | `Left Shift` (Hold) | `C` (Toggle) | *N/A* | Increases movement speed by 1.5x. | Speeds up battle text and animations. |
| **Quick Mount / Item** | `F` | `1` – `4` | Scroll Wheel | Toggles Bicycle/Mount or registered field items. | *Disabled* |
| **Party Menu** | `P` | *N/A* | Click HUD Icon | View stats, skills, and manage the 6-monster squad. | Opens monster Switch screen in battle. |
| **Bag / Inventory** | `B` | *N/A* | Click HUD Icon | Manage resources and use healing items. | Quick-access capture devices and potions in battle. |
| **Bestiary** | `K` | *N/A* | Click HUD Icon | Check encountered/captured monster entries. | *Disabled* |
| **World Map** | `M` | *N/A* | Click HUD Icon | View region map, Gym progress, and click to Fast Travel. | *Disabled* |
| **System Menu** | `Esc` | `Tab` | Click Gear Icon | Opens Save, Settings, and Quit menu. | Closes active UI overlays. |

---

# Game progression
## 1. Progression Overview
The game's progression is divided into two distinct phases, transitioning from **Vertical Progression** (power scaling) to **Horizontal Progression** (collection mastery):

* **Phase 1: Pre-Endgame (Story & Map Conquest):** Players advance through sequential map regions. Collecting all Gym Badges within a region unlocks the **Regional Boss**, whose defeat grants access to the next map until the **Final Boss** is beaten.
* **Phase 2: Post-Endgame (Collection & 100% Mastery):** Defeating the Final Boss unlocks hidden zones, roaming Legendary monsters, and high-tier hunting tools to achieve 100% completion of the **Bestiary**.

## 2. Region & Power Gating Flow
Each map region acts as a self-contained chapter governed by a strict progression gate:
1. **Explore & Train:** Capture local species and level up through wild encounters and minor trainers.
2. **Clear Regional Gyms:** Defeat all Gyms within the current map. Each Gym tests a specific elemental matchup and rewards a **Regional Badge** plus a **Field Ability**.
3. **Challenge Regional Boss:** Access to the **Regional Boss** remains locked until **100% of the current map's Badges** are collected. Defeating the Regional Boss unlocks the route to the next map.

#### Sample Progression Pacing Table

| Stage | Region (Map) | Target Level Range | Unlock Requirement | Key Progression Rewards |
| :--- | :--- | :--- | :--- | :--- |
| **Chapter 1** | **Map 1: Starter Valley** (Forest & Plains) | Lv. 1 – 15 | Unlocked at start. | Beat 2 Gyms + Regional Boss 1 → Unlocks **Cut** ability & access to Map 2. |
| **Chapter 2** | **Map 2: Highlands** (Mountains & Caves) | Lv. 16 – 30 | Clear Map 1. | Beat 3 Gyms + Regional Boss 2 → Unlocks **Bicycle/Mount** & **Strength** ability. |
| **Chapter 3** | **Map 3: Archipelago** (Ocean & Swamps) | Lv. 31 – 45 | Clear Map 2. | Beat 3 Gyms + Regional Boss 3 → Unlocks **Surf** ability & **Fast Travel**. |
| **Chapter 4** | **Map 4: Volcanic Core** (Climax Zone) | Lv. 46 – 60 | Collect all 8 Badges across Maps 1–3. | Defeat **Final Boss** → Completes main story & unlocks Post-Endgame. |
| **Post-Endgame** | **All Maps + Secret Dungeons** | Lv. 60 – 100 | Defeat Final Boss. | Unlocks **Legendary Encounters**, Shiny hunting lures, and **100% Bestiary** rewards. |

### 3. Core Progression Vectors
* **Monster Scaling:** Stat growth via leveling and up to five **Ascensions** that expand the level cap and strengthen the Monster; Ascensions require chapter progress and materials.
* **Traversal Unlocks:** Gradual acquisition of field skills and mounts (Cut → Mount → Strength → Surf → Fast Travel), encouraging backtracking to uncover secret areas and rare spawns.
* **Economy & Item Tiering:** Higher-tier capture devices, healing items, and specialized hunting lures unlock progressively as the player earns more Regional Badges.

### 4.Team Cost Cap Progression (For `Game_Progression`)
* **Squad Constraint:** Players may carry up to **6 active monsters**, provided the **sum of their `Cost` values does not exceed the player's current `Max Team Cost`**.
* **Unlocking Capacity:** `Max Team Cost` starts low and increases permanently upon defeating **Gym Leaders** and **Regional Bosses**.

# Chapter 1: Unlock Gold System
# Chapter 2: Unlock Species Skill System Unlock **Type Stone System,
Each Species has its own Species Skill Pool containing all Species Skills available for that Species.

**A. Monster Drops**
- Defeating wild monsters has a chance to drop Species Skills belonging to their Species.
- Unlocked skills are permanently added to the corresponding Species Skill Pool.

**B. Skill Acquisition Shop**

Players can unlock Species Skills by spending:
- Corresponding Species Shards.
- Universal Shards.
- Gold.

**C. Universal Shard System**
- Universal Shards can be obtained by exchanging Species Shards at a predetermined conversion rate.
- Universal Shards provide an alternative method of acquiring Species Skills.
- They are particularly valuable for acquiring skills belonging to difficult-to-obtain Species, especially Mythical-tier monsters.
# Chapter 3: Unlock Species Shard System
# Chapter 4: Unlock Held Item System

# Capture system


Catching allows Players to capture Wild Monsters using Capture Balls during Wild Battles.

**Requirements:**

- Catching is only available during Wild Battles.
- The target must be a valid, undefeated Wild Enemy Monster.
- The Player must possess at least one Capture Ball.
- Each Capture Action consumes one Capture Ball.
- Catching consumes one voluntary Battle Action.
- A successful Capture immediately terminates the Battle.
- An unsuccessful Capture does not terminate the Battle.

#### Capture Probability System

Capture Probability is determined by three factors:

1. Target Monster's Tier Multiplier (TM).
2. Target Monster's Remaining HP.
3. Selected Capture Ball Multiplier (BM).

**A. Base Capture Rate**

The universal Base Capture Rate is:

$$
BCR = 60\%
$$

**B. Remaining HP Factor**

$$
HPF = 1 - 0.75 \times H
$$

Where:

- HPF: Remaining HP Factor.
- H: Target Monster's Remaining HP percentage, expressed as a decimal between 0 and 1.

$$
H = \frac{Current\ HP}{Max\ HP}
$$

| Remaining HP | HP Factor |
| :--- | :---: |
| 100% | 0.25 |
| 75% | 0.4375 |
| 50% | 0.625 |
| 25% | 0.8125 |
| 10% | 0.925 |
| 1% | 0.9925 |

**C. Capture Ball Multiplier**

| Capture Ball | BM | Description |
| :--- | :---: | :--- |
| Basic Ball | 1.0x | Standard Capture Ball |
| Great Ball | 1.5x | Improved Capture Performance |
| Ultra Ball | 2.0x | High Capture Performance |
| Master Ball | Guaranteed | Guarantees successful Capture |

**D. Capture Probability Formula**

$$
CP = \min\left(95\%,\max\left(1\%,
\frac{BCR}{TM}\times HPF\times BM
\right)\right)
$$

Where:

- CP: Final Capture Probability.
- BCR: Base Capture Rate (60%).
- TM: Target Monster's Tier Multiplier.
- HPF: Remaining HP Factor.
- BM: Selected Capture Ball Multiplier.

**Special Rules:**

- Master Ball bypasses the Capture Probability Formula and guarantees successful Capture.
- Other Capture Balls have a minimum Capture Probability of 1%.
- Other Capture Balls have a maximum Capture Probability of 95%.
- Higher-tier Monsters have lower Capture Probability.
- Lower target HP increases Capture Probability.

#### Capture Probability Examples

| Target Tier | Remaining HP | Basic Ball | Great Ball | Ultra Ball |
| :--- | :---: | :---: | :---: | :---: |
| Common | 100% | 15% | 22.5% | 30% |
| Common | 50% | 37.5% | 56.25% | 75% |
| Common | 10% | 55.5% | 83.25% | 95% |
| Elite | 50% | 31.25% | 46.88% | 62.5% |
| Epic | 50% | 25% | 37.5% | 50% |
| Legendary | 50% | 20.83% | 31.25% | 41.67% |
| Mythical | 50% | 18.75% | 28.13% | 37.5% |
| Mythical | 10% | 27.75% | 41.63% | 55.5% |

#### Capture Execution Sequence

When the Player performs a Capture Action:

1. Validate Battle Type.
2. Validate the target Wild Monster.
3. Validate Capture Ball availability.
4. Consume one Capture Ball.
5. Retrieve the target Monster's TM.
6. Calculate the target's Remaining HP Factor.
7. Retrieve the selected Capture Ball's BM.
8. Calculate Final Capture Probability.
9. Perform the Capture Check.
10. Determine the Capture Result.

**Capture Check:**

Generate a random floating-point number R in the range [0, 100).

- If R < CP, Capture succeeds.
- Otherwise, Capture fails.

#### Capture Results

**Successful Capture:**

- The Wild Monster becomes an Owned Monster.
- The captured Monster is added to the Player's Monster Storage or Collection.
- The captured Monster retains its designated Profile, Tier, Type, Species, and Level.
- Its permanent Stats are calculated according to its Level and Ascension Phase.
- Its HP is restored to 100% Max HP.
- The Battle terminates with the Capture Result.
- No Victory Rewards are distributed unless explicitly specified by another system.

**Failed Capture:**

- The consumed Capture Ball is not refunded.
- The Wild Monster remains in Battle.
- The Battle continues normally.
- The opposing side can execute its previously selected Action if that Action remains valid.
- The Player can attempt another Capture during a subsequent Turn if sufficient Capture Balls remain.
