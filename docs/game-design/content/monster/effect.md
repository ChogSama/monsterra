# EFFECT SYSTEM

---

## 1. Stat Buff
Stat Buff increases the designated Battle Stat of the target.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| ATK Boost | Self | ATK | X% | Y / -1 |
| DEF Boost | Self | DEF | X% | Y / -1 |
| SPD Boost | Self | SPD | X% | Y / -1 |
| CR Boost | Self | CR | X% | Y / -1 |
| CD Boost | Self | CD | X% | Y / -1 |
| Max HP Boost | Self | Max HP | X% | Y / -1 |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| ATK Boost | Increase ATK by X% to Self for Y turns. |
| DEF Boost | Increase DEF by X% to Self for Y turns. |
| SPD Boost | Increase SPD by X% to Self for Y turns. |
| CR Boost | Increase CR by X% to Self for Y turns. |
| CD Boost | Increase CD by X% to Self for Y turns. |
| Max HP Boost | Increase Max HP by X% to Self for Y turns. |

### Duration Rules
* Duration = Y (Y > 0): The Stat Buff remains active for Y turns.
* Duration = -1: The Stat Buff remains active permanently until removed or Battle ends.
* Duration = 0 is not permitted.

---

## 2. Stat Debuff
Stat Debuff decreases the designated Battle Stat of the target.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| ATK Reduction | Enemy | ATK | X% | Y / -1 |
| DEF Reduction | Enemy | DEF | X% | Y / -1 |
| SPD Reduction | Enemy | SPD | X% | Y / -1 |
| CR Reduction | Enemy | CR | X% | Y / -1 |
| CD Reduction | Enemy | CD | X% | Y / -1 |
| Max HP Reduction | Enemy | Max HP | X% | Y / -1 |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| ATK Reduction | Decrease ATK by X% to Enemy for Y turns. |
| DEF Reduction | Decrease DEF by X% to Enemy for Y turns. |
| SPD Reduction | Decrease SPD by X% to Enemy for Y turns. |
| CR Reduction | Decrease CR by X% to Enemy for Y turns. |
| CD Reduction | Decrease CD by X% to Enemy for Y turns. |
| Max HP Reduction | Decrease Max HP by X% to Enemy for Y turns. |

### Duration Rules
* Duration = Y (Y > 0): The Stat Debuff remains active for Y turns.
* Duration = -1: The Stat Debuff remains active permanently until removed or Battle ends.
* Duration = 0 is not permitted.

---

## 3. Status Condition
Status Conditions apply designated positive or negative conditions to the target.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| Burn | Enemy | Burn | 0 | Y |
| Poison | Enemy | Poison | 0 | Y |
| Stun | Enemy | Stun | 0 | Y |
| Freeze | Enemy | Freeze | 0 | Y |
| Silence | Enemy | Silence | 0 | Y |
| Sleep | Enemy | Sleep | 0 | Y |
| Regeneration | Self | Regeneration | X% Max HP | Y |
| Protection | Self | Protection | X% | Y |
| Immunity | Self | Immunity | 0 | Y |
| Evasion | Self | Evasion | X% | Y |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| Burn | Inflict Burn to Enemy for Y turns. |
| Poison | Inflict Poison to Enemy for Y turns. |
| Stun | Inflict Stun to Enemy for Y turns. |
| Freeze | Inflict Freeze to Enemy for Y turns. |
| Silence | Inflict Silence to Enemy for Y turns. |
| Sleep | Inflict Sleep to Enemy for Y turns. |
| Regeneration | Restore X% Max HP to Self at the end of each turn for Y turns. |
| Protection | Reduce incoming damage by X% to Self for Y turns. |
| Immunity | Grant Immunity to Self for Y turns. |
| Evasion | Increase Evasion by X% to Self for Y turns. |

### Duration Rules
* Duration = 0: The Status Condition resolves immediately without persisting.
* Duration = Y (Y > 0): The Status Condition remains active for Y turns.
* Duration = -1 is not permitted.

---

## 4. Sustain

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| Heal | Self | HP | X% Max HP | 0 |
| Shield | Self | Shield | X% Max HP | Y |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| Heal | Restore X% Max HP to Self. |
| Shield | Grant a Shield equal to X% Max HP to Self for Y turns. |

### Duration Rules
* Duration must always equal 0.
* Healing resolves immediately upon successful Effect activation.
* Healing cannot exceed the target's Max HP.

---

## 5. Damage
Damage Effects deal damage independently of the Skill's Direct Damage calculation.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| Recoil | Self | HP | X% Max HP | 0 |
| Reflect Damage | Enemy | HP | X% Incoming Damage | 0 |
| Max HP Damage | Enemy | HP | X% Max HP | 0 |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| Recoil | Deal damage equal to X% Max HP to Self. |
| Reflect Damage | Deal damage equal to X% of incoming damage to Enemy. |
| Max HP Damage | Deal damage equal to X% Max HP to Enemy. |

### Duration Rules
* Duration must always equal 0.
* Damage resolves immediately upon successful Effect activation.
* Damage Effects cannot trigger Critical Hit Checks unless explicitly specified.
* Damage cannot reduce Current HP below 0.

---

## 6. Cleanse
Cleanse removes designated negative Effects from the target.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| Burn Cleanse | Self | Burn | 0 | 0 |
| Poison Cleanse | Self | Poison | 0 | 0 |
| Stun Cleanse | Self | Stun | 0 | 0 |
| Negative Status Cleanse | Self | Negative Status Conditions | 0 | 0 |
| Stat Debuff Cleanse | Self | Stat Debuffs | 0 | 0 |
| Full Cleanse | Self | All Negative Effects | 0 | 0 |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| Burn Cleanse | Remove Burn from Self. |
| Poison Cleanse | Remove Poison from Self. |
| Stun Cleanse | Remove Stun from Self. |
| Negative Status Cleanse | Remove all Negative Status Conditions from Self. |
| Stat Debuff Cleanse | Remove all Stat Debuffs from Self. |
| Full Cleanse | Remove all Negative Effects from Self. |

### Duration Rules
* Duration must always equal 0.
* Cleanse resolves immediately upon successful Effect activation.
* Cleanse only removes Effects matching its designated Modifier.

---

## 7. Dispel
Dispel removes designated positive Effects from the target.

### Effect List

| Effect Name | Target | Modifier | Value | Duration |
| :--- | :--- | :--- | :--- | :--- |
| ATK Buff Dispel | Enemy | ATK Buff | 0 | 0 |
| DEF Buff Dispel | Enemy | DEF Buff | 0 | 0 |
| SPD Buff Dispel | Enemy | SPD Buff | 0 | 0 |
| Stat Buff Dispel | Enemy | All Stat Buffs | 0 | 0 |
| Positive Status Dispel | Enemy | Positive Status Conditions | 0 | 0 |
| Full Dispel | Enemy | All Positive Effects | 0 | 0 |

### Description Templates

| Effect Name | Description Template |
| :--- | :--- |
| ATK Buff Dispel | Remove ATK Buff from Enemy. |
| DEF Buff Dispel | Remove DEF Buff from Enemy. |
| SPD Buff Dispel | Remove SPD Buff from Enemy. |
| Stat Buff Dispel | Remove all Stat Buffs from Enemy. |
| Positive Status Dispel | Remove all Positive Status Conditions from Enemy. |
| Full Dispel | Remove all Positive Effects from Enemy. |

### Duration Rules
* Duration must always equal 0.
* Dispel resolves immediately upon successful Effect activation.
* Dispel only removes Effects matching its designated Modifier.


---

## 9. General Effect Duration Rules

| Duration | Classification | Processing Rule | Applicable Categories |
| :--- | :--- | :--- | :--- |
| 0 | Instant | Resolves immediately without persisting. | Heal, Damage, Cleanse, Dispel, Status Condition, Special |
| Y (Y > 0) | Temporary | Remains active for Y turns. | Stat Buff, Stat Debuff, Status Condition, Special |
| -1 | Permanent | Remains active until removed or Battle ends. | Stat Buff, Stat Debuff, Special |

### General Rules
* Duration = 0 means the Effect resolves immediately and does not persist.
* Duration greater than 0 means the Effect remains active for the designated number of turns.
* Duration = -1 means the Effect remains active until removed or Battle ends.
* Heal, Damage, Cleanse, and Dispel must always have Duration = 0.
* Stat Buff and Stat Debuff can have Duration = -1 or a positive integer.
* Status Conditions can have Duration = 0 or a positive integer.
* Status Conditions cannot have Duration = -1.
* Temporary Effect Duration decreases according to its designated Processing Timing.
* Permanent Effects do not lose Duration through End-of-Turn Processing.
* All remaining Effects are removed when Battle ends.
