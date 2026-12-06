package com.monsterra.integration;

import com.monsterra.application.session.ApplicationState;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.CollectionService;
import com.monsterra.application.usecase.EncounterService;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.domain.exception.InvalidActionException;
import com.monsterra.domain.mechanic.battle.ai.AdaptiveBattleAI;
import com.monsterra.domain.mechanic.battle.ai.BattleAI;
import com.monsterra.domain.mechanic.battle.ai.BattleSnapshot;
import com.monsterra.domain.mechanic.battle.ai.DefaultPatternAnalyzer;
import com.monsterra.domain.mechanic.battle.ai.Difficulty;
import com.monsterra.domain.mechanic.battle.ai.PlayerPattern;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;
import com.monsterra.infra.loader.JsonGameCatalog;
import com.monsterra.infra.loader.JsonRuleCatalog;
import com.monsterra.infra.persistence.SqliteSaveAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests covering battle rules, multi-turn switching EXP sharing, Gym/Boss flows,
 * Adaptive AI integration, and rule catalog loading per {@code GAMEPLAY_INTEGRATION_TEST_PLAN.md}.
 */
class BattleIntegrationTest {

    @TempDir
    Path tempDir;

    private GameSessionUseCase createSession(Path dbPath, BattleAI ai) {
        JsonGameCatalog catalog = JsonGameCatalog.loadDefault();
        JsonRuleCatalog ruleCatalog = JsonRuleCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(progression);
        CollectionService collection = new CollectionService();
        BattleRewardUseCase reward = new BattleRewardUseCase(progressionUseCase);

        Random fixedRandom = new Random(2026L) {
            @Override
            public double nextDouble() {
                return 0.5;
            }
        };

        DefaultBattleEngine battleEngine = new DefaultBattleEngine(
                ruleCatalog.getBattleRulePolicy(),
                ruleCatalog.getItemResolver(),
                new StandardDamageCalculator((a, d, s) -> true, fixedRandom, 0.0),
                new DefaultTurnOrderResolver(fixedRandom),
                new StandardCaptureCalculator(fixedRandom),
                new StandardRunCalculator(fixedRandom),
                new StatusEffectProcessor(fixedRandom),
                new DefaultCaptureHandler(),
                ai,
                fixedRandom
        );

        SqliteSaveAdapter saveAdapter = new SqliteSaveAdapter(dbPath, catalog, progression);
        MonsterFactory factory = new MonsterFactory(progression);
        EncounterService encounter = new EncounterService(catalog.getSpeciesRegistry(), factory, fixedRandom);
        GymProgressionUseCase gymProgression = new GymProgressionUseCase(catalog, factory);

        return new GameSessionUseCase(
                catalog,
                progressionUseCase,
                collection,
                reward,
                battleEngine,
                ai,
                saveAdapter,
                encounter,
                factory,
                gymProgression
        );
    }

    @Test
    void ruleCatalogLoadsBundledItemsAndBattleRules() {
        JsonRuleCatalog ruleCatalog = JsonRuleCatalog.loadDefault();

        assertTrue(ruleCatalog.getItemResolver().findById("potion").isPresent());
        assertTrue(ruleCatalog.getItemResolver().findById("battle_potion").isPresent());
        assertTrue(ruleCatalog.getItemResolver().findById("capture_orb").isPresent());
        assertTrue(ruleCatalog.getItemResolver().findById("status_cure").isPresent());
        assertEquals(ItemType.POKEBALL, ruleCatalog.getItemResolver().findById("capture_orb").orElseThrow().getType());

        assertTrue(ruleCatalog.getBattleRulePolicy().isEscapeAllowed(BattleType.TRAINER));
        assertFalse(ruleCatalog.getBattleRulePolicy().isEscapeAllowed(BattleType.GYM));
        assertFalse(ruleCatalog.getBattleRulePolicy().isEscapeAllowed(BattleType.BOSS));
        assertTrue(ruleCatalog.getBattleRulePolicy().isEscapeAllowed(BattleType.WILD));
    }

    @Test
    void it10TypeAdvantageDealsHigherDamageThanDisadvantage() {
        GameSessionUseCase session = createSession(tempDir.resolve("it10.db"), new AdaptiveBattleAI(Difficulty.EASY, new Random(1)));
        GameState state = session.startNewGame("Tactician", "sp_pyrodillo");
        Monster fireStarter = state.getTrainer().getTeam().getActiveMonster();

        Species grassSp = session.getCatalog().getSpeciesRegistry().findById("sp_leafelin").orElseThrow();
        Species waterSp = session.getCatalog().getSpeciesRegistry().findById("sp_aquafin").orElseThrow();
        Monster grassWild = new MonsterFactory(new DefaultProgressionService()).createMonster(grassSp, 5);
        Monster waterWild = new MonsterFactory(new DefaultProgressionService()).createMonster(waterSp, 5);

        Skill fireSkill = fireStarter.getSkills().stream()
                .filter(s -> s.getType() == Type.FIRE)
                .findFirst()
                .orElseThrow();

        // Fire vs Grass (2.0x)
        session.startWildBattle(grassWild);
        Monster battleGrassEnemy = session.getActiveBattle().getEnemyActiveMonster();
        int grassBefore = battleGrassEnemy.getCurrentHp();
        session.executeBattleTurn(BattleAction.createSkillAction(fireStarter.getId(), battleGrassEnemy.getId(), fireSkill.getId()));
        int grassDamage = grassBefore - battleGrassEnemy.getCurrentHp();
        if (session.getApplicationState() == ApplicationState.BATTLE) {
            session.executeBattleTurn(BattleAction.createEscapeAction(fireStarter.getId()));
        }

        // Fire vs Water (0.5x)
        fireStarter.fullRestore();
        session.startWildBattle(waterWild);
        Monster battleWaterEnemy = session.getActiveBattle().getEnemyActiveMonster();
        int waterBefore = battleWaterEnemy.getCurrentHp();
        session.executeBattleTurn(BattleAction.createSkillAction(fireStarter.getId(), battleWaterEnemy.getId(), fireSkill.getId()));
        int waterDamage = waterBefore - battleWaterEnemy.getCurrentHp();

        assertTrue(grassDamage > waterDamage, "Super effective Fire vs Grass should deal more damage than resisted Fire vs Water");
    }

    @Test
    void it11ToIt13SwitchInBattleCompletesVictoryAndUnlocksAscensionWithMaterials() {
        GameSessionUseCase session = createSession(tempDir.resolve("it11.db"), new AdaptiveBattleAI(Difficulty.EASY, new Random(2)));
        GameState state = session.startNewGame("SwitchMaster", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        starter.setLevel(20);
        state.getWorldProgress().setStoryStep(1);
        state.getInventory().addItem("fire_stone", 5);
        state.getTrainer().addMoney(1_000);

        Species allySp = session.getCatalog().getSpeciesRegistry().findById("sp_ignisaur").orElseThrow();
        Monster ally = new MonsterFactory(new DefaultProgressionService()).createMonster(allySp, 12);
        new CollectionService().addCapturedMonster(state.getTrainer(), ally);

        Species wildSp = session.getCatalog().getSpeciesRegistry().findById("sp_gloomlet").orElseThrow();
        Monster wild = new MonsterFactory(new DefaultProgressionService()).createMonster(wildSp, 6);

        session.startWildBattle(wild);

        // Turn 1: starter attacks once, then in Turn 2 switches to ally who finishes the battle
        Skill starterSkill = starter.getSkills().getFirst();
        GameSessionUseCase.TurnOutcome t1 = session.executeBattleTurn(
                BattleAction.createSkillAction(starter.getId(), wild.getId(), starterSkill.getId())
        );

        if (!t1.battleResult().isFinished()) {
            GameSessionUseCase.TurnOutcome t2 = session.executeBattleTurn(
                    BattleAction.createSwitchAction(starter.getId(), ally.getId())
            );
            assertFalse(t2.battleResult().isFinished());

            GameSessionUseCase.TurnOutcome finalTurn = null;
            for (int i = 0; i < 15 && session.getApplicationState() == ApplicationState.BATTLE; i++) {
                Monster activeBattleMon = session.getActiveBattle().getPlayerActiveMonster();
                BattleAction legalSkill = session.getLegalPlayerActions().stream()
                        .filter(a -> a.getType() == ActionType.SKILL)
                        .max(java.util.Comparator.comparingInt(a -> activeBattleMon.getSkills().stream()
                                .filter(s -> s.getId().equals(a.getSkillId()))
                                .mapToInt(Skill::getPower)
                                .findFirst()
                                .orElse(0)))
                        .orElseThrow();
                finalTurn = session.executeBattleTurn(legalSkill);
            }
            assertNotNull(finalTurn);
            assertEquals(BattleOutcome.PLAYER_WIN, finalTurn.battleResult().getOutcome());
            assertNotNull(finalTurn.rewardResult());
            assertTrue(finalTurn.rewardResult().getExperienceCandiesAwarded() > 0);
            assertTrue(state.getInventory().getItemCount(BattleRewardUseCase.EXP_CANDY_ITEM_ID) > 0);
            assertTrue(session.canMonsterAscend(starter));
        }
    }

    @Test
    void it16RejectsSwitchToFaintedMonsterThroughSessionAndValidator() {
        GameSessionUseCase session = createSession(tempDir.resolve("it16.db"), new AdaptiveBattleAI(Difficulty.EASY, new Random(3)));
        GameState state = session.startNewGame("SwitchGuard", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();

        Species allySp = session.getCatalog().getSpeciesRegistry().findById("sp_aquafin").orElseThrow();
        Monster faintedAlly = new MonsterFactory(new DefaultProgressionService()).createMonster(allySp, 5);
        new CollectionService().addCapturedMonster(state.getTrainer(), faintedAlly);

        Species wildSp = session.getCatalog().getSpeciesRegistry().findById("sp_gloomlet").orElseThrow();
        Monster wild = new MonsterFactory(new DefaultProgressionService()).createMonster(wildSp, 3);
        session.startWildBattle(wild);
        session.getActiveBattle().getPlayerBattleTeam()
                .findMonsterById(faintedAlly.getId())
                .orElseThrow()
                .takeDamage(9999);

        assertTrue(session.getBattlePartyOptions().stream()
                .filter(p -> p.monsterId().equals(faintedAlly.getId()))
                .noneMatch(GameSessionUseCase.PartyMemberOption::switchable));

        assertThrows(InvalidActionException.class, () -> session.executeBattleTurn(
                BattleAction.createSwitchAction(starter.getId(), faintedAlly.getId())
        ));
        assertEquals(starter, session.getActiveBattle().getPlayerActiveMonster());
    }

    @Test
    void it17ToIt19GymBattleBlocksRunAndCaptureAndAwardsRewardsOnlyOnWin() {
        GameSessionUseCase session = createSession(tempDir.resolve("it18.db"), new AdaptiveBattleAI(Difficulty.HARD, new Random(4)));
        GameState state = session.startNewGame("Challenger", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        starter.setLevel(15);
        starter.setStats(new Stats(220, 140, 100, 140));
        starter.fullRestore();

        Species gymSp = session.getCatalog().getSpeciesRegistry().findById("sp_leafelin").orElseThrow();
        MonsterFactory factory = new MonsterFactory(new DefaultProgressionService());
        Monster gymMon1 = factory.createMonster(gymSp, 5);
        Monster gymMon2 = factory.createMonster(gymSp, 7);
        Trainer gymLeader = new Trainer("gym-leader-1", "Brock", new Team(List.of(gymMon1, gymMon2)), null, null, 1000, null);

        session.startTrainerBattle(BattleType.GYM, gymLeader);

        assertFalse(session.isEscapeLegal());
        assertTrue(session.getUsableBattleItems().stream().noneMatch(i -> i.itemType() == ItemType.POKEBALL));
        assertThrows(InvalidActionException.class, () -> session.executeBattleTurn(BattleAction.createEscapeAction(starter.getId())));

        GameSessionUseCase.TurnOutcome outcome = null;
        for (int i = 0; i < 15 && session.getApplicationState() == ApplicationState.BATTLE; i++) {
            Monster currentEnemy = session.getActiveBattle().getEnemyActiveMonster();
            Skill fireMove = session.getActiveBattle().getPlayerActiveMonster().getSkills().stream()
                    .filter(s -> s.getType() == Type.FIRE && s.isUsable())
                    .findFirst()
                    .orElse(starter.getSkills().getFirst());
            outcome = session.executeBattleTurn(
                    BattleAction.createSkillAction(starter.getId(), currentEnemy.getId(), fireMove.getId())
            );
        }

        assertNotNull(outcome);
        assertEquals(BattleOutcome.PLAYER_WIN, outcome.battleResult().getOutcome());
        assertNotNull(outcome.rewardResult());
        assertTrue(outcome.rewardResult().getMoneyAwarded() > 0);
        // Gym EXP Yield sums both defeated COMMON gym monsters: Lv.5 (120) + Lv.7 (130) = 250
        assertEquals(250, outcome.rewardResult().getExperienceAwarded());
    }

    @Test
    void it20ToIt23AdaptiveAiPatternAndInvalidActionFallbackWorkEndToEnd() {
        // IT-23: AI intentionally proposes an illegal ESCAPE action in a BOSS battle -> engine safely falls back
        BattleAI illegalProposingAi = snapshot -> BattleAction.createEscapeAction(snapshot.getEnemyMonster().getId());
        GameSessionUseCase session = createSession(tempDir.resolve("it23.db"), illegalProposingAi);
        session.setBattleDifficulty(Difficulty.BOSS);
        GameState state = session.startNewGame("BossHunter", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();

        Species bossSp = session.getCatalog().getSpeciesRegistry().findById("sp_aquafin").orElseThrow();
        Monster bossMon = new MonsterFactory(new DefaultProgressionService()).createMonster(bossSp, 10);
        Trainer bossTrainer = new Trainer("boss-1", "Overlord", new Team(List.of(bossMon)), null, null, 0, null);

        // Start a boss battle via direct engine check + session check
        Battle bossBattle = Battle.createTrainerBattle("b-boss-fallback", BattleType.BOSS, state.getTrainer(), bossTrainer);
        DefaultBattleEngine directEngine = new DefaultBattleEngine(
                JsonRuleCatalog.loadDefault().getBattleRulePolicy(),
                JsonRuleCatalog.loadDefault().getItemResolver(),
                new StandardDamageCalculator(new Random(9)),
                new DefaultTurnOrderResolver(new Random(9)),
                new StandardCaptureCalculator(new Random(9)),
                new StandardRunCalculator(new Random(9)),
                new StatusEffectProcessor(new Random(9)),
                new DefaultCaptureHandler(),
                illegalProposingAi,
                new Random(9)
        );
        directEngine.startBattle(bossBattle);
        BattleResult turn = directEngine.resolveTurn(
                bossBattle,
                BattleAction.createSkillAction(starter.getId(), bossMon.getId(), starter.getSkills().getFirst().getId()),
                illegalProposingAi.chooseAction(new BattleSnapshot(starter, bossMon,
                        directEngine.getLegalActionProvider().getLegalActionsForEnemy(bossBattle), 1))
        );
        assertEquals(BattleOutcome.ONGOING, turn.getOutcome());
        assertTrue(bossBattle.getPlayerActiveMonster().getCurrentHp() < bossBattle.getPlayerActiveMonster().getMaxHp(),
                "Fallback AI must execute a legal skill when proposed action was illegal");

        // IT-20 & IT-21: Adaptive AI + PatternAnalyzer recognizes player tendency and chooses legal action
        AdaptiveBattleAI adaptiveAi = new AdaptiveBattleAI(Difficulty.BOSS, new Random(7));
        BattleSnapshot bossSnap = BattleSnapshot.fromBattle(
                bossBattle,
                directEngine.getLegalActionProvider().getLegalActionsForEnemy(bossBattle),
                turn.getEvents()
        );
        BattleAction chosen = adaptiveAi.chooseAction(bossSnap);
        assertTrue(directEngine.getValidator().isValid(bossBattle, chosen));

        PlayerPattern pattern = new DefaultPatternAnalyzer().analyze(turn.getEvents());
        assertNotNull(pattern);
    }
}
