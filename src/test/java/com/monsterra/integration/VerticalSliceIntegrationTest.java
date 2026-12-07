package com.monsterra.integration;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.session.ApplicationState;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.CollectionService;
import com.monsterra.application.usecase.EncounterService;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.exception.PersistenceException;
import com.monsterra.domain.mechanic.battle.ai.AdaptiveBattleAI;
import com.monsterra.domain.mechanic.battle.ai.Difficulty;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.state.GameState;
import com.monsterra.infra.loader.JsonGameCatalog;
import com.monsterra.infra.persistence.SqliteSaveAdapter;
import com.monsterra.ui.session.ItemCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration tests verifying the Vertical Slice and contracts from
 * {@code docs/technical-design/testing/GAMEPLAY_INTEGRATION_TEST_PLAN.md}.
 */
class VerticalSliceIntegrationTest {

    @TempDir
    Path tempDir;

    private GameSessionUseCase createDeterministicSession(Path dbPath, double encounterRoll) {
        JsonGameCatalog catalog = JsonGameCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(progression);
        CollectionService collection = new CollectionService();
        BattleRewardUseCase reward = new BattleRewardUseCase(progressionUseCase);

        Random fixedRandom = new Random(12345L) {
            @Override
            public double nextDouble() {
                return encounterRoll;
            }
        };

        DefaultBattleEngine battleEngine = new DefaultBattleEngine(fixedRandom);
        AdaptiveBattleAI ai = new AdaptiveBattleAI(Difficulty.NORMAL, fixedRandom);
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
    void it01AndIt02NewGameValidationAndInitialization() {
        Path dbPath = tempDir.resolve("it01.db");
        GameSessionUseCase session = createDeterministicSession(dbPath, 0.0);

        // IT-02: Invalid trainer names rejected cleanly
        assertThrows(GameException.class, () -> session.startNewGame("   ", "sp_pyrodillo"));
        assertThrows(GameException.class, () -> session.startNewGame("ThisTrainerNameIsWayTooLongToBeValid", "sp_pyrodillo"));
        assertNull(session.getCurrentGameState());
        assertEquals(ApplicationState.MAIN_MENU, session.getApplicationState());

        // IT-01: Valid New Game
        GameState state = session.startNewGame("Hero", "sp_pyrodillo");
        assertEquals(ApplicationState.EXPLORATION, session.getApplicationState());
        assertEquals("Hero", state.getTrainer().getName());
        assertEquals(1, state.getTrainer().getTeam().size());
        assertEquals("PYRODILLO", state.getTrainer().getTeam().getActiveMonster().getSpecies().getName());
        assertEquals(5, state.getTrainer().getTeam().getActiveMonster().getLevel());
        assertEquals(5, state.getInventory().getItemCount("potion"));
        assertEquals(5, state.getInventory().getItemCount("pokeball"));
        assertEquals("area_starter", state.getWorldProgress().getCurrentAreaId());
        assertTrue(session.hasSaveData());
    }

    @Test
    void experienceCandyLevelsOwnedMonsterAndIsConsumedOnlyWhenUsable() {
        GameSessionUseCase session = createDeterministicSession(tempDir.resolve("exp-candy.db"), 0.0);
        GameState state = session.startNewGame("Candy Trainer", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        var candy = ItemCatalog.find("exp_candy").orElseThrow();
        assertEquals(ItemType.EXP_CANDY, candy.getType());
        assertEquals(1_000, candy.getEffectValue());
        assertThrows(GameException.class, () -> session.useExperienceCandy(starter.getId(), candy.getEffectValue()));

        state.getInventory().addItem("exp_candy", 1);

        List<LevelUpResult> levelUps = session.useExperienceCandy(starter.getId(), candy.getEffectValue());

        assertFalse(levelUps.isEmpty());
        assertEquals(levelUps.getLast().getNewLevel(), starter.getLevel());
        assertEquals(0, state.getInventory().getItemCount("exp_candy"));

        starter.setLevel(starter.getLevelCap());
        state.getInventory().addItem("exp_candy", 1);
        assertThrows(GameException.class, () -> session.useExperienceCandy(starter.getId(), candy.getEffectValue()));
        assertEquals(1, state.getInventory().getItemCount("exp_candy"));
    }

    @Test
    void it17GymChallengeIsWiredThroughSessionAndRespectsAccessRules() {
        GameSessionUseCase session = createDeterministicSession(tempDir.resolve("it17.db"), 0.0);
        session.startNewGame("Challenger", "sp_pyrodillo");

        assertTrue(session.getGymStatus("gym_verdant").eligible());
        assertFalse(session.getGymStatus("gym_whisper").eligible());
        assertThrows(GameException.class, () -> session.challengeGym("gym_whisper"));

        Battle battle = session.challengeGym("gym_verdant");
        assertEquals(BattleType.GYM, battle.getType());
        assertEquals("Fern", battle.getEnemyTrainer().getName());
        assertEquals(3, battle.getEnemyBattleTeam().size());
        assertEquals(ApplicationState.BATTLE, session.getApplicationState());
    }

    @Test
    void it18WinningGymBattleGrantsBadgeAndProgression() {
        GameSessionUseCase session = createDeterministicSession(tempDir.resolve("it18progression.db"), 0.0);
        GameState state = session.startNewGame("Winner", "sp_pyrodillo");
        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        starter.setLevel(30);
        starter.setStats(new Stats(999, 400, 400, 400));
        starter.fullRestore();

        session.challengeGym("gym_verdant");
        GameSessionUseCase.TurnOutcome outcome = null;
        for (int i = 0; i < 30 && session.getApplicationState() == ApplicationState.BATTLE; i++) {
            Monster enemy = session.getActiveBattle().getEnemyActiveMonster();
            BattleAction skill = session.getLegalPlayerActions().stream()
                    .filter(action -> action.getType() == ActionType.SKILL)
                    .findFirst()
                    .orElseThrow();
            outcome = session.executeBattleTurn(
                    BattleAction.createSkillAction(starter.getId(), enemy.getId(), skill.getSkillId()));
        }

        assertNotNull(outcome);
        assertEquals(BattleOutcome.PLAYER_WIN, outcome.battleResult().getOutcome());
        assertNotNull(outcome.progressionOutcome());
        assertTrue(outcome.progressionOutcome().newlyCompleted());
        assertTrue(state.getTrainer().hasBadge("badge_verdant"));
        assertTrue(state.getWorldProgress().isGymDefeated("gym_verdant"));
        assertEquals(ApplicationState.EXPLORATION, session.getApplicationState());
    }

    @Test
    void it06ToIt08AndIt03FullVerticalSliceExploreBattleRewardsSaveAndContinue() {
        Path dbPath = tempDir.resolve("it08.db");
        GameSessionUseCase session = createDeterministicSession(dbPath, 0.0);

        GameState initial = session.startNewGame("Lyra", "sp_aquafin");
        Monster starter = initial.getTrainer().getTeam().getActiveMonster();
        starter.setLevel(7);
        starter.setExperience(360); // Needs 375 for Lv. 8 -> 15 EXP away from Level 8.

        // IT-06 & IT-07: Move to Verdant Trail and trigger wild encounter
        session.moveToArea("area_verdant_trail");
        
        GameSessionUseCase.ExploreResult explore = session.exploreCurrentArea();
        assertTrue(explore.encounterTriggered());
        assertEquals(ApplicationState.BATTLE, session.getApplicationState());
        assertNotNull(session.getActiveBattle());

        // Saving during active battle must be rejected (MODULE_CONTRACT 7.2)
        assertThrows(GameException.class, session::saveCurrentGame);

        // Fight until victory using the strongest legal SKILL (with AI driving enemy turns)
        GameSessionUseCase.TurnOutcome finalOutcome = null;
        for (int turn = 0; turn < 20 && session.getApplicationState() == ApplicationState.BATTLE; turn++) {
            List<BattleAction> legal = session.getLegalPlayerActions();
            Monster active = session.getActiveBattle().getPlayerActiveMonster();
            BattleAction bestSkill = legal.stream()
                    .filter(a -> a.getType() == ActionType.SKILL)
                    .max(java.util.Comparator.comparingInt(a -> active.getSkills().stream()
                            .filter(skill -> skill.getId().equals(a.getSkillId()))
                            .mapToInt(skill -> skill.getPower())
                            .findFirst()
                            .orElse(0)))
                    .orElseThrow();
            finalOutcome = session.executeBattleTurn(bestSkill);
        }

        assertNotNull(finalOutcome);
        assertEquals(BattleOutcome.PLAYER_WIN, finalOutcome.battleResult().getOutcome());
        assertEquals(ApplicationState.EXPLORATION, session.getApplicationState());
        assertNotNull(finalOutcome.rewardResult());
        assertTrue(finalOutcome.rewardResult().getExperienceAwarded() > 0);
        assertTrue(finalOutcome.rewardResult().getExperienceCandiesAwarded() > 0);
        assertEquals(7, starter.getLevel());
        assertEquals(360, starter.getExperience());
        assertFalse(session.canMonsterAscend(starter));

        int levelAfterWin = starter.getLevel();
        int expAfterWin = starter.getExperience();
        int hpAfterWin = starter.getCurrentHp();

        session.saveCurrentGame();

        // IT-03: Restore into a brand-new GameSessionUseCase ("Continue" after restart)
        GameSessionUseCase restartedSession = createDeterministicSession(dbPath, 0.0);
        GameState restored = restartedSession.continueGame(null);

        assertEquals(ApplicationState.EXPLORATION, restartedSession.getApplicationState());
        assertEquals("Lyra", restored.getTrainer().getName());
        assertEquals("area_verdant_trail", restored.getWorldProgress().getCurrentAreaId());
        Monster restoredStarter = restored.getTrainer().getTeam().getActiveMonster();
        assertEquals("sp_aquafin", restoredStarter.getSpecies().getId());
        assertEquals(levelAfterWin, restoredStarter.getLevel());
        assertEquals(expAfterWin, restoredStarter.getExperience());
        assertEquals(hpAfterWin, restoredStarter.getCurrentHp());
    }

    @Test
    void it04FailedLoadDoesNotReplaceActiveSession() {
        Path dbPath = tempDir.resolve("it04.db");
        GameSessionUseCase session = createDeterministicSession(dbPath, 0.0);
        session.startNewGame("ActivePlayer", "sp_aquafin");

        assertThrows(PersistenceException.class, () -> session.continueGame("non-existent-slot"));
        assertNotNull(session.getCurrentGameState());
        assertEquals("ActivePlayer", session.getCurrentGameState().getTrainer().getName());
        assertEquals(ApplicationState.EXPLORATION, session.getApplicationState());
    }

    @Test
    void it09TeamDefeatRecoversSafelyAtStarterCamp() {
        Path dbPath = tempDir.resolve("it09.db");
        GameSessionUseCase session = createDeterministicSession(dbPath, 0.0);
        GameState state = session.startNewGame("Kai", "sp_leafelin");
        session.moveToArea("area_whispering_woods");

        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        starter.setCurrentHp(1); // Will faint on first hit

        GameCatalog catalog = session.getCatalog();
        Species species = catalog.getSpeciesRegistry().findById("sp_noctraven").orElseThrow();
        MonsterFactory factory = new MonsterFactory(new DefaultProgressionService());
        Monster strongWild = factory.createMonster(species, 10);

        session.startWildBattle(strongWild);
        session.getActiveBattle().getPlayerActiveMonster().setCurrentHp(1);
        BattleAction tackle = session.getLegalPlayerActions().stream()
                .filter(a -> a.getType() == ActionType.SKILL)
                .findFirst()
                .orElseThrow();

        GameSessionUseCase.TurnOutcome outcome = session.executeBattleTurn(tackle);
        assertEquals(BattleOutcome.PLAYER_LOSE, outcome.battleResult().getOutcome());
        assertTrue(outcome.recoveredFromDefeat());
        assertEquals(ApplicationState.EXPLORATION, outcome.applicationState());
        assertEquals("area_starter", state.getWorldProgress().getCurrentAreaId());
        assertEquals(0, starter.getCurrentHp(), "a fainted monster stays fainted until healed");
        GameException noBattleReadyMonster = assertThrows(GameException.class,
                () -> session.startWildBattleForOverworldArea("field"));
        assertEquals("All monsters in your team have fainted. Heal your team first.",
                noBattleReadyMonster.getMessage());
    }

    @Test
    void it14AndIt15CaptureRoutesToTeamThenStorageWhenFull() {
        Path dbPath = tempDir.resolve("it15.db");
        GameSessionUseCase session = createDeterministicSession(dbPath, 0.0);
        GameState state = session.startNewGame("Mira", "sp_aquafin");
        state.getInventory().addItem("master_orb", 2);

        GameCatalog catalog = session.getCatalog();
        MonsterFactory factory = new MonsterFactory(new DefaultProgressionService());
        Species buglet = catalog.getSpeciesRegistry().findById("sp_gloomlet").orElseThrow();

        // Fill active team to 6
        for (int i = 0; i < 5; i++) {
            state.getTrainer().getTeam().addMonster(factory.createMonster(buglet, 2));
            state.getTrainer().addMonsterToCollection(state.getTrainer().getTeam().getMembers().getLast());
        }
        assertTrue(state.getTrainer().getTeam().isFull());

        Monster wild = factory.createMonster(buglet, 3);
        session.startWildBattle(wild);
        BattleAction throwMasterOrb = BattleAction.createCatchAction(
                state.getTrainer().getTeam().getActiveMonster().getId(),
                wild.getId(),
                "master_orb"
        );

        GameSessionUseCase.TurnOutcome outcome = session.executeBattleTurn(throwMasterOrb);
        assertTrue(outcome.captured());
        assertEquals(BattleOutcome.CAPTURED, outcome.battleResult().getOutcome());
        assertNull(outcome.rewardResult());
        assertEquals(0, state.getTrainer().getTeam().getMembers().getFirst().getExperience());
        assertEquals(6, state.getTrainer().getTeam().size());
        assertEquals(7, state.getTrainer().getCollection().size());
        assertTrue(state.getTrainer().getCollection().contains(wild));
    }
}
