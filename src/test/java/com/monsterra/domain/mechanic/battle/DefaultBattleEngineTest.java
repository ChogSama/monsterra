package com.monsterra.domain.mechanic.battle;

import com.monsterra.domain.exception.BattleException;
import com.monsterra.domain.exception.InvalidActionException;
import com.monsterra.domain.mechanic.battle.ai.BattleAI;
import com.monsterra.domain.mechanic.battle.ai.BattleSnapshot;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleState;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.SkillCategory;
import com.monsterra.domain.model.monster.SkillEffect;
import com.monsterra.domain.model.monster.SkillEffectCategory;
import com.monsterra.domain.model.monster.SkillEffectModifier;
import com.monsterra.domain.model.monster.SkillEffectTarget;
import com.monsterra.domain.model.monster.SkillSlot;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultBattleEngineTest {

    private DefaultBattleEngine engine;
    private Skill strongFire;
    private Skill enemyHit;
    private Monster pMon1;
    private Monster pMon2;
    private Monster wildWeak;
    private Trainer player;

    @BeforeEach
    void setUp() {
        Random fixedRandom = new Random(12345L);
        engine = new DefaultBattleEngine(
                new BattleRulePolicy(),
                new InMemoryItemResolver(),
                new StandardDamageCalculator((a, d, s) -> true, fixedRandom, 0.0),
                new DefaultTurnOrderResolver(fixedRandom),
                new StandardCaptureCalculator(fixedRandom),
                new StandardRunCalculator(fixedRandom),
                new StatusEffectProcessor(fixedRandom),
                new DefaultCaptureHandler(),
                null
        );

        strongFire = new Skill("inferno", "Inferno", Type.FIRE, 120, 100, "");
        enemyHit = new Skill("bite", "Bite", Type.WATER, 40, 100, "");

        Species fireSp = new Species("sp_f", "Pyro", new Stats(100, 120, 60, 100), List.of(Type.FIRE));
        Species grassSp = new Species("sp_g", "Leafy", new Stats(40, 30, 30, 30), List.of(Type.GRASS));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(100, 70, 60, 70), List.of(Type.WATER));

        pMon1 = new Monster("p-1", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(strongFire));
        pMon2 = new Monster("p-2", waterSp, "Aqua", 15, 0, waterSp.getBaseStats(), List.of(enemyHit));
        wildWeak = new Monster("w-1", grassSp, "Leafy", 5, 0, grassSp.getBaseStats(), List.of(
                new Skill("vine", "Vine", Type.GRASS, 30, 100, "")
        ));

        Inventory inv = new Inventory();
        inv.addItem("potion", 2);
        inv.addItem("master_orb", 1);

        player = new Trainer("tr-p", "Hero", new Team(List.of(pMon1, pMon2)), null, inv, 0, null);
    }

    @Test
    void battleMonstersAreTemporaryCopiesOfOwnedMonsters() {
        Skill ownedSkill = new Skill("copy-probe", "Copy Probe", Type.FIRE, 50, 100, "",
                SkillSlot.SIGNATURE_SKILL, SkillCategory.ATTACK, 2);
        ownedSkill.setCooldown(1);
        Monster ownedMonster = new Monster("p-copy", pMon1.getSpecies(), "Pyro", 20, 0,
                pMon1.getStats(), List.of(ownedSkill));
        ownedMonster.setCurrentHp(25);
        ownedMonster.setStatusEffect(StatusEffect.BURN);
        Trainer owner = new Trainer("tr-copy", "Hero", new Team(List.of(ownedMonster)), null,
                player.getInventory(), 0, null);

        Battle battle = Battle.createWildBattle("b-copy", owner, wildWeak);
        Monster battleMonster = battle.getPlayerActiveMonster();

        assertNotSame(ownedMonster, battleMonster);
        assertEquals(ownedMonster.getSpecies().getName(), battleMonster.getSpecies().getName());
        assertEquals(ownedMonster.getSpecies().getTier(), battleMonster.getSpecies().getTier());
        assertEquals(ownedMonster.getStats(), battleMonster.getStats());
        assertEquals(ownedMonster.getSkills().getFirst().getId(), battleMonster.getSkills().getFirst().getId());
        assertNotSame(ownedMonster.getSkills().getFirst(), battleMonster.getSkills().getFirst());
        assertEquals(25, battleMonster.getCurrentHp()); // HP carries into the fight, no free heal
        assertEquals(StatusEffect.NONE, battleMonster.getStatusEffect());

        battleMonster.takeDamage(10);
        battleMonster.getSkills().getFirst().setCooldown(0);
        battleMonster.setStatusEffect(StatusEffect.POISON);

        assertEquals(25, ownedMonster.getCurrentHp());
        assertEquals(1, ownedMonster.getSkills().getFirst().getCooldown());
        assertEquals(StatusEffect.BURN, ownedMonster.getStatusEffect());
    }

    @Test
    void instantStatusEffectBlocksTheCurrentActionWithoutPersisting() {
        Skill stun = new Skill(
                "stun_pulse", "Stun Pulse", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(new SkillEffect(
                        SkillEffectCategory.STATUS_CONDITION,
                        SkillEffectModifier.STUN,
                        SkillEffectTarget.ENEMY,
                        100,
                        0,
                        0
                ))
        );
        Monster playerMonster = new Monster("effect-player", pMon1.getSpecies(), "Pyro", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(stun));
        Trainer effectPlayer = new Trainer("effect-trainer", "Effect User",
                new Team(List.of(playerMonster)), null, new Inventory(), 0, null);
        Monster target = new Monster("effect-wild", wildWeak.getSpecies(), "Leafy", 5, 0,
                wildWeak.getSpecies().getBaseStats(), List.of(enemyHit));
        Battle battle = Battle.createWildBattle("b-effect", effectPlayer, target);
        engine.startBattle(battle);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("effect-player", "effect-wild", "stun_pulse"),
                BattleAction.createSkillAction("effect-wild", "effect-player", "bite")
        );

        assertEquals(100, battle.getPlayerActiveMonster().getCurrentHp());
        assertFalse(battle.getEnemyActiveMonster().hasStatusEffect(StatusEffect.STUN));
        assertEquals(0, battle.getPlayerActiveMonster().getSkills().getFirst().getCooldown());
        assertTrue(result.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(DefaultBattleEngine.EVENT_ACTION_BLOCKED)));
    }

    @Test
    void supportSelfHealUsesMaxHpPercentageAndBypassesAccuracy() {
        Skill heal = new Skill(
                "healing_wave", "Healing Wave", Type.FIRE, 0, 80, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(new SkillEffect(
                        SkillEffectCategory.HEAL,
                        SkillEffectModifier.HP,
                        SkillEffectTarget.SELF,
                        100,
                        20,
                        0
                ))
        );
        Monster playerMonster = new Monster("healer", pMon1.getSpecies(), "Healer", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(heal));
        Trainer healer = new Trainer("healer-trainer", "Healer",
                new Team(List.of(playerMonster)), null, new Inventory(), 0, null);
        Battle battle = Battle.createWildBattle("b-heal", healer, wildWeak);
        engine.startBattle(battle);
        battle.getPlayerActiveMonster().setCurrentHp(50);
        battle.getEnemyActiveMonster().setStatusEffect(StatusEffect.SLEEP);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("healer", battle.getEnemyActiveMonster().getId(), "healing_wave"),
                BattleAction.createSkillAction("w-1", "healer", "bite")
        );

        assertEquals(70, battle.getPlayerActiveMonster().getCurrentHp());
        assertTrue(result.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(BattleEvent.TYPE_HEAL)));
    }

    @Test
    void maxHpBuffScalesRegenerationAndExpiresAtEndOfTurn() {
        Skill buffAndRegenerate = new Skill(
                "vitality", "Vitality", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(
                        new SkillEffect(SkillEffectCategory.STAT_BUFF, SkillEffectModifier.MAX_HP,
                                SkillEffectTarget.SELF, 100, 20, 1),
                        new SkillEffect(SkillEffectCategory.STATUS_CONDITION, SkillEffectModifier.REGENERATION,
                                SkillEffectTarget.SELF, 100, 50, 1)
                )
        );
        Monster owner = new Monster("vitality-user", pMon1.getSpecies(), "Vitality", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(buffAndRegenerate));
        Trainer trainer = new Trainer("vitality-trainer", "Vitality User",
                new Team(List.of(owner)), null, new Inventory(), 0, null);
        Battle battle = Battle.createWildBattle("b-vitality", trainer, wildWeak);
        engine.startBattle(battle);
        battle.getPlayerActiveMonster().setCurrentHp(50);
        battle.getEnemyActiveMonster().setStatusEffect(StatusEffect.SLEEP);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("vitality-user", "w-1", "vitality"),
                BattleAction.createSkillAction("w-1", "vitality-user", "vine")
        );

        assertTrue(result.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(BattleEvent.TYPE_HEAL)
                        && event.getDescription().contains("restored 50 HP")));
        assertEquals(100, battle.getPlayerActiveMonster().getCurrentHp());
        assertEquals(100, owner.getCurrentHp());
    }

    @Test
    void shieldAbsorbsIncomingDamageUntilItsDurationExpires() {
        Skill shield = new Skill(
                "guard", "Guard", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(new SkillEffect(SkillEffectCategory.SHIELD, SkillEffectModifier.SHIELD,
                        SkillEffectTarget.SELF, 100, 10, 1))
        );
        Skill weakAttack = new Skill("tap", "Tap", Type.FIRE, 1, 100, "A weak hit.");
        Monster owner = new Monster("shield-user", pMon1.getSpecies(), "Guard", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(shield, weakAttack));
        Trainer trainer = new Trainer("shield-trainer", "Guard User",
                new Team(List.of(owner)), null, new Inventory(), 0, null);
        Battle battle = Battle.createWildBattle("b-shield", trainer, wildWeak);
        engine.startBattle(battle);
        battle.getPlayerActiveMonster().setCurrentHp(50);

        BattleResult shieldedTurn = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("shield-user", "w-1", "guard"),
                BattleAction.createSkillAction("w-1", "shield-user", "vine")
        );

        assertEquals(50, battle.getPlayerActiveMonster().getCurrentHp());
        assertTrue(shieldedTurn.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(BattleEvent.TYPE_SHIELD_ABSORBED)));

        engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("shield-user", "w-1", "tap"),
                BattleAction.createSkillAction("w-1", "shield-user", "vine")
        );

        assertTrue(battle.getPlayerActiveMonster().getCurrentHp() < 50);
    }

    @Test
    void namedDamageEffectsApplyRecoilMaxHpDamageAndReflectDamage() {
        Skill effectsAttack = new Skill(
                "impact", "Impact", Type.FIRE, 1, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.ATTACK,
                0,
                List.of(
                        new SkillEffect(SkillEffectCategory.DAMAGE, SkillEffectModifier.HP,
                                SkillEffectTarget.SELF, 100, 25, 0, "Recoil"),
                        new SkillEffect(SkillEffectCategory.DAMAGE, SkillEffectModifier.HP,
                                SkillEffectTarget.ENEMY, 100, 25, 0, "Max HP Damage"),
                        new SkillEffect(SkillEffectCategory.DAMAGE, SkillEffectModifier.HP,
                                SkillEffectTarget.ENEMY, 100, 100, 0, "Reflect Damage")
                )
        );
        Monster owner = new Monster("impact-user", pMon1.getSpecies(), "Impact", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(effectsAttack));
        Trainer trainer = new Trainer("impact-trainer", "Impact User",
                new Team(List.of(owner)), null, new Inventory(), 0, null);
        Battle battle = Battle.createWildBattle("b-impact", trainer, wildWeak);
        engine.startBattle(battle);
        battle.getEnemyActiveMonster().setStatusEffect(StatusEffect.SLEEP);

        engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("impact-user", "w-1", "impact"),
                BattleAction.createSkillAction("w-1", "impact-user", "vine")
        );

        assertEquals(75, battle.getPlayerActiveMonster().getCurrentHp());
        assertEquals(28, battle.getEnemyActiveMonster().getCurrentHp());
    }

    @Test
    void fullCleanseRemovesNegativeStatusBeforeItsEndOfTurnTick() {
        Skill cleanse = new Skill(
                "full_cleanse", "Full Cleanse", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(
                        new SkillEffect(SkillEffectCategory.STAT_DEBUFF, SkillEffectModifier.ATK,
                                SkillEffectTarget.SELF, 100, 50, -1),
                        new SkillEffect(SkillEffectCategory.STATUS_CONDITION, SkillEffectModifier.BURN,
                                SkillEffectTarget.SELF, 100, 0, 1),
                        new SkillEffect(SkillEffectCategory.CLEANSE, SkillEffectModifier.ALL_NEGATIVE_EFFECTS,
                                SkillEffectTarget.SELF, 100, 0, 0)
                )
        );
        Monster owner = new Monster("cleanser", pMon1.getSpecies(), "Cleanser", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(cleanse));
        Trainer trainer = new Trainer("cleanser-trainer", "Cleanser",
                new Team(List.of(owner)), null, new Inventory(), 0, null);
        Battle battle = Battle.createWildBattle("b-cleanse", trainer, wildWeak);
        engine.startBattle(battle);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("cleanser", "w-1", "full_cleanse"),
                BattleAction.createSkillAction("w-1", "cleanser", "vine")
        );

        assertFalse(battle.getPlayerActiveMonster().hasStatusEffect(StatusEffect.BURN));
        assertFalse(result.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(BattleEvent.TYPE_DAMAGE_DEALT)
                        && event.getDescription().contains("BURN")));
    }

    @Test
    void positiveStatusDispelPreservesShieldButFullDispelRemovesIt() {
        Skill statusDispel = new Skill(
                "status_dispel", "Status Dispel", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(
                        new SkillEffect(SkillEffectCategory.STATUS_CONDITION, SkillEffectModifier.PROTECTION,
                                SkillEffectTarget.SELF, 100, 100, 2),
                        new SkillEffect(SkillEffectCategory.SHIELD, SkillEffectModifier.SHIELD,
                                SkillEffectTarget.SELF, 100, 10, 2),
                        new SkillEffect(SkillEffectCategory.DISPEL, SkillEffectModifier.POSITIVE_STATUS_CONDITIONS,
                                SkillEffectTarget.SELF, 100, 0, 0)
                )
        );
        Monster statusDispeller = new Monster("status-dispeller", pMon1.getSpecies(), "Status Dispel", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(statusDispel));
        Trainer statusTrainer = new Trainer("status-dispeller-trainer", "Status Dispel",
                new Team(List.of(statusDispeller)), null, new Inventory(), 0, null);
        Battle statusBattle = Battle.createWildBattle("b-status-dispel", statusTrainer, wildWeak);
        engine.startBattle(statusBattle);
        statusBattle.getPlayerActiveMonster().setCurrentHp(50);

        BattleResult statusResult = engine.resolveTurn(
                statusBattle,
                BattleAction.createSkillAction("status-dispeller", "w-1", "status_dispel"),
                BattleAction.createSkillAction("w-1", "status-dispeller", "vine")
        );

        assertFalse(statusBattle.getPlayerActiveMonster().hasStatusEffect(StatusEffect.PROTECTION));
        assertEquals(50, statusBattle.getPlayerActiveMonster().getCurrentHp());
        assertTrue(statusResult.getEvents().stream().anyMatch(event ->
                event.getEventType().equals(BattleEvent.TYPE_SHIELD_ABSORBED)));

        Skill fullDispel = new Skill(
                "full_dispel", "Full Dispel", Type.FIRE, 0, 100, "",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.SUPPORT,
                0,
                List.of(
                        new SkillEffect(SkillEffectCategory.SHIELD, SkillEffectModifier.SHIELD,
                                SkillEffectTarget.SELF, 100, 10, 2),
                        new SkillEffect(SkillEffectCategory.DISPEL, SkillEffectModifier.ALL_POSITIVE_EFFECTS,
                                SkillEffectTarget.SELF, 100, 0, 0)
                )
        );
        Monster fullDispeller = new Monster("full-dispeller", pMon1.getSpecies(), "Full Dispel", 10, 0,
                pMon1.getSpecies().getBaseStats(), List.of(fullDispel));
        Trainer fullTrainer = new Trainer("full-dispeller-trainer", "Full Dispel",
                new Team(List.of(fullDispeller)), null, new Inventory(), 0, null);
        Battle fullBattle = Battle.createWildBattle("b-full-dispel", fullTrainer, wildWeak);
        engine.startBattle(fullBattle);
        fullBattle.getPlayerActiveMonster().setCurrentHp(50);

        engine.resolveTurn(
                fullBattle,
                BattleAction.createSkillAction("full-dispeller", "w-1", "full_dispel"),
                BattleAction.createSkillAction("w-1", "full-dispeller", "vine")
        );

        assertTrue(fullBattle.getPlayerActiveMonster().getCurrentHp() < 50);
    }

    @Test
    void testWildBattleVictoryPreventsDefeatedEnemyFromAttacking() {
        Battle battle = Battle.createWildBattle("b-1", player, wildWeak);
        engine.startBattle(battle);

        BattleAction pAction = BattleAction.createSkillAction("p-1", "w-1", "inferno");
        BattleAction eAction = BattleAction.createSkillAction("w-1", "p-1", "vine");

        BattleResult result = engine.resolveTurn(battle, pAction, eAction);

        assertEquals(BattleState.FINISHED, result.getState());
        assertEquals(BattleOutcome.PLAYER_WIN, result.getOutcome());
        assertTrue(battle.getWildMonster().isFainted());
        assertFalse(wildWeak.isFainted());
        // Faster player knocked out wild monster before it could attack
        assertEquals(100, pMon1.getCurrentHp());
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_MONSTER_DEFEATED)));
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_WON)));

        // Idempotent getBattleResult and reject further turns
        assertEquals(BattleOutcome.PLAYER_WIN, engine.getBattleResult(battle).getOutcome());
        assertThrows(BattleException.class, () -> engine.resolveTurn(battle, pAction, eAction));
    }

    @Test
    void testRejectedPlayerActionDoesNotMutateState() {
        Battle battle = Battle.createWildBattle("b-2", player, wildWeak);
        engine.startBattle(battle);

        int initialCooldown = strongFire.getCooldown();
        int initialWildHp = wildWeak.getCurrentHp();
        int initialTurn = battle.getTurnNumber();

        BattleAction invalidSkill = BattleAction.createSkillAction("p-1", "w-1", "non_existent");
        BattleAction validEnemy = BattleAction.createSkillAction("w-1", "p-1", "vine");

        assertThrows(InvalidActionException.class, () -> engine.resolveTurn(battle, invalidSkill, validEnemy));

        assertEquals(initialCooldown, strongFire.getCooldown());
        assertEquals(initialWildHp, wildWeak.getCurrentHp());
        assertEquals(initialTurn, battle.getTurnNumber());
        assertEquals(BattleState.PLAYER_TURN, battle.getState());
    }

    @Test
    void testEscapeSuccessEndsWithEscapedOutcomeAndEvent() {
        Battle battle = Battle.createWildBattle("b-escape", player, wildWeak);
        engine.startBattle(battle);

        assertTrue(engine.getBattleResult(battle).getEvents().stream()
                .anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_STARTED)));

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createEscapeAction("p-1"),
                BattleAction.createSkillAction("w-1", "p-1", "vine")
        );

        assertEquals(BattleState.FINISHED, result.getState());
        assertEquals(BattleOutcome.ESCAPED, result.getOutcome());
        assertEquals(100, pMon1.getCurrentHp());
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_ESCAPE_ATTEMPTED)));
    }

    @Test
    void testCaptureSuccessAddsMonsterAndEndsWithCaptureOutcome() {
        Battle battle = Battle.createWildBattle("b-cap", player, wildWeak);
        engine.startBattle(battle);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createCatchAction("p-1", "w-1", "master_orb"),
                BattleAction.createSkillAction("w-1", "p-1", "vine")
        );

        assertEquals(BattleState.FINISHED, result.getState());
        assertEquals(BattleOutcome.CAPTURED, result.getOutcome());
        assertEquals(0, player.getInventory().getItemCount("master_orb"));
        assertTrue(player.getTeam().containsMonster(wildWeak));
        assertNotSame(battle.getWildMonster(), player.getTeam().findMonsterById(wildWeak.getId()).orElseThrow());
        assertEquals(wildWeak.getLevel(), player.getTeam().findMonsterById(wildWeak.getId()).orElseThrow().getLevel());
        assertFalse(wildWeak.isFainted());
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_MONSTER_CAPTURED)));
        assertFalse(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_WON)));
    }

    @Test
    void testForcedPlayerSwitchSkipsOpponentAttack() {
        Species strongWaterSp = new Species("sp_boss", "Tidal", new Stats(200, 180, 80, 150), List.of(Type.WATER));
        Skill hydro = new Skill("hydro", "Hydro", Type.WATER, 120, 100, "");
        Monster strongEnemy = new Monster("e-1", strongWaterSp, "Tidal", 30, 0, strongWaterSp.getBaseStats(), List.of(hydro));
        Trainer rival = new Trainer("tr-r", "Rival", new Team(List.of(strongEnemy)), null, null, 0, null);

        Battle battle = Battle.createTrainerBattle("b-force", BattleType.TRAINER, player, rival);
        engine.startBattle(battle);

        // Turn 1: Enemy knocks out pMon1
        BattleResult turn1 = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("p-1", "e-1", "inferno"),
                BattleAction.createSkillAction("e-1", "p-1", "hydro")
        );

        assertTrue(battle.getPlayerActiveMonster().isFainted());
        assertFalse(pMon1.isFainted());
        assertEquals(BattleState.PLAYER_TURN, turn1.getState());
        assertEquals(BattleOutcome.ONGOING, turn1.getOutcome());

        // Non-switch action must be rejected while active player monster is fainted
        assertThrows(InvalidActionException.class, () -> engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("p-1", "e-1", "inferno"),
                BattleAction.createSkillAction("e-1", "p-1", "hydro")
        ));

        // Turn 2: Forced switch to pMon2 succeeds and enemy does NOT attack on replacement turn
        BattleResult turn2 = engine.resolveTurn(
                battle,
                BattleAction.createSwitchAction("p-1", "p-2"),
                BattleAction.createSkillAction("e-1", "p-1", "hydro")
        );

        assertEquals(pMon2, battle.getPlayerActiveMonster());
        assertEquals(pMon2.getMaxHp(), pMon2.getCurrentHp());
        assertEquals(BattleState.PLAYER_TURN, turn2.getState());
    }

    @Test
    void testInvalidEnemyActionUsesFallbackAndBattleAiIntegrationWorks() {
        Battle battle = Battle.createWildBattle("b-ai", player, wildWeak);
        engine.startBattle(battle);

        // AI chooses from legalActions provided in BattleSnapshot
        BattleAI stubAi = snapshot -> {
            assertNotNull(snapshot.getPlayerMonster());
            assertNotNull(snapshot.getEnemyMonster());
            assertFalse(snapshot.getLegalActions().isEmpty());
            return snapshot.getLegalActions().getFirst();
        };

        BattleSnapshot snapshot = new BattleSnapshot(
                battle.getPlayerActiveMonster(),
                battle.getEnemyActiveMonster(),
                engine.getLegalActionProvider().getLegalActionsForEnemy(battle),
                battle.getTurnNumber()
        );
        BattleAction aiChosen = stubAi.chooseAction(snapshot);
        assertTrue(engine.getValidator().isValid(battle, aiChosen));

        // Passing illegal enemyAction triggers safe fallback without crashing
        BattleAction illegalEnemy = BattleAction.createEscapeAction("w-1");
        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("p-1", "w-1", "inferno"),
                illegalEnemy
        );

        assertEquals(BattleOutcome.PLAYER_WIN, result.getOutcome());
    }

    @Test
    void testTrainerBattleEnemyAutoSwitchesOnFaintAndPlayerLoseWhenTeamFaints() {
        Species grassSp = new Species("sp_g2", "Leafy2", new Stats(30, 20, 20, 20), List.of(Type.GRASS));
        Species bossWaterSp = new Species("sp_bw", "Kraken", new Stats(200, 200, 120, 150), List.of(Type.WATER));
        Skill vine = new Skill("vine", "Vine", Type.GRASS, 30, 100, "");
        Skill surge = new Skill("surge", "Surge", Type.WATER, 150, 100, "");

        Monster enemy1 = new Monster("e-1", grassSp, "E1", 5, 0, grassSp.getBaseStats(), List.of(vine));
        Monster enemy2 = new Monster("e-2", bossWaterSp, "E2", 35, 0, bossWaterSp.getBaseStats(), List.of(surge));
        Trainer gym = new Trainer("tr-gym", "Leader", new Team(List.of(enemy1, enemy2)), null, null, 0, null);

        // Make player have only 1 monster so defeat ends the battle
        Trainer singlePlayer = new Trainer("tr-p1", "Solo", new Team(List.of(pMon1)), null, new Inventory(), 0, null);
        Battle gymBattle = Battle.createTrainerBattle("b-gym-auto", BattleType.GYM, singlePlayer, gym);
        engine.startBattle(gymBattle);

        // Turn 1: Player defeats enemy1; enemy2 should automatically enter
        BattleResult t1 = engine.resolveTurn(
                gymBattle,
                BattleAction.createSkillAction("p-1", "e-1", "inferno"),
                BattleAction.createSkillAction("e-1", "p-1", "vine")
        );

        assertTrue(gymBattle.getEnemyBattleTeam().findMonsterById(enemy1.getId()).orElseThrow().isFainted());
        assertFalse(enemy1.isFainted());
        assertSame(gymBattle.getEnemyBattleTeam().findMonsterById(enemy2.getId()).orElseThrow(),
                gymBattle.getEnemyActiveMonster());
        assertEquals(BattleOutcome.ONGOING, t1.getOutcome());
        assertTrue(t1.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_MONSTER_SWITCHED)));

        // Turn 2: enemy2 defeats player's only monster -> PLAYER_LOSE
        BattleResult t2 = engine.resolveTurn(
                gymBattle,
                BattleAction.createSkillAction("p-1", "e-2", "inferno"),
                BattleAction.createSkillAction("e-2", "p-1", "surge")
        );

        assertEquals(BattleState.FINISHED, t2.getState());
        assertEquals(BattleOutcome.PLAYER_LOSE, t2.getOutcome());
        assertTrue(t2.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_LOST)));
    }

    @Test
    void testSkillInflictsStatusEffectAndEmitsStatusAppliedEvent() {
        Skill burnSkill = new Skill(
                "searing_spark",
                "Searing Spark",
                Type.FIRE,
                20,
                100,
                "Inflicts burn",
                SkillSlot.SIGNATURE_SKILL,
                SkillCategory.ATTACK,
                0,
                List.of(new SkillEffect(
                        SkillEffectCategory.STATUS_CONDITION,
                        SkillEffectModifier.BURN,
                        SkillEffectTarget.ENEMY,
                        100,
                        0,
                        2
                ))
        );
        Species sturdySp = new Species("sp_sturdy", "Bulwark", new Stats(200, 40, 120, 30), List.of(Type.WATER));
        Monster sturdyEnemy = new Monster("w-sturdy", sturdySp, "Bulwark", 15, 0, sturdySp.getBaseStats(), List.of(enemyHit));
        Monster caster = new Monster("p-burn", pMon1.getSpecies(), "Caster", 10, 0, pMon1.getStats(), List.of(burnSkill));
        Trainer casterTrainer = new Trainer("tr-burn", "CasterTrainer", new Team(List.of(caster)), null, new Inventory(), 0, null);

        Battle battle = Battle.createWildBattle("b-status", casterTrainer, sturdyEnemy);
        engine.startBattle(battle);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createSkillAction("p-burn", "w-sturdy", "searing_spark"),
                BattleAction.createSkillAction("w-sturdy", "p-burn", "bite")
        );

        assertTrue(battle.getEnemyActiveMonster().hasStatusEffect(StatusEffect.BURN));
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_STATUS_APPLIED)));
    }
}
