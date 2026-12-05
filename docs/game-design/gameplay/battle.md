# BATTLE DESIGN DOCUMENT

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
| **Victory Rewards** | • EXP Candy (Monster EXP Yield)<br>• Type Stone| • EXP Candy (Total EXP Yield)<br>• Gold | • EXP Candy (Total EXP Yield)<br>• Gold<br>• **Gym Badge**<br>• Gym-specific rewards | • EXP Candy (Total EXP Yield)<br>• Gold<br>• Boss-specific rewards <br>• Key Item|
| **Catch Rewards** | **Captured Monster** added to Team/Storage| *Not Applicable* | *Not Applicable* | *Not Applicable* |
| **Escape Penalties** | **No** | **Gold penalty**: Loses **5%** of current Gold| *Not Applicable* | *Not Applicable* |
| **Defeat Penalties** | **No** | **Gold penalty**: Loses **10%** of current Gold| • **Gold penalty**: Loses **20%** of current Gold<br>• **Level penalty**: All Monsters in `Player Team` lose **1 Levels** | • **Gold penalty**: Loses **30%** of current Gold<br>• **Level penalty**: All Monsters in `Player Team` lose **3 Levels** |

# 3. Battle Mechanics

Battle Mechanics define the rules governing Monster participation, temporary Battle data, Battle Stats, Status Conditions, Actions, Turns, and combat resolution.

3.3.1. Monster Participation System
A. Active Monster
Each side can have only one Active Monster on the battlefield at a time.
The Active Monster is the Monster currently participating in combat.
Only the Active Monster can perform Battle Actions.
The Active Monster can use Skills, switch out, or perform other permitted Actions.
The Active Monster remains on the battlefield until it switches out, is defeated, or the Battle ends.
B. Reserve Monster
All Monsters in a Team that are not currently Active are considered Reserve Monsters.
Reserve Monsters cannot perform Battle Actions.
Reserve Monsters retain their individual Battle States while outside the battlefield.
Reserve Monsters can become Active Monsters through a Switch Action.
Reserve Monsters do not recover HP automatically while in Reserve.
C. Defeated Monster
A Monster is considered defeated when its Battle Current HP reaches 0.
Defeated Monsters cannot perform Battle Actions.
Defeated Monsters cannot be selected as Active Monsters.
Defeated Monsters remain registered in their respective Teams until the Battle ends.
Defeated Monsters cannot be revived unless a specific Battle Mechanic explicitly allows it.
A defeated Monster does not permanently lose HP because Battle HP is isolated from Owned Monster data.
D. Monster Selection Restrictions
Players can only select Monsters belonging to their registered Player Team.
Players cannot select the current Active Monster as a replacement.
Players cannot select defeated Monsters.
When an Active Monster is defeated, its owner must select another available Monster if one exists.
If no available Monster remains, the corresponding side loses the Battle.
3.3.2. Monster Instance System

The Battle System distinguishes between two types of Monster instances:

Owned Monster: The permanent Monster owned by the Player.
Battle Monster: A temporary copy created specifically for a Battle.
A. Owned Monster

Owned Monsters represent the permanent Monster data stored in the Player's collection.

Owned Monster data includes:

Name.
Tier.
Type.
Species.
Habitat.
Level.
Ascension Phase.
Permanent Core Stats.
Critical Stats.
Unlocked Skills.
Equipped Species Skill.
Permanent progression data.

Rules:

Owned Monsters exist independently of Battle instances.
Owned Monster data is not directly modified by temporary Battle Effects.
Damage taken during Battle does not permanently reduce Owned Monster HP.
Temporary Battle Buffs, Debuffs, and Status Conditions do not modify permanent Monster data.
Owned Monster data can only be changed by designated permanent progression systems or explicit Battle Result processing.
B. Battle Monster

Battle Monsters are temporary copies of Owned Monsters created at the beginning of each Battle.

Rules:

The system creates one Battle Monster instance for every Monster in the Player Team.
Each Battle Monster inherits the corresponding Owned Monster's permanent attributes.
Battle Monsters have independent Battle States.
All combat-related modifications are stored exclusively in their respective Battle Monster instances.
Battle Monster instances are destroyed when the Battle ends.
C. Battle Instance Initialization

Each Player Battle Monster inherits the following data:

Attribute	Initialization
Name	Copy from Owned Monster
Tier	Copy from Owned Monster
Type	Copy from Owned Monster
Species	Copy from Owned Monster
Level	Copy from Owned Monster
Ascension Phase	Copy from Owned Monster
Base Stats	Copy from Owned Monster
Unlocked Skills	Copy from Owned Monster
Equipped Species Skill	Copy from Owned Monster
Max HP	Calculate from permanent HP
Current HP	Set to 100% Max HP
ATK	Copy permanent ATK
DEF	Copy permanent DEF
SPD	Copy permanent SPD
CR	Copy permanent CR
CD	Copy permanent CD
Skill Cooldowns	Initialize according to Skill Cooldown Rules
Stat Buffs	None
Stat Debuffs	None
Status Conditions	None

Enemy Battle Monsters are initialized according to their designated Enemy configuration.

D. Battle Instance Isolation
Battle HP is independent of Owned Monster HP.
Battle Stats are independent of permanent Stats.
Healing only affects the corresponding Battle Monster.
Damage only affects the corresponding Battle Monster.
Stat Buffs and Debuffs only affect Battle Stats.
Status Conditions only affect the Battle Monster.
Skill Cooldowns are tracked independently within each Battle Monster.
Switching does not transfer Battle State between Monsters.
Temporary Battle data is never transferred to Owned Monsters.
3.3.3. Battle Stats System
A. Permanent Stats

Permanent Stats are calculated according to the Monster Stat Formulas defined in Section 2.3.1.

They consist of:

HP.
ATK.
DEF.
SPD.
CR.
CD.

Permanent Stats serve as the baseline for Battle Stats.

B. Battle Stats

Battle Stats represent the current combat attributes of a Battle Monster.

They consist of:

Max HP.
Current HP.
ATK.
DEF.
SPD.
CR.
CD.

Battle Stats can be temporarily modified by Stat Buffs, Stat Debuffs, and designated Battle Effects.

C. Battle Stat Calculation

For ATK, DEF, and SPD:

Battle Stat = Floor(Permanent Stat × (1 + Total Buff Percentage - Total Debuff Percentage))

Where:

Permanent Stat: Original permanent Stat inherited from the Owned Monster.
Total Buff Percentage: Sum of applicable Stat Buff percentages.
Total Debuff Percentage: Sum of applicable Stat Debuff percentages.

Example:

A Monster has:

Permanent ATK: 100.
ATK Buff: +30%.
ATK Debuff: -20%.

Battle ATK:

100 × (1 + 0.30 - 0.20) = 110

Its current Battle ATK becomes 110.

D. Critical Stats
CR and CD are inherited from the Monster's permanent Critical Stats.
Critical Stats do not scale with Monster Level.
Critical Stats are determined by Ascension Phase according to Section 2.3.1.4.
Critical Stats can only be temporarily modified by designated Battle Effects.
Temporary Critical Stat modifications do not change the Monster's permanent CR or CD.
E. HP Management
Max HP is calculated from the Monster's permanent HP Stat.
Current HP represents the Monster's remaining HP during Battle.
Current HP cannot exceed the current Max HP.
Current HP cannot fall below 0.
Healing cannot restore HP beyond Max HP.
When Current HP reaches 0, the Monster is immediately defeated.
F. Max HP Modification
Max HP can be temporarily increased or decreased by designated Effects.
When Max HP decreases below Current HP, Current HP is immediately reduced to the new Max HP.
When Max HP increases, Current HP does not automatically increase.
Additional HP can only be granted when explicitly specified by the Effect.
When a Max HP modification expires, Max HP is recalculated.
Current HP is adjusted if it exceeds the recalculated Max HP.
3.3.4. Stat Modification System

Stat Modifications consist of Stat Buffs and Stat Debuffs applied through Skills or special Battle Mechanics.

A. Stat Buffs
Stat Buffs temporarily increase the specified Battle Stat.
Each Stat Buff must define its target Stat, Value, Chance, and Duration.
Stat Buffs only affect their designated Battle Monster.
Stat Buffs do not modify permanent Stats.
B. Stat Debuffs
Stat Debuffs temporarily decrease the specified Battle Stat.
Each Stat Debuff must define its target Stat, Value, Chance, and Duration.
Stat Debuffs only affect their designated Battle Monster.
Stat Debuffs do not modify permanent Stats.
C. Stacking Rules
Different Stat Modifiers can coexist.
Multiple Buffs and Debuffs affecting the same Stat are combined according to the Battle Stat Calculation Formula.
Unless otherwise specified, identical Stat Modifiers do not stack their effects.
Reapplying an existing identical Modifier follows its designated Refresh or Replacement Rule.
A Stat Modifier is removed when its Duration reaches 0.
A Stat Modifier is removed immediately when successfully cleansed or dispelled.
D. Duration Rules
Duration 0: Instant Effect.
Duration greater than 0: Temporary Effect.
Duration -1: Permanent for the current Battle until removed or the Battle ends.

Temporary Stat Modifiers follow the Effect Duration Processing Rules defined in Section 2.3.2.8.

3.3.5. Status Condition System

Status Conditions represent temporary negative or restrictive Battle States applied to Battle Monsters.

Unlike Stat Buffs and Debuffs, Status Conditions are tracked independently.

A. Status Condition Examples
Status Condition	Description
Burn	Receives Damage over Time.
Poison	Receives Damage over Time.
Stun	Cannot perform Actions.
Freeze	Cannot perform Actions.
Silence	Cannot use designated Skills.
Sleep	Cannot perform Actions until removed or the condition ends.

The exact behavior of each Status Condition must be defined in its respective Status Condition specification.

B. Application Rules
Status Conditions can only be applied through designated Skill Effects or Battle Mechanics.
Each Status Condition must define its Duration and relevant parameters.
Status Conditions follow the Accuracy and Chance Rules of their corresponding Effects.
Self-targeted Status Conditions bypass Accuracy Checks.
Enemy-targeted Status Conditions require a successful Accuracy Check before their Chance Check.
C. Processing Rules
Each Status Condition follows its designated processing timing.
Periodic Damage and Healing are processed at their designated timing.
Duration decreases according to the Status Condition's Duration Rules.
A Status Condition is removed when its Duration reaches 0.
A Status Condition can be removed by applicable Cleanse Effects.
D. Stacking Rules
Each Status Condition must define its own Stacking Rule.
Unless otherwise specified, identical Status Conditions cannot stack their effects.
Reapplying an existing Status Condition follows its designated Refresh or Replacement Rule.
Different Status Conditions can coexist on the same Monster unless explicitly prohibited.
E. Battle Restriction Rules
A Monster affected by a restrictive Status Condition cannot perform Actions prohibited by that condition.
Status Conditions do not prevent forced switching unless explicitly specified.
A defeated Monster cannot act regardless of its current Status Conditions.
3.3.6. Battle Action System

Battle Actions define the available operations that a Player or Enemy can perform during combat.

A. Action Selection
Each side can select one voluntary Battle Action per Turn.
The selected Action is performed by the current Active Monster or its controlling Trainer.
An Action must satisfy all applicable Battle Restrictions.
A Monster cannot perform multiple Skills in the same Turn.
A Monster cannot perform an Action if it is defeated.
Restrictive Status Conditions can prevent specific Actions.
B. Available Actions
Action	Description	Availability
Use Skill	Use an available Skill against the opponent or designated target.	All Battle Types
Switch Monster	Replace the current Active Monster with a Reserve Monster.	All Battle Types
Catch Monster	Attempt to capture the Wild Enemy Monster.	Wild only
Run	Attempt to escape from the Battle.	Wild, NPC
C. Action Restrictions
Only one voluntary Action can be performed by each side per Turn.
Forced Switching does not consume a voluntary Action.
An Action cannot be performed if its requirements are not satisfied.
Actions can be canceled if the acting Monster is defeated before execution.
Actions can be prevented by applicable Status Conditions.
3.3.7. Turn-Based Combat System

Battle uses a Turn-Based Combat structure.

Each Turn consists of the following phases:

Action Selection.
Action Priority Calculation.
Action Execution.
Damage Resolution.
Effect Resolution.
Defeat Check.
Forced Switching.
End-of-Turn Processing.
Battle End Check.
Next Turn.
A. Action Selection Phase
Both sides select their Actions.
Each side can select only one voluntary Action.
The selected Actions are temporarily stored until execution.
The system validates all selected Actions.
B. Action Execution Phase
Actions are executed according to their Priority.
When Actions have equal Priority, the Active Monsters' SPD determines the execution order.
Actions are resolved individually.
The system checks whether the acting Monster remains eligible to execute its selected Action.
C. End-of-Turn Processing Phase

At the end of each Turn:

Process ongoing Damage-over-Time Effects.
Process ongoing Healing Effects.
Decrease Skill Cooldowns of Active Monsters by 1.
Decrease applicable temporary Effect Durations by 1.
Decrease applicable Status Condition Durations by 1.
Remove expired Effects.
Remove expired Status Conditions.
Recalculate affected Battle Stats.
Check all Monsters for defeat.

Reserve Rules:

Skill Cooldowns do not decrease while a Monster is in Reserve.
Turn-based Effect Durations do not decrease while a Monster is in Reserve unless explicitly specified.
Status Condition Durations do not decrease while a Monster is in Reserve unless explicitly specified.
3.3.8. Action Priority System

Action Priority determines the order in which selected Actions are executed.

A. Action Priority Table
Action	Priority
Switch Monster	3
Catch Monster	2
Run	2
Use Skill	1
B. Priority Rules
Higher Priority Actions execute before lower Priority Actions.
When Actions have equal Priority, the Active Monster with higher SPD acts first.
When SPD is equal, execution order is determined randomly.
Switching occurs before lower-priority Actions.
If an Action's target is no longer valid when execution begins, that Action is canceled.
If an Active Monster is defeated before its selected Action executes, its Action is canceled.
3.3.9. Skill Execution System

Skill execution follows the Skill Rules defined in Section 2.3.2.

A. Skill Availability
A Monster can only use Skills that are unlocked and assigned to its available Skill Slots.
The selected Skill must have a Cooldown of 0.
The Monster must not be prevented from using that Skill by a Status Condition.
Basic Attacks are always available unless the Monster is prevented from acting.
B. Skill Execution Sequence

When a Skill is executed:

Validate Skill availability.
Validate the acting Monster's Battle State.
Process Self-targeted Effects.
Perform Accuracy Check when required.
Resolve Direct Damage if the Skill hits.
Resolve Enemy-targeted Effects if the Accuracy Check succeeds.
Apply Skill Cooldown.
Check for defeat.
C. Accuracy Rules
Basic Attacks always have 100% Accuracy.
Other Skills use their designated Accuracy.
Self-targeted Effects bypass Accuracy Checks.
Direct Damage requires a successful Accuracy Check.
Enemy-targeted Effects require a successful Accuracy Check.
When a Skill misses, no Direct Damage is dealt and all Enemy-targeted Effects are skipped.
Each Effect performs its own independent Chance Check.
D. Cooldown Rules
Basic Attacks always have a Cooldown of 0.
Signature Skills and Species Skills have their designated Cooldowns.
Signature Skills and Species Skills start each Battle with their full initial Cooldown.
Cooldowns decrease by 1 at the end of each Turn while the Monster is Active.
Cooldowns do not decrease while the Monster is in Reserve.
Cooldowns cannot decrease below 0.
All Cooldowns are reset after Battle ends.
3.3.10. Combat Resolution System
A. Damage Calculation
Direct Damage is calculated using the Skill's DMG Multiplier and the user's current Battle ATK.
Damage calculation uses the target's current Battle DEF.
Critical Hits use the user's current CR and CD.
Applicable Damage Modifiers are applied.
Final Damage is deducted from the target's Current HP.
Current HP cannot fall below 0.
A Monster reaching 0 HP is immediately defeated.

The exact Damage Formula is defined in the Combat Damage Formula.

B. Critical Hit
Critical Hit probability is determined by the attacker's current CR.
Critical Damage is determined by the attacker's current CD.
Temporary Battle Effects can modify CR and CD when explicitly specified.
Critical Stats are not modified by Monster Level.
C. Effect Resolution

Effects are resolved according to Section 2.3.2.8.

Self-targeted Effects trigger before Damage Calculation.
Enemy-targeted Effects trigger after Damage Calculation.
Each Effect performs an independent Chance Check.
Effects are applied only when their Chance Check succeeds.
Effects follow their designated Target, Value, and Duration.
Basic Attacks cannot apply additional Effects.
D. Healing
Healing restores the target's Current HP.
Healing cannot restore HP beyond Max HP.
Healing is processed according to the Effect's designated Value.
Healing cannot revive a defeated Monster unless explicitly permitted by a specific Battle Mechanic.
E. Recoil
Recoil Damage is applied according to its designated Effect Value.
Recoil affects the Monster specified by the Effect Target.
Recoil can cause the acting Monster to become defeated.
Recoil does not permanently reduce Owned Monster HP.
F. Defeat Resolution
A Monster is defeated immediately when its Current HP reaches 0.
Defeated Monsters cannot perform subsequent Actions.
Defeated Monsters cannot be selected as Active Monsters.
The system checks whether a replacement Monster is available.
If a replacement exists, Forced Switching is initiated.
If no replacement exists, the corresponding side loses the Battle.
3.3.11. Monster Switching System

Switching allows a Player or Enemy Trainer to replace their current Active Monster with an available Reserve Monster.

A. Voluntary Switching
Switching consumes one voluntary Action.
The incoming Monster must belong to the same Team.
The incoming Monster must not be defeated.
Players cannot switch to their current Active Monster.
The incoming Monster becomes Active immediately after the Switch Action executes.
The incoming Monster cannot perform another Action during the same Turn.
Switching does not restore HP or reset Skill Cooldowns.
B. Battle State Retention

When a Monster switches out:

Its Current HP is retained.
Its Skill Cooldowns are retained.
Its Stat Buffs are retained.
Its Stat Debuffs are retained.
Its Status Conditions are retained.
Its Battle State remains unchanged while in Reserve, except for explicitly defined Effects.

When a Monster switches back in:

It resumes its previous Battle State.
Its Current HP remains unchanged.
Its Skill Cooldowns resume decreasing at the end of subsequent Turns.
Its temporary Effects continue according to their Duration Rules.
C. Forced Switching
Forced Switching occurs when an Active Monster is defeated.
Forced Switching does not consume a voluntary Action.
The defeated Monster is removed from the Active position.
Its owner must select an available Reserve Monster.
The selected Monster becomes the new Active Monster.
The replacement Monster cannot perform an Action during the same Turn unless explicitly permitted by a special Battle Mechanic.
If no available Monster remains, the corresponding side loses the Battle.
3.4. Battle Flow

Battle Flow defines the complete sequence of events from Battle initialization to Battle termination.

3.4.1. Battle Initialization

Before a Battle begins, the system must:

Validate the Player Team.
Load the Player Team configuration.
Load the Enemy Team configuration.
Validate the Battle Type.
Apply Battle-specific Rules.
Create temporary Battle Monster instances.
Initialize Battle Stats.
Initialize Skill Cooldowns.
Clear temporary Stat Buffs and Debuffs.
Clear Status Conditions.
Initialize the Battle Environment.
Enter Starter Selection.
3.4.2. Starter Selection
Players must select their initial Active Monster before the Battle begins.
The selected Monster must belong to the Player Team.
The selected Monster must not be defeated.
The Enemy selects its initial Active Monster according to its Battle configuration.
The Battle begins after both sides have selected their initial Monsters.
3.4.3. Battle Start

When the Battle starts:

Both sides have one Active Monster.
All other Monsters are placed in Reserve.
The initial Battle State is finalized.
All Skill Cooldowns follow their Initial Cooldown Rules.
The Turn-Based Combat System becomes active.
The first Turn begins.
3.4.4. Turn Execution

Each Turn follows this sequence:

Both sides select their Actions.
The system validates the selected Actions.
The system calculates Action Priority.
Actions are executed in the determined order.
Damage and Effects are resolved.
Defeated Monsters are identified.
Forced Switching is performed when necessary.
End-of-Turn Effects and Cooldowns are processed.
Battle End Conditions are checked.
The next Turn begins if the Battle continues.
3.4.5. Battle End Check

The system checks Battle End Conditions after each completed Action when necessary and again during End-of-Turn Processing.

A Battle ends immediately when:

All Enemy Monsters are defeated.
All Player Monsters are defeated.
A successful Run terminates the Battle.
A successful Catch terminates the Wild Battle.
A designated Boss Victory or Defeat Condition is satisfied.
3.4.6. Battle Termination

When a Battle terminates:

No further Battle Actions can be performed.
All remaining Action Selections are canceled.
The Battle Result is determined.
Rewards or Penalties are calculated.
Post-Battle Processing begins.
3.5. Battle Results

A Battle can terminate with one of four Results:

Victory
Defeat
Escape
Capture
3.5.1. Victory

The Player achieves Victory when all Monsters in the Enemy Team have been defeated.

Rules:

All Enemy Monsters must reach 0 HP.
No available Enemy replacement Monster can remain.
A successful Victory triggers the Reward Distribution System.
Victory does not impose Gold or Level penalties.
3.5.2. Defeat

The Player suffers Defeat when all Monsters in the Player Team have been defeated.

Rules:

All Player Monsters must reach 0 Battle HP.
No available Player replacement Monster can remain.
Defeat triggers the applicable Penalty System.
No Victory rewards are distributed.
3.5.3. Escape

Escape occurs when the Player successfully uses the Run Action.

Rules:

Escape is only available in Wild and NPC Battles.
A successful Run immediately terminates the Battle.
Wild Escape has no penalties.
NPC Escape applies the designated Gold penalty.
Escape does not grant Victory rewards.
3.5.4. Capture

Capture occurs when the Player successfully catches a Wild Monster.

Rules:

Capture is only available in Wild Battles.
A successful Catch immediately terminates the Battle.
The captured Monster is added to the Player's Monster Storage or Collection.
The captured Monster becomes an Owned Monster.
Capture is a separate Battle Result from Victory.
Capture does not grant Victory rewards unless explicitly specified by another system.
3.6. Rewards & Penalties
3.6.1. EXP Yield

Each Enemy Monster has an EXP Yield value that determines its contribution to Battle EXP Rewards.

Proposed EXP Yield Formula:

EXP Yield = Base EXP × TM × Level Multiplier

Where:

Base EXP: Base EXP Yield assigned to the Monster.
TM: Monster's Tier Multiplier.
Level Multiplier: Level-based EXP scaling.

Level Multiplier:

Level Multiplier = 1 + 0.05 × (L - 1)

Where:

L: Enemy Monster's Level.

The Base EXP value is defined by the game's EXP Yield configuration.

3.6.2. Total EXP Yield

Total EXP Yield is the sum of EXP Yield from all defeated Enemy Monsters.

Total EXP Yield = Σ EXP Yield(i)

Where:

n: Number of defeated Enemy Monsters.
EXP Yield(i): EXP Yield of each defeated Enemy Monster.

Rules:

Only defeated Enemy Monsters contribute to Total EXP Yield.
Undefeated Enemy Monsters do not contribute EXP Yield.
EXP Yield is calculated individually for each defeated Monster.
Total EXP Yield is calculated before EXP Candy conversion.
3.6.3. EXP Candy Conversion

EXP Candy is awarded based on Total EXP Yield.

Conversion Rate:

1 EXP Candy = 1,000 EXP Yield.

To preserve leftover EXP Yield between Battles, the system maintains a Player EXP Yield Remainder.

Total Candy EXP = Previous Remainder + Total EXP Yield

Candy Reward = Floor(Total Candy EXP / 1,000)

New Remainder = Total Candy EXP Modulo 1,000

Example:

Battle	EXP Yield	Candy Reward	Remaining EXP
Battle 1	650	0	650
Battle 2	500	1	150
Battle 3	900	1	50
Battle 4	450	0	500

Rules:

EXP Yield Remainder is retained between Battles.
EXP Yield Remainder is shared across Battle Types.
EXP Candy is distributed directly to the Player's Inventory.
EXP Candy is not automatically distributed among Monsters.
Players manually feed EXP Candy to their Monsters through the Monster Progression System.
EXP Candy conversion only occurs when the Battle Result qualifies for EXP rewards.
3.6.4. Victory Rewards
Reward	Wild	NPC	Gym	Boss
EXP Candy	Yes	Yes	Yes	Yes
Gold	No	Yes	Yes	Yes
Type Stone	Drop Table	Drop Table	Drop Table	Drop Table
Species Shard	Drop Table	Drop Table	Drop Table	Drop Table
Special Rewards	Optional	Optional	Gym Rewards	Boss Rewards

Rules:

Rewards are distributed only upon Victory.
Escape and Defeat provide no Victory rewards.
EXP Candy is calculated from Total EXP Yield.
Gold rewards are determined by Battle Type and Enemy configuration.
Material rewards follow their respective Drop Tables.
Special rewards follow their designated reward configuration.
Successful Capture does not count as Victory for reward calculation unless explicitly specified.
3.6.5. Gold Penalties

Gold Penalties apply to NPC, Gym, and Boss Battles.

Battle Type	Defeat	Escape
Wild	None	None
NPC	Yes	Yes
Gym	Yes	Not Available
Boss	Yes	Not Available

Rules:

Gold Penalties are determined by the Battle configuration.
The system cannot deduct more Gold than the Player currently owns.
Gold Penalties are applied after Defeat or Escape.
Victory does not incur Gold Penalties.
3.6.6. Level Penalties

Level Penalties apply to Gym and Boss Battles when the Player loses.

Rules:

All Owned Monsters registered in the Player Team before the Battle are affected.
Each affected Monster loses the designated number of Levels.
The designated penalty ranges from 1–3 Levels.
Level cannot decrease below Level 1.
Ascension Phase does not decrease.
Learned Skills and equipped Species Skills remain unchanged.
Permanent Core Stats are recalculated after Level reduction.
Critical Stats remain unchanged because they depend on Ascension Phase rather than Level.
Reserve Monsters are affected equally with Active Monsters.
Monsters that were defeated during Battle are also affected.

Example:

A Gym Battle applies a 2-Level penalty.

Monster	Before	After
Monster A	Lv. 50	Lv. 48
Monster B	Lv. 40	Lv. 38
Monster C	Lv. 25	Lv. 23

The penalty applies to the entire registered Player Team, not only Monsters that participated directly in combat.

3.7. Post-Battle Processing

Post-Battle Processing restores the Player's Monsters to their normal out-of-combat state and clears all temporary Battle data.

This process applies to every Battle Result:

Victory.
Defeat.
Escape.
Capture.
3.7.1. Reward and Penalty Processing
Determine the final Battle Result.
Distribute applicable Victory Rewards.
Apply Gold Penalties when applicable.
Apply Level Penalties when applicable.
Recalculate permanent Stats if Levels have changed.
Update Monster Collection if a Monster was successfully captured.
3.7.2. HP Restoration

After every Battle, all Owned Monsters registered in the Player Team are automatically restored to 100% Max HP.

Rules:

All Player Monsters are restored to 100% Max HP.
Applies to Active Monsters and Reserve Monsters.
Applies to defeated and undefeated Monsters.
Applies to all Battle Types.
Applies regardless of Victory, Defeat, Escape, or Capture.
HP restoration is free.
HP restoration does not consume Gold, Items, or other resources.
HP restoration occurs after Level Penalties have been applied.
Monsters are restored according to their updated Max HP.
3.7.3. Battle Effect Cleanup

After Battle ends:

All temporary Status Conditions are removed.
All temporary Stat Buffs are removed.
All temporary Stat Debuffs are removed.
All Battle-specific Effects are cleared.
All Skill Cooldowns are reset to 0.
All temporary Battle restrictions are removed.
3.7.4. Battle Instance Destruction

After all applicable Battle Results, Rewards, and Penalties have been processed:

All temporary Battle Monster instances are destroyed.
All temporary Battle Stats are discarded.
All temporary HP values are discarded.
All temporary Stat Buffs and Debuffs are discarded.
All temporary Status Conditions are discarded.
All temporary Skill Cooldowns are discarded.
All temporary Battle data is cleared.

Only permanent changes explicitly applied by the Battle Result and Progression Systems are retained.

3.7.5. Post-Battle Processing Sequence

The system processes Battle termination in the following order:

Determine the final Battle Result.
Calculate and distribute applicable Victory Rewards.
Apply Gold Penalties if applicable.
Apply Level Penalties if applicable.
Recalculate permanent Stats after Level changes.
Update captured Monsters if applicable.
Clear all temporary Battle Effects.
Reset Skill Cooldowns.
Restore all Owned Monsters in the Player Team to 100% Max HP.
Destroy temporary Battle Monster instances.
Clear all remaining Battle data.
Return the Player to Exploration.

Important Rules:

HP Restoration always occurs after Level Penalties.
HP Restoration applies regardless of the final Battle Result.
Monsters always return with full HP.
Temporary Battle Effects never persist outside combat.
Permanent progression and collection data remain intact except for explicitly designated Rewards and Penalties.
3.8. Battle System Rules Summary
System	Rule
Player Team Size	1–6 Monsters
Enemy Team Size	1–6 Monsters
Wild Enemy Team	Exactly 1 Monster
Active Monsters	1 per side
Reserve Monsters	Remaining Team Members
Battle Monster	Temporary copy of Owned Monster
Battle Format	Turn-Based
Voluntary Actions	1 per side per Turn
Switch Monster	Consumes 1 Action
Forced Switch	Free
Catch Monster	Wild Battle only
Run	Wild and NPC only
Wild Defeat	No Penalty
NPC Defeat	Gold Penalty
Gym Defeat	Gold + 1–3 Level Penalty
Boss Defeat	Gold + 1–3 Level Penalty
Permanent Stats	Unchanged by temporary Battle Effects
Battle Stats	Modified by Buffs and Debuffs
Status Conditions	Temporary Battle States
EXP Rewards	EXP Candy
EXP Conversion	1 Candy = 1,000 EXP Yield
HP Before Battle	100% Max HP
HP After Battle	100% Max HP
Status After Battle	All temporary Effects cleared
Cooldowns After Battle	Reset to 0
Battle Progression	EXP Candy-based Monster Leveling