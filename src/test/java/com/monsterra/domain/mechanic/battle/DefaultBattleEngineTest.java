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

        strongFire = new Skill("inferno", "Inferno", Type.FIRE, 120, 100, 10, "");
        enemyHit = new Skill("bite", "Bite", Type.WATER, 40, 100, 20, "");

        Species fireSp = new Species("sp_f", "Pyro", new Stats(100, 120, 60, 100), List.of(Type.FIRE));
        Species grassSp = new Species("sp_g", "Leafy", new Stats(40, 30, 30, 30), List.of(Type.GRASS));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(100, 70, 60, 70), List.of(Type.WATER));

        pMon1 = new Monster("p-1", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(strongFire));
        pMon2 = new Monster("p-2", waterSp, "Aqua", 15, 0, waterSp.getBaseStats(), List.of(enemyHit));
        wildWeak = new Monster("w-1", grassSp, "Leafy", 5, 0, grassSp.getBaseStats(), List.of(
                new Skill("vine", "Vine", Type.GRASS, 30, 100, 20, "")
        ));

        Inventory inv = new Inventory();
        inv.addItem("potion", 2);
        inv.addItem("master_orb", 1);

        player = new Trainer("tr-p", "Hero", new Team(List.of(pMon1, pMon2)), null, inv, 0, null);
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
        assertTrue(wildWeak.isFainted());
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

        int initialPp = strongFire.getPp();
        int initialWildHp = wildWeak.getCurrentHp();
        int initialTurn = battle.getTurnNumber();

        BattleAction invalidSkill = BattleAction.createSkillAction("p-1", "w-1", "non_existent");
        BattleAction validEnemy = BattleAction.createSkillAction("w-1", "p-1", "vine");

        assertThrows(InvalidActionException.class, () -> engine.resolveTurn(battle, invalidSkill, validEnemy));

        assertEquals(initialPp, strongFire.getPp());
        assertEquals(initialWildHp, wildWeak.getCurrentHp());
        assertEquals(initialTurn, battle.getTurnNumber());
        assertEquals(BattleState.PLAYER_TURN, battle.getState());
    }

    @Test
    void testRunSuccessMapsToEscapedOutcomeWithRunAttemptedEvent() {
        Battle battle = Battle.createWildBattle("b-run", player, wildWeak);
        engine.startBattle(battle);

        assertTrue(engine.getBattleResult(battle).getEvents().stream()
                .anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_STARTED)));

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createRunAction("p-1"),
                BattleAction.createSkillAction("w-1", "p-1", "vine")
        );

        assertEquals(BattleState.FINISHED, result.getState());
        assertEquals(BattleOutcome.ESCAPED, result.getOutcome());
        assertEquals(100, pMon1.getCurrentHp());
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_RUN_ATTEMPTED)));
    }

    @Test
    void testCaptureSuccessAddsMonsterAndEndsBattleAsCaptured() {
        Battle battle = Battle.createWildBattle("b-cap", player, wildWeak);
        engine.startBattle(battle);

        BattleResult result = engine.resolveTurn(
                battle,
                BattleAction.createItemAction("p-1", "w-1", "master_orb"),
                BattleAction.createSkillAction("w-1", "p-1", "vine")
        );

        assertEquals(BattleState.FINISHED, result.getState());
        assertEquals(BattleOutcome.CAPTURED, result.getOutcome());
        assertEquals(0, player.getInventory().getItemCount("master_orb"));
        assertTrue(player.getTeam().containsMonster(wildWeak));
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_MONSTER_CAPTURED)));
        assertFalse(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_BATTLE_WON)));
    }

    @Test
    void testForcedPlayerSwitchSkipsOpponentAttack() {
        Species strongWaterSp = new Species("sp_boss", "Tidal", new Stats(200, 180, 80, 150), List.of(Type.WATER));
        Skill hydro = new Skill("hydro", "Hydro", Type.WATER, 120, 100, 10, "");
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

        assertTrue(pMon1.isFainted());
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
        BattleAction illegalEnemy = BattleAction.createRunAction("w-1");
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
        Skill vine = new Skill("vine", "Vine", Type.GRASS, 30, 100, 20, "");
        Skill surge = new Skill("surge", "Surge", Type.WATER, 150, 100, 10, "");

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

        assertTrue(enemy1.isFainted());
        assertEquals(enemy2, gymBattle.getEnemyActiveMonster());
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
                15,
                0,
                "Inflicts burn",
                StatusEffect.BURN,
                100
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

        assertEquals(StatusEffect.BURN, sturdyEnemy.getStatusEffect());
        assertTrue(result.getEvents().stream().anyMatch(e -> e.getEventType().equals(BattleEvent.TYPE_STATUS_APPLIED)));
    }
}
