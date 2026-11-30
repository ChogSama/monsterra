# MONSTER DESIGN DOCUMENT

---

## 1. Monster Template

### 1.1 Basic Profile and Classification
* `Name`: Unique monster name (e.g., *Ignisdrake*, *Aquawyrm*).

* `Tier`: Tier Classification (`Common`, `Elite`, `Epic`, `Legendary`, `Mythical`).

* `Type`: Type Classification (`Normal`, `Fire`, `Water`, `Grass`, `Light`, `Dark`).

* `Species`: Species Classification (e.g., `Dragon`, `Phoenix`, `Turtle`, `Wolf`, `Eagle`, `Hawk`, `Rhino`, `Bear`, `Snake`, `Mushroom`, `Cactus`, `Butterfly`, `Bat`, etc.).

* `Habitat`: Designated map region and biome where the monster spawns.

* `Description`: Ecological lore, behavior, and visual traits displayed in the Bestiary.

### 1.2 Progression Profile
* `Level`: Current level

* `Ascension`:
  * *Ascension Phase:* Current ascension phase
  * *Ascension Requirements:* Requirements for ascension
  * *Ascension Cost:* Materials consumed for ascension
  * *Ascension Benefits:* Permanent upgrades granted after ascending

### 1.3 Battle Profile
* `Stats`: Six foundational attributes:
  * **Core Stats:** `HP` (Hit Points), `ATK` (Attack), `DEF` (Defense), `SPD` (Speed)
  * **Critical Stats:** `CR` (Crit Rate `%`), `CD` (Crit Damage `%`).

* `Skills`: Three active skills
    1. **Basic Attack:** Standard attack
    2. **Signature Skill:** Signature active ability unique to that specific monster
    3. **Species Skill:** allows the player to **select and equip the skill in `Species Skill Pool`**.
* `Held Item`: Placeholder

---

## 2. Monster System (Rules & Formulas)

### 2.1 Basic Profile and Classification Rules
* `Name rule`: Each monster have unique name

* `Tier rules`:
  * Each  monster belongs to exactly one of the following five tiers: `Common`, `Elite`, `Epic`, `Legendary`, `Mythical`.
  * A monster's tier dictates its Team Cost and Total Base Core Stats
  * For wild/enemy monsters, the tier also determines their Encounter Rate, Base Catch Rate, Gold reward, as well as the drop rate and quantity of EXP Candies and Ascension Materials upon victory.
  * Tier Multiplier (TM):

| Tier | Tier Multiplier (`TM`)|
| :--- | :---: |
| **Common**  | **1.0x** |
| **Elite**  | **1.2x** |
| **Epic**  | **1.5x** |
| **Legendary** | **1.8x** |
| **Mythical**  | **2.0x** |

* `Type rules`: Every monster belongs to **exactly one type** out of the 6 types (`Normal`, `Fire`, `Water`, `Grass`, `Light`, `Dark`).
  * Each  monster belongs to exactly one of the following six types: `Normal`, `Fire`, `Water`, `Grass`, `Light`, `Dark`.
  * A monster's type dictates the types of its Basic Attack, Special Skill, and Ultimate Skill
  * For wild/enemy monsters, their type also determines which Type Stone is dropped upon victory.

* `Species rules`:
  * Each  monster belongs to exactly one species.
  * A monster's species determines its learnable Species Skill.
  * For wild/enemy monsters, their Species also determines which Species Shard is dropped upon victory.

* `Habitat rule`: Placeholder

### 2.2 Progression Rules

* `Level Rules`:
  * Monsters start at Level 1 and have a max level cap of 100.
  * A monster's level cap expands according to its Ascension Phase.
  * Players feed EXP Candies to their monsters to grant EXP and increase their Level. Reaching the required EXP threshold advances the monster to the next level, increasing its Core Stats
  * Experience Required for Next Level Formula:
    $$\text{EXP}_{\text{next}}(L) = \begin{cases}
    100 \times TM & \text{if } L = 1 \\
    \left[ 75 + 50 \times (L - 1) \right] \times TM & \text{if } 2 \le L \le 19 \\
    \left[ 525 + 50 \times (L - 20) \right] \times TM & \text{if } 20 \le L \le 39 \\
    \left[ 1,050 + 100 \times (L - 40) \right] \times TM & \text{if } 40 \le L \le 59 \\
    \left[ 2,550 + 100 \times (L - 60) \right] \times TM & \text{if } 60 \le L \le 79 \\
    \left[ 4,550 + 100 \times (L - 80) \right] \times TM & \text{if } 80 \le L \le 99
    \end{cases}$$

    **Where:**
      * $L$: Current monster's level
      * $TM$: Monster's Tier Multiplier
  * Total EXP Candies required for each tier (1 EXP Candy = 1,000 EXP)

| Tier | Tier Multiplier (`TM`) | A0 *(Lv. 1–20)* | A1 *(Lv. 20–40)* | A2 *(Lv. 40–60)* | A3 *(Lv. 60–80)* | A4 *(Lv. 80–100)* | **Total Candies** *(Lv. 1–100)* |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Common**  | `1.0x` | 10 | 20 | 40 | 70 | 110 | **250** |
| **Elite**| `1.2x` | 12 | 24 | 48 | 84 | 132 | **300** |
| **Epic** | `1.5x` | 15 | 30 | 60 | 105 | 165 | **375** |
| **Legendary** | `1.8x` | 18 | 36 | 72 | 126 | 198 | **450** |
| **Mythical** | `2.0x` | 20 | 40 | 80 | 140 | 220 | **500** |

* `Ascension Rules`:
  * A monster progresses through 6 Ascension Phases (A0 - A5) by undergoing up to 5 Ascensions.

| Ascension Phase | UI Display | Level Range | Ascension Requirement | Ascension Cost | Ascension Benefits|
| :--- | :---: | :---: | :--- | :--- | :--- |
| **Phase 0** *(A0)* | ☆☆☆☆☆ | Lv. 1 – 20 | *None* | *None* | • **Level Cap:** **20**<br>• Unlock **Talent** & **Basic Attack** & **Signature Skill**|
| **Phase 1** *(A1)* | ★☆☆☆☆ | Lv. 20 – 40 | • Reach **Lv. 20**<br>• Complete Chapter 1 | • Type Stone x5<br>• Gold x1000| • **Level Cap:** 20 → **40**<br>• Increase **Core Stats** <br>• Unlock **Species Skill**|
| **Phase 2** *(A2)* | ★★☆☆☆ | Lv. 40 – 60 | • Reach **Lv. 40**<br>• Complete Chapter 2| • Type Stone x15<br>• Species Shard/Universal Shard x5 <br>• Gold x5000| • **Level Cap:** 40 → **60**<br>• Increase **Core Stats**|
| **Phase 3** *(A3)* | ★★★☆☆ | Lv. 60 – 80 | • Reach **Lv. 60**<br>• Complete Chapter 3| • Type Stone x30<br>• Species Shard/Universal Shard x15 <br>• Gold x15000 | • **Level Cap:** 60 → **80**<br>• Increase **All Stats** <br>• Unlock **Held Item Slot**|
| **Phase 4** *(A4)* | ★★★★☆ | Lv. 80 – 100 | • Reach **Lv. 80**<br>• Complete Chapter 4| • Type Stone x50<br>• Species Shard/Universal Shard x25 <br>• Gold x30000 | • **Level Cap:** 80 → **100**<br>• Greatly Increase **All Stats**|
| **Phase 5** *(A5)* | ★★★★★ | Lv. 100 | • Reach **Lv. 100** *(Auto-triggered)* | *None*| • Significantly Increase **All Stats**<br>• Unlock **Max-Ascension Aura** |

### 2.3 Battle profile
#### 2.3.1 Stats Rules
##### 2.3.1.1 Stat Categories
* **Core Stats (`HP` (Hit Points), `ATK` (Attack), `DEF` (Defense), `SPD` (Speed)):** Determined by the monster's **Species** base, **Level** and **Ascension Phase**.
* **Critical Stats (`CR` (Crit Rate `%`), `CD` (Crit Damage `%`)):** All monsters start with a universal fixed base of **5% Crit Rate (`CR`)** and **150% Crit Damage (`CD`)**. Critical stats do not scale with Level; they increase exclusively through **Ascension Phases**  from A3 to A5.

##### 2.3.1.2 Core stat formula
$$\text{Stat}(L, A) = \left\lfloor \text{Base} \times S \times \left[1 + 0.05 \times (L - 1)\right] \times (1 + 0.20 \times A) \right\rfloor$$

**Where:**
* $\text{Base}$: The monster's specific base core stat.
* $S$: **Stat Scale Factor** — fixed at **5.0** for `HP`, and **1.0** for `ATK`, `DEF`, and `SPD`.
* $L$: Current monster's **Level** (1 - 100).
* $A$: Current **Ascension Phase** (0 - 5).

##### 2.3.1.3 Total Base Core Stats
* Monsters of the same tier have equal Total Base Core Stats:

    $$\text{Total Base Core Stats} = \text{Base HP} + \text{Base ATK} + \text{Base DEF} + \text{Base SPD} = 300 \times \text{TM}$$

**Where:** $\text{TM}$: Monster **Tier Multiplier**

| Tier | Tier Multiplier (`TM`) | **Total Base Core Stats** |
| :--- | :---: | :---: |
| **Common**| `1.0x` | **300** |
| **Elite**| `1.2x` | **360** |
| **Epic**| `1.5x` | **450** |
| **Legendary**| `1.8x` | **540** |
| **Mythical**| `2.0x` | **600** |


##### 2.3.1.4 Critical Stat formulas
$$\text{CR}(A) = 5\% + 2.5\% \times k(k + 1) $$
$$\text{CD}(A) = 150\% + 5\% \times k(k + 1) $$

$$ k = \max(0, A - 2)$$

**Where**: $A$: Current **Ascension Phase** (0 - 5).

| Ascension Phase | Crit Rate (`CR`) | Crit Damage (`CD`) |
| :--- | :---: | :---: |
| **Phase 0 – 2** *(A0 – A2)* | 5% | 150% |
| **Phase 3** *(A3)* | 10% | 160% |
| **Phase 4** *(A4)* | 20% | 180% |
| **Phase 5** *(A5)* | **35%** | **210%** |

#### 2.3.2 Skill Rules

Signature Skill của normal thường có dmg multiplier cao hơn/ self buff mạnh hơn
* **Species Skill :**
  đc chọn trong **Species Skill Pool**, nếu gây sát thương và dùng quái Normal thì + 20% hệ số sát thương
  * Mở khóa 1 Species Skill trong **Species Skill Pool** bằng 2 cách : đánh quái rớt / dùng species shard/Universal Shard + gold để mua, Universal Shard kiếm = cách đổi species shard theo tỉ lệ nhất định, chủ yếu dùng đổi Species Skill của mất con tier 5
  * Out of combat, players can freely assign **any unlocked Active Skill from other monsters of the same `Species`** into the 4th slot (**Species Skill**).
  * Inherited skills retain their original elemental type and Cooldown duration.
### Cooldown
- -1 mỗi khi end turn
- k trên sẫn vẫn trừ
- Reset sau trận đấu
- turn đầu luôn hồi chiêu luôn

##### 2.3.2.1 Skill Template
Every skill must follow the standardized Skill Template
* `Name`: Skill name
* `Slot`: `Basic attack`/ `Signature Skill`/ `Species Skill`
* `Skill Category`: `Attack`/ `Support`
* `Skill Type`: `Normal`, `Fire`, `Water`, `Grass`, `Light`, `Dark`
* `Accuracy`:  The hit rate of the skill (80% – 100%).
* `DMG multiplier`: The damage scaling percentage based on the monster's ATK stat
* `Cooldown` : The number of turns the user must wait before using the skill again
* `Effects List`: A skill can contain zero or multiple effects. Each effect consists of
  * `Effect Category`: The action group of the effect (e.g., Stat Buff, Stat Debuff, Status Condition, Heal).
  * `Effect Modifier`: The specific stat or status affected (e.g., ATK, DEF, SPD, HP, Burn, Stun)
  * `Target`: The recipient of the effect (`Self`/ `Enemy`)
  * `Chance`: The probability of the Effect triggering after passing/bypassing the Accuracy Check.
  * `Value`: The magnitude of the effect (e.g., heal amount, stat percentage change, damage-over-time value).
  * `Duration`: A number determines how many turns the effect remains active.
* `Description`

##### 2.3.2.2 Skill Slot Rules

Each monster has exactly 3 Active Skill slots. Each slot has its own characteristics, assignment rules and unlock conditions.

| Skill Slot | Skill Category | Skill Type | Unlock Condition | Cooldown |
| :--- | :---: | :---: | :---: | :---: |
| **Basic Attack (BA)** | Attack | Monster's Type | A0 | 0 |
| **Signature Skill (SS)** | Attack / Support | Monster's Type | A0 | 2–3 Turns |
| **Species Skill (SpS)** | Attack / Support | Normal | A1 | 2–3 Turns |

**A. Basic Attack (BA)**
- Every monster has exactly one Basic Attack, which is unlocked at Ascension A0. .
- Basic Attack always belongs to the Attack Category.
- Basic Attack always has the same Type as its owner.
- Basic Attack only deals direct damage and cannot apply additional Effects.
- Basic Attack cannot miss.
- Basic Attack has a fixed DMG Multiplier determined by the monster's Type.
- Basic Attack has no Cooldown and can be used freely on any turn.

**B. Signature Skill (SS)**
- Every monster has exactly one unique Signature Skill, which is unlocked at Ascension A0.
- Signature Skill represents the monster's individual combat identity and tactical specialization.
- Signature Skill can belong to either Attack or Support.
- Signature Skill always has the same Type as its owner.
- Signature Skill has a Cooldown of 2–3 turns.

**C. Species Skill (SpS)**
- Species Skill is an interchangeable skill slot unlocked at Ascension A1.
- Each Species has its own Species Skill Pool.
- Players can equip one unlocked Species Skill at a time.
- Species Skill can belong to either Attack or Support.
- All Species Skills always have Type = Normal.
- Species Skill has a Cooldown of 2–3 turns.
- A monster can only equip Species Skills belonging to its own Species.
- Species Skill can only be changed outside combat.

##### 2.3.2.3 Skill Category Rules

Every skill belongs to exactly one of the following two Categories:

| Skill Category | Description | Deal Direct Damage | Applicable Skill Slots |
| :--- | :--- | :---: | :--- |
| **Attack** | Deals direct damage to the enemy. May include additional Effects| Yes | Basic Attack, Signature Skill, Species Skill |
| **Support** | Focuses on effects without dealing direct damage. | No | Signature Skill, Species Skill |

**A. Attack**
- Attack skills must deal direct damage.
- Attack skills may contain zero or multiple additional effects.
- Attack skills can miss.
- Basic Attack always belongs to the Attack Category and cannot contain additional effects.

**B. Support**
- Support skills do not deal direct damage.
- Support skills must contain one or multiple effects.
- Support skills always have a DMG Multiplier of 0%.

##### 2.3.2.4 Skill Type Rules

- Every skill belongs to exactly one of the six Types: `Normal`, `Fire`, `Water`, `Grass`, `Light` or `Dark`.
- Basic Attack and Signature Skill always have the same Type as their owner.
- Species Skill always has Type = Normal.
- Each skill can only have one Type.


##### 2.3.2.5 Accuracy Rules

* Accuracy:
  * Accuracy is the probability that a skill successfully lands on an enemy.
  * Accuracy is expressed as a percentage.
  * Accuracy is between 80% and 100%
  * Basic Attack always has Accuracy of 100%
* Accuracy Check: When a skill is used in battle, the Accuracy Check acts as the primary gatekeeper for all offensive and enemy-targeted actions.
  * All self-targeted effects (from both Attack and Support Skills) bypass the Accuracy Check completely, they rely solely on their own Chance value to trigger.
  * Dealing direct damage and triggering enemy-targeted effects must pass an Accuracy Check first:
    * On Hit (Pass): Deals direct damage (for Attack Skills), then proceeds to check the Chance of each Enemy-targeted Effect independently.
    * On Miss (Fail): No damage is dealt (for Attack Skills), and all Enemy-targeted Effects are skipped without performing their Chance checks.


##### 2.3.2.6 DMG Multiplier Rules

* **DMG Multiplier:**
  * `DMG Multiplier` is the damage scaling percentage based on the monster's `ATK` stat, used to calculate an `Attack Skill`'s damage.
  * `DMG Multiplier` is expressed as a percentage.
  * `Support Skills` always have a `DMG Multiplier` of 0%.

* **Basic Attack:**
  * Basic Attack has a fixed DMG Multiplier determined by the monster's Type.

  | Monster Type | DMG Multiplier |
  | :--- | :---: |
  | Normal | 120% |
  | Fire | 100% |
  | Water | 100% |
  | Grass | 100% |
  | Light | 100% |
  | Dark | 100% |

* **Signature Skill:**
  * Normal monsters generally have higher DMG Multipliers on their Attack Signature Skills compared to equivalent skills of other Types.

* **Species Skill:**
  * Normal-type monsters gain a 1.1x (10% multiplicative) direct damage bonus when using Attack Species Skills (e.g., a 150% base multiplier scales to 165%).


##### 2.3.2.7 Cooldown Rules

* **Cooldown:**
  * Cooldown is the number of turns a skill must wait before it becomes available for use again.
  * Cooldown is measured in turns.
  * Basic Attack always has a Cooldown of 0.
  * Signature Skills and Species Skills have a Cooldown of 2–3 turns.
  * A skill cannot be used while its Cooldown is greater than 0.

* **Cooldown Reduction:**
  * Cooldown decreases by 1 at the end of each turn while the monster is on the battlefield.
  * Cooldown does not decrease while the monster is off the battlefield.
  * Cooldown cannot decrease below 0.
  * A skill becomes available when its Cooldown reaches 0.

* **Initial Cooldown:**
  * Signature Skills and Species Skills start each battle with their full Cooldown.
  * Cooldown begins decreasing at the end of the first turn.

* **Cooldown Reset:**
  * All skill Cooldowns reset after combat ends.
  * Basic Attack is unaffected because it has no Cooldown.


##### 2.3.2.8 Effects List Rules

* **Effects List:**
  * A skill can contain zero or multiple effects.
  * Basic Attack cannot contain any additional effects.
  * Support Skills must contain at least one effect.

* **Effect Category & Modifier**
  * Effect Category defines the broad action type (e.g., Stat Buff, Stat Debuff, Status Condition, Heal, Recoil), while Modifier specifies the exact stat or condition affected (e.g., ATK, DEF, SPD, HP, Burn, Stun).
  * Pairing Rule: Every Modifier must logically match its Effect Category (e.g., Stat Buff pairs with stats like ATK or SPD; Status Condition pairs with conditions like Burn or Stun).

* **Effect Target Rules:**
  * `Self`: Applies the effect to the monster using the skill.
  * `Enemy`: Applies the effect to the opposing monster.
  * Self-targeted effects bypass the Accuracy Check and rely solely on their Chance value, trigger before damage calculation.
  * Enemy-targeted effects require the skill to pass the Accuracy Check before checking their Chance value, trigger after damage calculation.

* **Chance:**
  * Expressed as a percentage (1% – 100%).
  * Each Effect performs its own Chance check independently.
  * An Effect is applied only when its Chance check succeeds.
  * If an Effect's Chance check fails, only that Effect is skipped.
  * Pure Support skills targeting Self should always use 100% Chance

* **Value:**
  * Defines the numerical magnitude of the effect (e.g., percentage stat change, flat/percentage heal amount, or damage-over-time per turn).
  * Non-Numerical Effects: Set to 0 for binary status conditions that do not scale with numbers (e.g., Stun, Freeze, Silence).

* **Duration:**
  * **0** (Instant): Triggers immediately upon resolution and does not persist (e.g., Direct Heal, Recoil, Cleanse).
  * **> 0** (Over-Time): Persists on the target and decrements by 1 at the end of each turn until it reaches 0 (e.g., 2 = lasts for 2 turns).
  * **-1** (Permanent): Remains active for the entire battle unless removed by a cleanse/dispel effect or until the monster is defeated.

#### Held Item (Not available in this version)
---
