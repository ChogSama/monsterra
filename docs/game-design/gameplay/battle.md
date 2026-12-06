# BATTLE DESIGN DOCUMENT

---
# Table of Contents
## 1. Team System
## 2. Battle Classification
## 3. Battle Mechanics
### 3.1. Monster Participation System
### 3.2. Monster Instance System
### 3.3. Battle Stats System
### 3.4. Stat Modification System
### 3.5. Status Condition System
### 3.6. Battle Action System
### 3.7. Turn-Based Combat System
### 3.8. Action Priority System
### 3.9. Skill Execution System
### 3.10. Damage Resolution System
### 3.11. Effect Resolution System
## 4. Battle Flow
### 4.1. Battle Initialization
### 4.2. Starter Selection
### 4.3. Battle Start
### 4.4. Turn Execution
### 4.5. Battle Termination
### 4.6. Post-Battle Processing
#### A. Reward and Penalty Processing
#### B. HP Restoration
#### C. Battle Effect Cleanup
#### D. Battle Instance Destruction
#### E. Return to Exploration
## 5. Battle Result
### A. Victory
### B. Defeat
### C. Escape
### D. Capture
## 6. Rewards & Penalties
### 6.1. Battle Result Eligibility
### 6.2. Victory Rewards
#### 6.2.1. EXP Candy Rewards
#### 6.2.2. Gold Rewards
#### 6.2.3. Type Stone Rewards
#### 6.2.4. Special Rewards
### 6.3. Capture Rewards
### 6.4. Escape Penalties
### 6.5. Defeat Penalties

---

## 1. Team System
* Each Team can contain 1–6 Monsters.
* Each Monster can only appear once in the Player Team.
* Players can modify their Team outside of Battle.
* All Monsters in the Player Team participate in Battle.
* The Player Team cannot be modified while a Battle is in progress.

## 2. Battle Classification

The Battle System contains four Battle Types: `Wild Battle`, `NPC Battle`, `Gym Battle`, `Boss Battle`

| Rule |  Wild Battle | NPC Battle | Gym Battle | Boss Battle |
| :---: | :--- | :--- | :--- | :--- |
| **Trigger** | Encounter wild Monsters in designated map regions | Challenge NPC Trainers | Challenge Gym Trainers or Gym Leaders | Challenge designated Boss Monsters or Encounters |
| **Enemy Team Size** | Exactly **1** Monster | **1–6** Monsters | **1–6** Monsters | **1–6** Monsters |
| **Available Actions** | • Select Starter<br>• Use Skill<br>• Switch Monster<br>• **Catch Monster**<br>• **Escape** | • Select Starter<br>• Use Skill<br>• Switch Monster<br>• **Escape** | • Select Starter<br>• Use Skill<br>• Switch Monster | • Select Starter<br>• Use Skill<br>• Switch Monster |
| **Victory Rewards** | • EXP Candy <br>• Type Stone| • EXP Candy <br>• Gold | • EXP Candy <br>• Gold<br>• **Gym Badge**<br>• Gym-specific rewards | • EXP Candy <br>• Gold<br>• Boss-specific rewards <br>• Key Item|
| **Catch Rewards** | **Captured Monster lv.1** added to Collection| *Not Applicable* | *Not Applicable* | *Not Applicable* |
| **Escape Penalties** | **No** | **Gold penalty**: Loses **5%** of current Gold| *Not Applicable* | *Not Applicable* |
| **Defeat Penalties** | **No** | **Gold penalty**: Loses **10%** of current Gold| • **Gold penalty**: Loses **20%** of current Gold<br>• **EXP penalty**: All Monsters in `Player Team` lose **EXP** | • **Gold penalty**: Loses **30%** of current Gold<br>• **EXP penalty**: All Monsters in `Player Team` lose **EXP** |

## 3. Battle Mechanics

Battle Mechanics define the rules governing Monster participation, temporary Battle data, Battle Stats, Status Conditions, Actions, Turns, and combat resolution.

### 3.1. Monster Participation System

The Monster Participation System defines how Monsters participate in Battle, including their battlefield positions, participation states, and selection restrictions.

#### A. Active Monster

An Active Monster is the Monster currently participating in combat.

Rules:

- Each side can have only one Active Monster at a time.
- Only the Active Monster can perform Battle Actions.
- The Active Monster can use Skills or perform voluntary Switch Actions.
- The Active Monster remains on the battlefield until it switches out, is defeated, or the Battle ends.

#### B. Reserve Monster

Reserve Monsters are all Battle Monsters belonging to a Team that are not currently Active.

Rules:

- Reserve Monsters cannot perform Battle Actions.
- Reserve Monsters retain their individual Battle States while outside the battlefield.
- Reserve Monsters do not recover HP automatically.
- Reserve Monsters can become Active Monsters through a Switch Action or Forced Switching.

#### C. Defeated Monster

A Monster is considered defeated when its Battle Current HP reaches 0.

Rules:

- Defeated Monsters cannot perform Battle Actions.
- Defeated Monsters cannot be selected as Active Monsters.
- Defeated Monsters remain registered in their respective Battle Teams until the Battle ends.
- Defeated Monsters cannot be revived unless explicitly permitted by a specific Battle Mechanic.
- Defeat only affects the Battle Monster instance and does not permanently reduce the corresponding Owned Monster's HP.

#### D. Monster Selection Restrictions

- Players can only select Monsters belonging to their registered Player Team.
- Players cannot select the current Active Monster as a replacement.
- Players cannot select defeated Monsters.
- When an Active Monster is defeated, its owner must select another available Monster if one exists.
- If no available Monster remains, the corresponding side loses the Battle.

### 3.2. Monster Instance System

The Monster Instance System defines the data structure, initialization, management, and termination of Battle Monster instances.

#### A. Battle Monster

Battle Monsters are temporary Monster instances created specifically to participate in Battle.

The Battle System includes two types of Battle Monsters:

**1. Player Battle Monster**

- Created from each Owned Monster registered in the Player Team.
- Inherits Monster Profile, permanent Stats, and Skill Configuration from its corresponding Owned Monster and Monster Template.
- Uses the Species Skill equipped by the Player.

**2. Enemy Battle Monster**

- Created according to designated Enemy configurations and corresponding Monster Templates.
- Receives Monster Profile, Stats, and Skill Configuration from its respective Enemy configuration.
- Has its Species Skill randomly selected from the corresponding Species Skill Pool.
- The selected Species Skill must belong to the Enemy Monster's Species and satisfy its Skill Unlock Requirements.
- The selected Species Skill remains assigned throughout the Battle.

**Battle Monster Data:**

Each Battle Monster contains the following data:

**1. Monster Profile**
- Name.
- Tier.
- Type.
- Species.

**2. Battle Stats**
- Max HP.
- Current HP.
- ATK.
- DEF.
- SPD.
- CR.
- CD.

**3. Skill Configuration**
- Basic Attack.
- Signature Skill.
- Species Skill.

**4. Battle State**
- Skill Cooldowns.
- Stat Buffs.
- Stat Debuffs.
- Status Conditions.
- Battlefield Position (Active / Reserve).

#### B. Battle Instance Initialization

At the beginning of each Battle, the system creates and initializes Battle Monster instances according to their respective data sources.

**1. Monster Profile Initialization**

- Player Battle Monsters inherit their Monster Profile from their corresponding Owned Monsters.
- Enemy Battle Monsters receive their Monster Profile from their designated Enemy configurations.

**2. Battle Stats Initialization**

- Player Battle Monsters inherit their permanent Stats from their corresponding Owned Monsters.
- Enemy Battle Monsters receive their Stats from their designated Enemy configurations.
- Max HP is calculated from the Monster's permanent or configured HP Stat.
- Current HP is initialized to 100% Max HP.
- ATK, DEF, SPD, CR, and CD are initialized according to the Monster's permanent or configured Stats.

**3. Skill Configuration Initialization**

Player Battle Monsters:

- Inherit their Basic Attack and Signature Skill from their corresponding Monster Templates.
- Use the Species Skill equipped by the Player.

Enemy Battle Monsters:

- Inherit their Basic Attack and Signature Skill from their corresponding Monster Templates.
- Have their Species Skill randomly selected from the corresponding Species Skill Pool.
- The selected Species Skill must satisfy the Enemy Monster's Species and Skill Unlock Requirements.
- The selected Species Skill remains assigned throughout the Battle.

**4. Battle State Initialization**

- Skill Cooldowns are initialized according to Skill Cooldown Rules.
- All Stat Buffs and Stat Debuffs are initialized as empty.
- All Status Conditions are initialized as empty.
- All Battle Monsters are registered in their respective Battle Teams.
- Each side selects its initial Active Monster during Starter Selection.
- All remaining Monsters are placed in Reserve.

#### C. Battle State Management

- Each Battle Monster maintains its own independent Battle State throughout combat.
- Battle States are retained when a Monster switches between Active and Reserve positions.
- Switching does not reset Skill Cooldowns, Stat Buffs, Stat Debuffs, or Status Conditions.
- Reserve Monsters retain their Battle States while outside the battlefield.
- Reserve Monsters do not recover HP automatically.
- Battle State modifications only affect their corresponding Battle Monster.

#### D. Battle Instance Termination

When a Battle ends:

- All Battle Monster instances cease to exist.
- All temporary Battle Stats and HP values are discarded.
- All Skill Cooldowns are reset.
- All Stat Buffs and Debuffs are removed.
- All Status Conditions are removed.
- All Battle-specific Effects are cleared.
- Player Owned Monsters remain stored in the Player's Monster Collection.
- Permanent changes explicitly applied through Battle Result processing are retained.

### 3.3. Battle Stats System

The Battle Stats System defines how Monster Stats are represented, calculated, and modified during Battle.

#### A. Permanent Stats

Permanent Stats are the Monster's original Stats calculated according to the Monster Design Document.

They consist of:

- HP.
- ATK.
- DEF.
- SPD.
- CR.
- CD.

Permanent Stats serve as the baseline for Battle Stats.

#### B. Battle Stats

Battle Stats represent the current combat attributes of a Battle Monster.

They consist of:

- Max HP.
- Current HP.
- ATK.
- DEF.
- SPD.
- CR.
- CD.

Battle Stats are initialized from the corresponding permanent or configured Stats.

#### C. Battle Stat Calculation

For ATK, DEF, and SPD:

Battle Stat = Floor(Permanent Stat × (1 + Total Buff Percentage - Total Debuff Percentage))

For CR and CD:

Battle Stat = Permanent Stat + Total Flat Buff - Total Flat Debuff

Where:

- Permanent Stat: Original Stat inherited from the Owned Monster or Enemy configuration.
- Total Buff Percentage: Sum of applicable percentage-based Stat Buffs.
- Total Debuff Percentage: Sum of applicable percentage-based Stat Debuffs.
- Total Flat Buff: Sum of applicable flat Stat Buffs.
- Total Flat Debuff: Sum of applicable flat Stat Debuffs.

Rules:

- ATK, DEF, and SPD use Percentage Modifiers.
- CR and CD use Flat Modifiers.
- Battle Stats are recalculated whenever applicable Stat Modifications change.
- Temporary Stat Modifications do not affect permanent Stats.
- CR cannot fall below 0%.
- CD cannot fall below 100%.

#### D. HP Management

- Max HP is calculated from the Monster's permanent or configured HP Stat.
- Current HP represents the Monster's remaining HP during Battle.
- Current HP cannot exceed Max HP.
- Current HP cannot fall below 0.
- Healing cannot restore HP beyond Max HP.
- When Current HP reaches 0, the Monster is immediately defeated.

#### E. Max HP Modification

- Max HP can be temporarily increased or decreased by designated Effects.
- When Max HP decreases below Current HP, Current HP is immediately reduced to the new Max HP.
- When Max HP increases, Current HP does not automatically increase.
- Additional HP can only be granted when explicitly specified by the Effect.
- When a Max HP modification expires, Max HP is recalculated.
- Current HP is adjusted if it exceeds the recalculated Max HP.

### 3.4. Stat Modification System

The Stat Modification System defines how temporary Stat Buffs and Stat Debuffs are applied, maintained, stacked, and removed during Battle.

#### A. Stat Buffs

Stat Buffs temporarily increase the specified Battle Stat.

Rules:

- Each Stat Buff must define its target Stat, Value, Chance, and Duration.
- Stat Buffs only affect their designated Battle Monster.
- Stat Buffs do not modify permanent Stats.
- Multiple applicable Stat Buffs are processed according to the Stacking Rules.

#### B. Stat Debuffs

Stat Debuffs temporarily decrease the specified Battle Stat.

Rules:

- Each Stat Debuff must define its target Stat, Value, Chance, and Duration.
- Stat Debuffs only affect their designated Battle Monster.
- Stat Debuffs do not modify permanent Stats.
- Multiple applicable Stat Debuffs are processed according to the Stacking Rules.

#### C. Stacking Rules

- Different Stat Modifiers can coexist.
- Multiple Buffs and Debuffs affecting the same Stat are combined according to the Battle Stat Calculation Formula.
- Unless otherwise specified, identical Stat Modifiers do not stack their effects.
- Reapplying an existing identical Modifier follows its designated Refresh or Replacement Rule.
- Stat Modifiers are recalculated whenever their active values change.

#### D. Duration Rules

- Duration 0: Instant Effect. Does not persist.
- Duration greater than 0: Temporary Effect. Remains active for the designated number of Turns.
- Duration -1: Permanent for the current Battle until removed or the Battle ends.
- Temporary Stat Modifiers follow the Effect Duration Processing Rules.

#### E. Removal Rules

- A Stat Modifier is removed when its Duration reaches 0.
- A Stat Modifier can be removed immediately by applicable Cleanse or Dispel Effects.
- When a Stat Modifier is removed, the affected Battle Stats are recalculated.
- All remaining Stat Modifiers are removed when the Battle ends.

### 3.5. Status Condition System

The Status Condition System defines temporary positive and negative conditions that affect Battle Monsters.

#### A. Status Condition Classification

Status Conditions are divided into two classifications:

**1. Positive Status Conditions**

Provide beneficial effects to the affected Monster.

Examples:
- Regeneration: Restores HP over time.
- Protection: Reduces incoming damage.
- Immunity: Prevents designated Status Conditions.
- Evasion: Increases the chance of evading attacks.

**2. Negative Status Conditions**

Apply harmful effects or restrict the actions of the affected Monster.

Examples:
- Burn: Receives Damage over Time.
- Poison: Receives Damage over Time.
- Stun: Cannot perform Actions.
- Freeze: Cannot perform Actions.
- Silence: Cannot use designated Skills.
- Sleep: Cannot perform Actions until removed or the condition ends.

#### B. Status Condition Properties

Each Status Condition must define:

- Name.
- Classification (Positive / Negative).
- Description.
- Duration.
- Processing Timing.
- Stacking Rule.
- Removal Rule.
- Additional Parameters (if applicable).

#### C. Application Rules

- Status Conditions can only be applied through designated Skill Effects or Battle Mechanics.
- Each Status Condition application must define its Duration and relevant parameters.
- Status Conditions follow the Accuracy and Chance Rules of their corresponding Effects.
- Self-targeted Status Conditions bypass Accuracy Checks.
- Enemy-targeted Status Conditions require a successful Accuracy Check before their Chance Check.
- A Status Condition is applied only when its corresponding Chance Check succeeds.

#### D. Processing Rules

- Each Status Condition follows its designated processing timing.
- Periodic Damage and Healing are processed at their designated timing.
- Status Condition Durations decrease according to their Duration Rules.
- Status Conditions remain active while their Duration is greater than 0.
- Status Conditions remain associated with their respective Battle Monsters while they are in Reserve unless explicitly specified otherwise.

#### E. Stacking Rules

- Each Status Condition must define its own Stacking Rule.
- Unless otherwise specified, identical Status Conditions cannot stack their effects.
- Reapplying an existing Status Condition follows its designated Refresh or Replacement Rule.
- Different Status Conditions can coexist on the same Monster unless explicitly prohibited.
- Positive and Negative Status Conditions can coexist on the same Monster.

#### F. Removal Rules

- Status Conditions are removed when their Duration reaches 0.
- Status Conditions can be removed by applicable Cleanse or Dispel Effects.
- Each Status Condition follows its designated Removal Rules.
- All remaining Status Conditions are removed when the Battle ends.

#### G. Battle Restrictions

- Status Conditions can restrict specific Battle Actions when explicitly specified.
- A Monster affected by a restrictive Status Condition cannot perform Actions prohibited by that condition.
- Status Conditions do not prevent Forced Switching unless explicitly specified.
- A defeated Monster cannot perform Actions regardless of its current Status Conditions.

### 3.6. Battle Action System

The Battle Action System defines the actions that Players and Enemy Trainers can perform before and during Battle.

#### A. Available Actions

| Action | Description | Availability |
| :--- | :--- | :--- |
| **Select Starter** | Select the initial Active Monster before Battle begins. | All Battle Types |
| **Use Skill** | Use an available Skill belonging to the current Active Monster. | All Battle Types |
| **Switch Monster** | Replace the current Active Monster with an available Reserve Monster. | All Battle Types |
| **Catch Monster** | Attempt to capture the Wild Enemy Monster. | Wild Battle only |
| **Escape** | Attempt to escape from the current Battle. | Wild and NPC Battles |

#### B. Select Starter

- Select Starter is performed during Starter Selection, before the first Turn begins.
- Each side must select exactly one initial Active Monster.
- The selected Monster must belong to its respective Team.
- The selected Monster must not be defeated.
- Select Starter does not consume a voluntary Battle Action.

#### C. Action Selection

- Each side can select one voluntary Battle Action per Turn.
- The selected Action is performed by the controlling Trainer or their current Active Monster.
- Each Action must satisfy its applicable Requirements and Restrictions.
- An Action cannot be performed if its requirements are not satisfied.
- A Monster cannot use multiple Skills during the same Turn.
- Actions can be prevented by applicable Status Conditions.
- Actions can be canceled if their acting Monster is defeated before execution.

#### D. Action Restrictions

**1. Use Skill**

- Only the current Active Monster can use Skills.
- The selected Skill must be unlocked and available.
- The selected Skill must have a Cooldown of 0.
- The Monster must not be prevented from using the selected Skill by a Status Condition.

**2. Switch Monster**

- The incoming Monster must belong to the same Team.
- The incoming Monster must not be the current Active Monster.
- The incoming Monster must not be defeated.
- Switching does not restore HP or reset Skill Cooldowns.
- The incoming Monster cannot perform another Action during the same Turn unless explicitly permitted by a special Battle Mechanic.

**3. Catch Monster**

- Catching is only available during Wild Battles.
- The target must be a valid Wild Enemy Monster.
- A successful Catch immediately terminates the Battle with the Capture Result.
- A failed Catch consumes the Player's Action for the current Turn. The Battle continues, and the Enemy proceeds with its selected Action- Catching cannot be performed if the target is no longer valid.

**4. Escape**

- Escape is only available during Wild and NPC Battles.
- A successful Escape immediately terminates the Battle with the Escape Result.
- An unsuccessful Escape does not terminate the Battle.
- Escape Penalties are applied according to the Battle Type.

#### E. Forced Switching

Forced Switching is a mandatory Monster replacement that occurs when an Active Monster is defeated.

Rules:

- Forced Switching does not consume a voluntary Action.
- The defeated Monster is removed from the Active position.
- Its owner must select an available Reserve Monster.
- The selected Monster becomes the new Active Monster.
- The replacement Monster cannot perform an Action during the same Turn unless explicitly permitted by a special Battle Mechanic.
- If no available Reserve Monster remains, the corresponding side loses the Battle.

### 3.7. Turn-Based Combat System

The Turn-Based Combat System defines the structure and sequence of each Turn during Battle.

#### A. Turn Structure

Each Turn consists of the following phases:

1. Action Selection Phase.
2. Action Priority Phase.
3. Action Execution Phase.
4. End-of-Turn Processing Phase.
5. Battle End Check Phase.

#### B. Action Selection Phase

- Both sides select their respective Battle Actions.
- Each side can select only one voluntary Action per Turn.
- Selected Actions are temporarily stored until execution.
- All selected Actions must satisfy their applicable Requirements and Restrictions.
- An Action that does not satisfy its Requirements is rejected.

#### C. Action Priority Phase

- The system determines the execution order of selected Actions.
- Action Priority is determined according to the Action Priority System.
- When Actions have equal Priority, the Active Monsters' SPD determines the execution order.
- When SPD is equal, execution order is determined randomly.

#### D. Action Execution Phase

- Selected Actions are executed according to their determined execution order.
- Each Action is resolved individually.
- The system validates the acting Monster's Battle State before executing its Action.
- An Action is canceled if its requirements are no longer satisfied.
- Damage, Effects, and other applicable Battle Mechanics are resolved during Action Execution.
- Defeated Monsters are identified immediately after applicable Damage and Effect resolution.
- Forced Switching occurs when an Active Monster is defeated and an available replacement exists.
- The system checks Battle End Conditions after each Action.
- If the Battle ends, all remaining Actions are canceled.

#### E. End-of-Turn Processing Phase

At the end of each Turn, the system processes:

1. Ongoing Damage-over-Time Effects.
2. Ongoing Healing Effects.
3. Skill Cooldown Reduction.
4. Temporary Stat Modifier Duration Reduction.
5. Status Condition Duration Reduction.
6. Expiration and Removal of applicable Effects.
7. Battle Stat Recalculation.
8. Defeat Checks.

**Reserve Rules:**

- Skill Cooldowns do not decrease while a Monster is in Reserve.
- Stat Modifier Durations do not decrease while a Monster is in Reserve unless explicitly specified otherwise.
- Status Condition Durations do not decrease while a Monster is in Reserve unless explicitly specified otherwise.
- Effects explicitly designated to affect Reserve Monsters continue according to their respective Processing Rules.

#### F. Battle End Check Phase

- The system checks whether either side has fulfilled a Battle End Condition.
- A Battle ends when all Monsters belonging to one side have been defeated.
- A successful Escape terminates the Battle.
- A successful Catch terminates the Wild Battle.
- Designated Boss Victory or Defeat Conditions are evaluated according to their respective Battle configurations.
- If no Battle End Condition is satisfied, the next Turn begins.

### 3.8. Action Priority System

The Action Priority System determines the execution order of Battle Actions during each Turn.

#### A. Action Priority Table

| Action | Priority |
| :--- | :---: |
| **Switch Monster** | 3 |
| **Catch Monster** | 2 |
| **Escape** | 2 |
| **Use Skill** | 1 |

Higher Priority Actions are executed before lower Priority Actions.

#### B. Priority Rules

- Actions with higher Priority are executed first.
- When Actions have equal Priority, the Active Monsters' current Battle SPD determines the execution order.
- The side with higher SPD executes its Action first.
- When both Active Monsters have equal SPD, execution order is determined randomly.
- Priority is evaluated at the beginning of the Action Priority Phase.
- Once the execution order is determined, it remains unchanged for the current Turn.

#### C. Action Execution Restrictions

- An Action is executed only if its requirements remain satisfied when execution begins.
- An Action is canceled if its acting Monster is defeated before execution.
- An Action is canceled if its target is no longer valid.
- Switching replaces the Active Monster before lower-Priority Actions are executed.
- A newly switched-in Monster does not inherit the outgoing Monster's selected Action.
- If an Action terminates the Battle, all remaining Actions are canceled.

### 3.9. Skill Execution System

The Skill Execution System defines the requirements and procedures for executing Skills during Battle.

#### A. Skill Availability

- Only the current Active Monster can use Skills.
- A Monster can only use Skills that are unlocked and assigned to its available Skill Slots.
- The selected Skill must have a Cooldown of 0.
- The Monster must not be prevented from using the selected Skill by an applicable Status Condition.
- Basic Attacks are always available unless the Monster is prevented from performing Actions.

#### B. Skill Execution Sequence

When a Skill is executed, the system follows this sequence:

1. Validate Skill Availability.
2. Validate the Acting Monster's Battle State.
3. Process Self-targeted Effects.
4. Perform Accuracy Check when required.
5. Resolve Direct Damage if the Skill hits.
6. Resolve Enemy-targeted Effects if the Accuracy Check succeeds.
7. Apply Skill Cooldown.
8. Check for Defeat.
9. Initiate Forced Switching if necessary.
10. Check Battle End Conditions.

#### C. Accuracy Check

- Basic Attacks always have 100% Accuracy and cannot miss.
- Other Skills use their designated Accuracy.
- Self-targeted Effects bypass the Accuracy Check.
- Direct Damage requires a successful Accuracy Check.
- Enemy-targeted Effects require a successful Accuracy Check.
- When a Skill misses, no Direct Damage is dealt and all Enemy-targeted Effects are skipped.
- Each Effect performs its own independent Chance Check after passing the Accuracy Check when applicable.

#### D. Cooldown Processing

- Basic Attacks always have a Cooldown of 0.
- Signature Skills and Species Skills use their designated Cooldowns.
- Signature Skills and Species Skills start each Battle with their full Initial Cooldown.
- A Skill cannot be used while its Cooldown is greater than 0.
- Skill Cooldowns decrease by 1 at the end of each Turn while the Monster is Active.
- Skill Cooldowns do not decrease while the Monster is in Reserve.
- Skill Cooldowns cannot decrease below 0.
- All Skill Cooldowns reset to 0 after Battle ends.



### 3.10. Damage Resolution System

The Damage Resolution System defines how Direct Damage and Damage over Time (DoT) are calculated and applied during Battle.

#### A. Damage Classification

Damage is divided into two categories:

- **Direct Damage:** Damage dealt immediately through Attack Skills or designated Effects.
- **Damage over Time (DoT):** Damage dealt periodically through designated Effects or Status Conditions.

#### B. Direct Damage Calculation

Direct Damage is calculated using the following sequence:

**1. Base Damage Calculation**

$$
\text{Base Damage} = \text{ATK} \times \text{DMG Multiplier} \times \text{DEF Multiplier}
$$

Where:

- ATK: Current Battle ATK of the attacking Monster.
- DMG Multiplier: DMG Multiplier of the executed Skill.
- DEF Multiplier: Damage reduction determined by the target's current Battle DEF.

$$
\text{DEF Multiplier} = \frac{100}{100 + \text{Target DEF}}
$$

Where:

- Target DEF: Current Battle DEF of the defending Monster.

**2. Critical Hit Calculation**

- Critical Hit probability is determined by the attacker's current CR.
- Critical Damage is determined by the attacker's current CD.
- A Critical Hit occurs when the Critical Hit Check succeeds.

If a Critical Hit occurs:

$$
\text{Critical Damage} = \text{Base Damage} \times \text{CD}
$$

Otherwise:

$$
\text{Critical Damage} = \text{Base Damage}
$$

Where:

- CD: Current Critical Damage of the attacking Monster.

**3. Type Effectiveness Calculation**

- Type Effectiveness is determined by the relationship between the attacking Skill's Type and the target Monster's Type.
- Type Multiplier is determined according to the Type Effectiveness Table.
- Type Effectiveness is applied after Critical Hit Calculation.

#### C. Final Damage Calculation

Final Damage is calculated using the following formula:

$$
\text{Final Damage} = \max\Big(1, \lfloor \text{Critical Damage} \times \text{Type Multiplier} \rfloor\Big)
$$

Where:

- Critical Damage: Damage after Critical Hit Calculation.
- Type Multiplier: Multiplier determined by Type Effectiveness.

**Type Multiplier Table**

| Attacking Skill Type \ Defending Monster Type | Normal | Fire | Water | Grass | Light | Dark |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| Normal | 1.0x | 1.0x | 1.0x | 1.0x | 1.0x | 1.0x |
| Fire | 1.0x | 0.5x | 0.5x | 2.0x | 1.0x | 1.0x |
| Water | 1.0x | 2.0x | 0.5x | 0.5x | 1.0x | 1.0x |
| Grass | 1.0x | 0.5x | 2.0x | 0.5x | 1.0x | 1.0x |
| Light | 1.0x | 1.0x | 1.0x | 1.0x | 0.5x | 2.0x |
| Dark | 1.0x | 1.0x | 1.0x | 1.0x | 2.0x | 0.5x |

#### D. Direct Damage Application

- Final Damage is deducted from the target's Current HP.
- Final Damage cannot be lower than 1.
- Current HP cannot fall below 0.
- A Monster reaching 0 Current HP is immediately defeated.
- Direct Damage does not permanently modify Owned Monster HP.

#### E. Damage over Time Resolution

- DoT is processed according to the Effect's designated processing timing.
- DoT damage is determined by the Effect's designated Value.
- DoT does not trigger Critical Hit Checks.
- DoT does not perform a new Accuracy Check on each damage tick.
- DoT follows its designated Duration and Stacking Rules.
- A Monster reaching 0 Current HP from DoT is immediately defeated.

#### F. Damage Resolution Rules

- Direct Damage and DoT are resolved independently.
- Direct Damage follows Base Damage, Critical Hit, Type Effectiveness, and Final Damage calculations.
- DoT follows its designated Effect Value and processing rules.
- Damage cannot revive a defeated Monster.
- All Damage is applied exclusively to Battle Monster Current HP.


### 3.11. Effect Resolution System

The Effect Resolution System defines how Skill Effects are validated, applied, processed, and removed during Battle.

#### A. Effect Structure

Each Effect consists of the following attributes:

- Name: Effect name used for identification and display purposes.
- Effect Category: Determines the Effect's Processing Rules.
- Effect Modifier: Specifies the Stat, Status Condition, or Mechanic affected.
- Target: The recipient of the Effect (Self / Enemy).
- Chance: Probability of the Effect being successfully applied.
- Value: Numerical magnitude or parameter of the Effect.
- Duration: Determines how long the Effect remains active.

#### B. Effect Validation

- Each Effect is processed according to its designated Effect Category.
- Self-targeted Effects bypass Accuracy Checks.
- Enemy-targeted Effects require a successful Accuracy Check before their Chance Check.
- Each Effect performs its own independent Chance Check.
- An Effect is applied only when all applicable checks succeed.
- Effects that fail their Chance Check are not applied.

#### C. Effect Processing

Each Effect Category follows its own designated Processing Rules.

- Stat Buff: Increases the designated Battle Stat according to its Value and Duration.
- Stat Debuff: Decreases the designated Battle Stat according to its Value and Duration.
- Status Condition: Applies the designated Status Condition and follows its Processing Rules.
- Sustain: Restores the target's Current HP/Gain the shield according to its Value.
- Damage: Deals damage according to its designated Damage Rules.
- Cleanse: Removes applicable negative Effects from the target.
- Dispel: Removes applicable positive Effects from the target.

#### D. Effect Duration Processing

- Duration 0: Instant Effect. Resolves immediately and does not persist.
- Duration greater than 0: Temporary Effect. Remains active for the designated number of Turns.
- Duration -1: Permanent Effect. Remains active until removed or the Battle ends.
- Temporary Effect Durations decrease according to their designated Processing Timing.
- An Effect is removed when its Duration reaches 0.
- Effects can be removed early by applicable Cleanse or Dispel Effects.

#### E. Effect Stacking Rules

- Each Effect follows its designated Stacking Rules.
- Different Effects can coexist on the same Monster unless explicitly prohibited.
- Identical Effects do not stack unless explicitly permitted.
- Reapplying an existing Effect follows its designated Refresh or Replacement Rule.
- Removing an Effect does not remove other Effects unless explicitly specified.


## 4. Battle Flow

Battle Flow defines the complete sequence of events and system operations throughout a Battle, from Battle Initialization to Battle Termination and Post-Battle Processing.

It coordinates the execution of all Battle Systems, including Monster Participation, Battle Actions, Turn-Based Combat, Damage Resolution, Effect Resolution, Battle Results, and Rewards & Penalties.

### 4.1. Battle Initialization

Before a Battle begins, the system performs the following operations:

1. Validate the Player Team configuration.
2. Load the Player Team configuration.
3. Load the Enemy Team configuration.
4. Validate the Battle Type.
5. Apply Battle-specific Rules and Configurations.
6. Create temporary Battle Monster instances for both sides.
7. Initialize Monster Profiles and Battle Stats.
8. Initialize Skill Configurations.
9. Initialize Skill Cooldowns according to Initial Cooldown Rules.
10. Initialize Battle States.
11. Clear all temporary Stat Buffs and Stat Debuffs.
12. Clear all Status Conditions.
13. Initialize the Battle Environment.
14. Enter Starter Selection.

### 4.2. Starter Selection

Starter Selection determines the initial Active Monster for each side before the Battle begins.

Rules:

- The Player must select exactly one initial Active Monster.
- The selected Monster must belong to the registered Player Team.
- The selected Monster must not be defeated.
- The Enemy selects its initial Active Monster according to its Battle configuration.
- All remaining Monsters are assigned to Reserve.
- Starter Selection does not consume a voluntary Battle Action.

The Battle proceeds to Battle Start after both sides have selected their initial Active Monsters.

### 4.3. Battle Start

When Starter Selection is completed:

1. Both sides have exactly one Active Monster.
2. All remaining Monsters are placed in Reserve.
3. Initial Battle States are finalized.
4. Skill Cooldowns follow their Initial Cooldown Rules.
5. The Turn-Based Combat System becomes active.
6. Turn 1 begins.

### 4.4. Turn Execution

Each Turn follows the Turn-Based Combat System defined in Section 3.7.

The system executes each Turn according to the following sequence:

1. **Action Selection**
   - Both sides select their respective Battle Actions.
   - Each side can select one voluntary Action.
   - The system validates all selected Actions.

2. **Action Priority**
   - The system determines the execution order according to the Action Priority System.
   - Higher-Priority Actions execute first.
   - Speed determines execution order when Actions have equal Priority.

3. **Action Execution**
   - Actions are executed in the determined order.
   - Each Action is validated before execution.
   - Damage and Effects are resolved.
   - Defeated Monsters trigger Forced Switching when applicable.
   - Battle End Conditions are checked after each Action.

4. **End-of-Turn Processing**
   - Process ongoing Damage-over-Time Effects.
   - Process ongoing Healing Effects.
   - Reduce Skill Cooldowns.
   - Reduce temporary Effect Durations.
   - Process Status Condition Durations.
   - Recalculate Battle Stats.
   - Perform Defeat Checks.

5. **Battle Continuation**
   - If a Battle End Condition is satisfied, terminate the Battle.
   - Otherwise, begin the next Turn.

### 4.5. Battle Termination

When a Battle End Condition is satisfied:

1. Stop all further Battle Action execution.
2. Cancel all remaining Action Selections.
3. Determine the final Battle Result.
4. Terminate the active Turn.
5. Initiate Post-Battle Processing.

No further Battle Actions can be performed after Battle Termination.

### 4.6. Post-Battle Processing

Post-Battle Processing restores the Player's Monsters and clears temporary Battle data.

This process applies to all Battle Results:

- Victory.
- Defeat.
- Escape.
- Capture.

The system processes the following operations in order:

### A. Reward and Penalty Processing

1. Determine the final Battle Result.
2. Calculate and distribute applicable Victory Rewards.
3. Apply Gold Penalties when applicable.
4. Apply Level Penalties when applicable.
5. Recalculate permanent Stats after Level changes.
6. Update the Monster Collection if a Monster was successfully captured.

### B. HP Restoration

After all applicable Level Penalties have been applied:

- Restore all Owned Monsters registered in the Player Team to 100% Max HP.
- Apply HP Restoration to Active and Reserve Monsters.
- Apply HP Restoration regardless of the final Battle Result.
- Restore Monsters according to their updated Max HP.
- HP Restoration does not consume Gold, Items, or other Resources.

### C. Battle Effect Cleanup

The system removes all temporary Battle Effects:

- Remove all Status Conditions.
- Remove all temporary Stat Buffs.
- Remove all temporary Stat Debuffs.
- Remove all Battle-specific Effects.
- Reset all Skill Cooldowns to 0.
- Remove all temporary Battle Restrictions.

### D. Battle Instance Destruction

After Battle Result and Post-Battle Processing are completed:

- Destroy all temporary Battle Monster instances.
- Discard all temporary Battle Stats.
- Discard all temporary Battle HP values.
- Discard all temporary Skill Cooldowns.
- Clear all remaining Battle States.
- Clear all remaining Battle-specific data.

Only permanent changes explicitly applied through Battle Result and Progression Systems are retained.

### E. Return to Exploration

After Post-Battle Processing is completed:

- The Battle System returns control to the Exploration System.
- The Player can resume Exploration.
- The Player can access available out-of-combat systems.

## 5. Battle Result

Battle Result defines the possible outcomes of a Battle and the conditions required to achieve each outcome.

### A. Victory

The Player achieves Victory when all Enemy Monsters have been defeated.

Rules:
- All Enemy Monsters must reach 0 Current HP.
- No available Enemy Monster can remain.
- Victory triggers the Reward Distribution System.
- No Gold or Level Penalties are applied.

### B. Defeat

The Player suffers Defeat when all Player Monsters have been defeated.

Rules:
- All Player Monsters must reach 0 Current HP.
- No available Player Monster can remain.
- Defeat triggers the applicable Penalty System.
- No Victory Rewards are distributed.

### C. Escape

Escape occurs when the Player successfully performs the Escape Action.

Rules:
- Escape is only available in Wild and NPC Battles.
- A successful Escape immediately terminates the Battle.
- Escape Penalties are applied according to the Battle Type.
- Escape does not grant Victory Rewards.

### D. Capture

Capture occurs when the Player successfully performs the Catch Action against a Wild Monster.

Rules:
- Capture is only available in Wild Battles.
- A successful Catch immediately terminates the Battle.
- The captured Monster is added to the Player's Monster Collection or Storage.
- Capture does not count as Victory.
- Capture does not grant Victory Rewards unless explicitly specified.

## 6. Rewards & Penalties

The Rewards & Penalties System defines the rewards granted to the Player and penalties applied according to the Battle Type and Battle Result.

### 6.1. Battle Result Eligibility

| Battle Type | Victory | Defeat | Escape | Capture |
| :--- | :---: | :---: | :---: | :---: |
| Wild Battle | Yes | Yes | Yes | Yes |
| NPC Battle | Yes | Yes | Yes | Not Available |
| Gym Battle | Yes | Yes | Not Available | Not Available |
| Boss Battle | Yes | Yes | Not Available | Not Available |

### 6.2 Victory Rewards

#### 6.2.1. EXP Candy Rewards

EXP Candy Rewards are calculated from the EXP Yield of defeated Enemy Monsters.

**A. EXP Yield Formula**

EXP Yield is calculated individually for each defeated Enemy Monster.

$$
\text{EXP Yield} = 100 \times \text{TM} \times [1 + 0.05 \times (L - 1)]
$$

Where:
- TM: Monster's Tier Multiplier.
- L: Enemy Monster's Level.

**B. Total EXP Yield**

$$
\text{Total EXP Yield} = \sum_{i} \text{EXP Yield}(i)
$$

**C. EXP Candy Conversion**

EXP Candy is awarded independently after each qualifying Battle.

Candy Reward Formula:

$$
\text{Candy Reward} = \max\left(1, \left\lfloor \frac{\text{Total EXP Yield}}{1{,}000} \right\rfloor\right)
$$

Where:

- Total EXP Yield: Sum of EXP Yield from all defeated Enemy Monsters.
- 1 EXP Candy = 1,000 EXP Yield.
- Floor: Rounds the result down to the nearest integer.
- Max: Ensures a minimum reward of 1 EXP Candy.

Rules:

- Every qualifying Victory awards at least 1 EXP Candy.
- Additional EXP Candies are awarded for every complete 1,000 EXP Yield.
- EXP Yield remaining below 1,000 is discarded after the Battle.
- EXP Yield is not carried over between Battles.
- EXP Candy is distributed directly to the Player's Inventory.
- EXP Candy is not automatically distributed among Monsters.
- Players manually feed EXP Candy through the Monster Progression System.

#### 6.2.2 Gold Rewards

Gold Rewards are calculated based on the Tier and Level of defeated Enemy Monsters.

Gold Reward Formula:

Gold Reward = Floor(100 × TM × [1 + 0.05 × (L - 1)])

Where:

- TM: Enemy Monster's Tier Multiplier.
- L: Enemy Monster's Level.
- Floor: Rounds the result down to the nearest integer.

Total Gold Reward:

$$
\text{Total Gold} = \sum_{i} \text{Gold}(i)
$$

Rules:

- Wild Battles do not award Gold.
- NPC, Gym, and Boss Battles award Gold upon Victory.
- Gold Rewards are distributed directly to the Player's Inventory.
- Escape and Defeat do not grant Gold Rewards.

#### 6.2.3. Type Stone Rewards

**A. Eligibility Rules**

- Type Stones are exclusively obtained from Wild Battle Victory.
- Type Stone rewards are unlocked after completing Chapter 1.
- Each defeated Wild Monster guarantees Type Stone rewards.
- Each Monster drops Type Stones corresponding to its own Type.
- Only defeated Wild Monsters contribute to Type Stone rewards.

**B. Drop Quantity Table**

| Monster Tier | Drop Quantity | Quantity Probability |
| :--- | :---: | :--- |
| Common | 1 | 100% |
| Elite | 1–2 | 1: 50%, 2: 50% |
| Epic | 2 | 100% |
| Legendary | 2–3 | 2: 50%, 3: 50% |
| Mythical | 3 | 100% |

**C. Reward Calculation**

- Each defeated Wild Monster is processed independently.
- The system determines the Monster's Type and Tier.
- The system rolls the Drop Quantity according to its Tier.
- The corresponding Type Stone is awarded based on the Monster's Type.
- All Type Stone rewards are aggregated by Type before being distributed to the Player's Inventory.

### 6.2.4. Special Rewards

| Battle Type | Special Rewards |
| :--- | :--- |
| Wild | Optional |
| NPC | Optional |
| Gym | Gym Badge and Gym-specific Rewards |
| Boss | Boss-specific Rewards and Key Items |

Rules:
- Special Rewards are distributed only upon Victory.
- Gym Badges are granted according to Gym progression requirements.
- Boss Key Items are granted according to Boss Reward Configuration.
- Special Rewards cannot be obtained through Escape, Defeat, or Capture unless explicitly specified.

### 6.3. Capture Rewards

Capture Rewards are granted when the Player successfully captures a Wild Monster.

Rules:
- The captured Monster lv. 1 is added to the Player's Monster Collection.
- The captured Monster becomes an Owned Monster.
- Capture does not grant EXP Candy, Gold, or Victory Rewards unless explicitly specified by another system.

### 6.4. Escape Penalties

| Battle Type | Gold Penalty |
| :--- | :---: |
| Wild | None |
| NPC | 5% current gold (ceil)|
| Gym | Not Available |
| Boss | Not Available |

### 6.5. Defeat Penalties

Defeat Penalties apply when all Player Monsters have been defeated.

**A. Gold Penalties**
| Battle Type | Gold Penalty |
| :--- | :---: |
| Wild | None |
| NPC | 10% current gold (ceil)|
| Gym | 20% current gold (ceil)|
| Boss | 30% current gold (ceil)|

**B. Monster EXP Penalties**

Monster EXP Penalties are applied when the Player loses a Gym Battle or Boss Battle.

**1. Penalty Calculation**

Penalty Candy is calculated based on the Monster's Level before the Battle.

Penalty Candy Formula:

$$
\text{Penalty Candy} = \lceil B \times L \times \text{TM}\rceil
$$

Where:
- B: Penalty Rate determined by Battle Type.
  - Gym Battle: B = 0.1
  - Boss Battle: B = 0.2
- L: Monster's Level before the Battle.
- TM: Monster's Tier Multiplier
- Ceil: Rounds the result up to the nearest integer.

Penalty EXP:

$$
\text{Penalty EXP} = \text{Penalty Candy} \times 1{,}000
$$

**2. EXP Deduction Rules**

- All Owned Monsters registered in the Player Team before the Battle are subject to EXP Penalties.
- The penalty is calculated individually for each Monster based on its Level before the Battle.
- EXP Penalties are deducted from the Monster's current Ascension Phase EXP only.
- EXP accumulated in previous Ascension Phases cannot be deducted.
- EXP deduction can cause a Monster's Level to decrease when its remaining EXP falls below the required EXP threshold for its current Level.
- The Monster's Level is recalculated according to its remaining EXP after the penalty.
- Permanent Core Stats are recalculated whenever the Monster's Level decreases.

**3. Ascension Protection**

- A Monster's Ascension Phase cannot decrease due to EXP Penalties.
- A Monster's Level cannot decrease below the minimum Level of its current Ascension Phase.
- If the calculated Penalty EXP exceeds the Monster's available EXP in its current Ascension Phase, the actual deduction is capped at the available EXP.

Actual Penalty EXP:

$$
\text{Actual Penalty EXP} = \min(\text{Penalty EXP}, \text{Current Ascension Phase EXP})
$$

Remaining EXP:

$$
\text{Remaining EXP} = \text{Current EXP} - \text{Actual Penalty EXP}
$$



