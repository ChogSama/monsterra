package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.exception.BattleException;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveBattleAITest {

    @Test
    void factoryMapsThreeEncounterTiersAndBossCorrectly() {
        assertEquals(Difficulty.EASY, BattleAIFactory.forBattleType(BattleType.WILD).getDefaultDifficulty());
        assertEquals(Difficulty.NORMAL, BattleAIFactory.forBattleType(BattleType.TRAINER).getDefaultDifficulty());
        assertEquals(Difficulty.HARD, BattleAIFactory.forBattleType(BattleType.GYM).getDefaultDifficulty());
        assertEquals(Difficulty.BOSS, BattleAIFactory.forBattleType(BattleType.BOSS).getDefaultDifficulty());
    }

    @Test
    void wildTierUsesRandomnessAndSkipsItemsWhileNpcAndGymUseTacticalLogic() {
        Skill weakScratch = new Skill("scratch", "Scratch", Type.NORMAL, 30, 100, "");
        Skill strongHydro = new Skill("hydro", "Hydro", Type.WATER, 95, 100, "");
        Species fireSp = new Species("sp_f", "Pyro", new Stats(100, 90, 60, 80), List.of(Type.FIRE));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(100, 90, 70, 75), List.of(Type.WATER));

        Monster player = new Monster("p-1", fireSp, "Pyro", 15, 0, fireSp.getBaseStats(), List.of());
        Monster enemy = new Monster("e-1", waterSp, "Aqua", 15, 0, waterSp.getBaseStats(), List.of(weakScratch, strongHydro));
        enemy.setCurrentHp(20);

        List<BattleAction> legalWithItem = List.of(
                BattleAction.createSkillAction("e-1", "p-1", "scratch"),
                BattleAction.createSkillAction("e-1", "p-1", "hydro"),
                BattleAction.createItemAction("e-1", "e-1", "potion_super")
        );

        // Wild tier (EASY): never uses items and shows varied skill picks over repeated turns
        BattleSnapshot wildSnap = new BattleSnapshot(player, enemy, legalWithItem, 1, BattleType.WILD, List.of(), List.of(enemy));
        BattleAI wildAi = BattleAIFactory.forDifficulty(Difficulty.EASY, new Random(42L));
        Set<String> wildChosenSkills = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            BattleAction chosen = wildAi.chooseAction(wildSnap);
            assertEquals(ActionType.SKILL, chosen.getType());
            wildChosenSkills.add(chosen.getSkillId());
        }
        assertTrue(wildChosenSkills.size() > 1, "Wild AI should exhibit move variety rather than strictly deterministic play.");

        // NPC tier (NORMAL) vs low-HP player: prefers super-effective KO hydro
        player.setCurrentHp(35);
        BattleSnapshot npcSnap = new BattleSnapshot(player, enemy, legalWithItem, 1, BattleType.TRAINER, List.of(), List.of(enemy));
        BattleAI npcAi = BattleAIFactory.forDifficulty(Difficulty.NORMAL, new Random(42L));
        BattleAction npcChoice = npcAi.chooseAction(npcSnap);
        assertEquals(ActionType.SKILL, npcChoice.getType());
        assertEquals("hydro", npcChoice.getSkillId());
    }

    @Test
    void gymTierAdaptsToRepeatedPlayerFirePatternWithTacticalSwitch() {
        Skill vine = new Skill("vine", "Vine", Type.GRASS, 45, 100, "");
        Skill ember = new Skill("ember", "Ember", Type.FIRE, 75, 100, "");
        Skill hydro = new Skill("hydro", "Hydro", Type.WATER, 90, 100, "");

        Species fireSp = new Species("sp_f", "Pyro", new Stats(130, 100, 75, 95), List.of(Type.FIRE));
        Species grassSp = new Species("sp_g", "Leafy", new Stats(100, 65, 65, 60), List.of(Type.GRASS));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(140, 95, 85, 90), List.of(Type.WATER));

        Monster player = new Monster("p-1", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(ember));
        Monster enemyLead = new Monster("e-1", grassSp, "Leafy", 18, 0, grassSp.getBaseStats(), List.of(vine));
        enemyLead.setCurrentHp(32);
        Monster enemyAce = new Monster("e-2", waterSp, "Aqua", 22, 0, waterSp.getBaseStats(), List.of(hydro));

        List<BattleEvent> history = List.of(
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Ember!"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Ember!")
        );

        List<BattleAction> legal = List.of(
                BattleAction.createSkillAction("e-1", "p-1", "vine"),
                BattleAction.createSwitchAction("e-1", "e-2")
        );

        BattleSnapshot gymSnapshot = new BattleSnapshot(
                player,
                enemyLead,
                legal,
                3,
                BattleType.GYM,
                history,
                List.of(enemyLead, enemyAce)
        );

        AdaptiveBattleAI adaptiveAi = BattleAIFactory.adaptive();
        ActionScore decision = adaptiveAi.evaluateAndSelect(gymSnapshot);

        assertEquals(Difficulty.HARD, adaptiveAi.resolveDifficulty(gymSnapshot));
        assertEquals(ActionType.SWITCH, decision.action().getType());
        assertEquals("e-2", decision.action().getTargetMonsterId());
    }

    @Test
    void handlesInsufficientHistoryEvaluatorFailureAndEmptyLegalActionsSafely() {
        Skill tackle = new Skill("tackle", "Tackle", Type.NORMAL, 40, 100, "");
        Species normalSp = new Species("sp_n", "Common", new Stats(90, 70, 60, 70), List.of(Type.NORMAL));
        Monster player = new Monster("p-1", normalSp, "P1", 10, 0, normalSp.getBaseStats(), List.of(tackle));
        Monster enemy = new Monster("e-1", normalSp, "E1", 10, 0, normalSp.getBaseStats(), List.of(tackle));

        BattleAction legalSkill = BattleAction.createSkillAction("e-1", "p-1", "tackle");
        BattleSnapshot noHistoryBoss = new BattleSnapshot(player, enemy, List.of(legalSkill), 1, BattleType.BOSS, List.of(), List.of(enemy));

        // 1. Insufficient history on BOSS falls back cleanly to tactical evaluation
        AdaptiveBattleAI bossAi = BattleAIFactory.forDifficulty(Difficulty.BOSS);
        assertEquals(legalSkill, bossAi.chooseAction(noHistoryBoss));

        // 2. Failing evaluator triggers deterministic fallback without crash
        AdaptiveBattleAI resilientAi = new AdaptiveBattleAI(
                Difficulty.HARD,
                false,
                new DefaultPatternAnalyzer(),
                (snap, pat, prof) -> {
                    throw new IllegalStateException("Simulated evaluator error");
                },
                new Random(1L)
        );
        assertEquals(legalSkill, resilientAi.chooseAction(noHistoryBoss));

        // 3. Empty legal actions reports error without fabricating illegal move
        BattleSnapshot emptyLegal = new BattleSnapshot(player, enemy, List.of(), 1, BattleType.WILD, List.of(), List.of());
        assertThrows(BattleException.class, () -> bossAi.chooseAction(emptyLegal));
    }

    @Test
    void integratesWithDefaultBattleEngineAcrossWildNpcAndGymBattles() {
        Random fixed = new Random(99L);
        AdaptiveBattleAI adaptiveEngineAi = BattleAIFactory.adaptive();
        DefaultBattleEngine engine = new DefaultBattleEngine(
                new BattleRulePolicy(),
                new InMemoryItemResolver(),
                new StandardDamageCalculator((a, d, s) -> true, fixed, 0.0),
                new DefaultTurnOrderResolver(fixed),
                new StandardCaptureCalculator(fixed),
                new StandardRunCalculator(fixed),
                new StatusEffectProcessor(fixed),
                new DefaultCaptureHandler(),
                adaptiveEngineAi
        );

        Skill flame = new Skill("flame", "Flame", Type.FIRE, 75, 100, "");
        Skill vine = new Skill("vine", "Vine", Type.GRASS, 45, 100, "");
        Skill hydro = new Skill("hydro", "Hydro", Type.WATER, 80, 100, "");

        Species fireSp = new Species("sp_f", "Pyro", new Stats(140, 100, 75, 95), List.of(Type.FIRE));
        Species grassSp = new Species("sp_g", "Leafy", new Stats(110, 65, 65, 60), List.of(Type.GRASS));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(140, 95, 85, 80), List.of(Type.WATER));

        Monster pMon = new Monster("p-1", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(flame));
        Trainer player = new Trainer("tr-p", "Hero", new Team(List.of(pMon)), null, new Inventory(), 0, null);

        // Tier 1: Wild battle
        Monster wild = new Monster("w-1", grassSp, "WildLeaf", 10, 0, grassSp.getBaseStats(), List.of(vine));
        Battle wildBattle = Battle.createWildBattle("b-wild", player, wild);
        engine.startBattle(wildBattle);
        BattleResult wildTurn = engine.resolveTurn(wildBattle, BattleAction.createSkillAction("p-1", "w-1", "flame"), null);
        assertNotEquals(BattleOutcome.PLAYER_LOSE, wildTurn.getOutcome());

        // Tier 2: NPC Trainer battle (passing null enemyAction invokes AdaptiveBattleAI inside engine)
        pMon.fullRestore();
        Monster npcMon = new Monster("n-1", waterSp, "NpcAqua", 18, 0, waterSp.getBaseStats(), List.of(hydro));
        Inventory npcInv = new Inventory();
        npcInv.addItem("potion", 1);
        Trainer npc = new Trainer("tr-npc", "Scout", new Team(List.of(npcMon)), null, npcInv, 0, null);
        Battle npcBattle = Battle.createTrainerBattle("b-npc", BattleType.TRAINER, player, npc);
        engine.startBattle(npcBattle);
        BattleResult npcTurn = engine.resolveTurn(npcBattle, BattleAction.createSkillAction("p-1", "n-1", "flame"), null);
        assertEquals(BattleOutcome.ONGOING, npcTurn.getOutcome());
        assertTrue(npcBattle.getPlayerActiveMonster().getCurrentHp() < pMon.getMaxHp(),
                "NPC AI should counter-attack Pyro with Hydro.");

        // Tier 3: Gym battle with bench counter across multiple turns
        pMon.fullRestore();
        Skill lightFlame = new Skill("light_flame", "Flame", Type.FIRE, 60, 100, "");
        Monster pGymMon = new Monster("p-gym", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(lightFlame));
        Trainer gymPlayer = new Trainer("tr-pgym", "Hero", new Team(List.of(pGymMon)), null, new Inventory(), 0, null);

        Species tankGrassSp = new Species("sp_tg", "Bulba", new Stats(200, 65, 70, 60), List.of(Type.GRASS));
        Monster gymLead = new Monster("g-1", tankGrassSp, "GymLeaf", 18, 0, tankGrassSp.getBaseStats(), List.of(vine));
        Monster gymAce = new Monster("g-2", waterSp, "GymAce", 22, 0, waterSp.getBaseStats(), List.of(hydro));
        Trainer gymLeader = new Trainer("tr-gym", "Leader Marina", new Team(List.of(gymLead, gymAce)), null, new Inventory(), 0, null);
        Battle gymBattle = Battle.createTrainerBattle("b-gym", BattleType.GYM, gymPlayer, gymLeader);
        engine.startBattle(gymBattle);

        // Turn 1: Gym AI recognizes Grass-vs-Fire disadvantage and tactically switches to Water ace before Flame hits
        BattleResult gymTurn1 = engine.resolveTurn(gymBattle, BattleAction.createSkillAction("p-gym", "g-1", "light_flame"), null);
        assertFalse(gymLead.isFainted());
        assertSame(gymBattle.getEnemyBattleTeam().findMonsterById(gymAce.getId()).orElseThrow(),
                gymBattle.getEnemyActiveMonster());
        assertTrue(gymTurn1.getEvents().stream().anyMatch(e -> BattleEvent.TYPE_MONSTER_SWITCHED.equals(e.getEventType())));

        // Turn 2: Water ace counter-attacks player's Fire monster with super-effective Hydro
        int hpBeforeTurn2 = gymBattle.getPlayerActiveMonster().getCurrentHp();
        BattleResult gymTurn2 = engine.resolveTurn(
                gymBattle,
                BattleAction.createSkillAction("p-gym", gymBattle.getEnemyActiveMonster().getId(), "light_flame"),
                null
        );
        assertTrue(gymBattle.getPlayerActiveMonster().getCurrentHp() < hpBeforeTurn2);
        assertEquals(BattleOutcome.ONGOING, gymTurn2.getOutcome());
    }
}
