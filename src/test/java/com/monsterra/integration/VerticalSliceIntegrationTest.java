package com.monsterra.integration;

import com.monsterra.ai.AdaptiveBattleAI;
import com.monsterra.ai.Difficulty;
import com.monsterra.battle.engine.DefaultBattleEngine;
import com.monsterra.exception.GameException;
import com.monsterra.exception.PersistenceException;
import com.monsterra.model.GameState;
import com.monsterra.model.battle.ActionType;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.battle.BattleOutcome;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Species;
import com.monsterra.persistence.SqliteSaveService;
import com.monsterra.service.ApplicationState;
import com.monsterra.service.BattleRewardService;
import com.monsterra.service.CollectionService;
import com.monsterra.service.DefaultProgressionService;
import com.monsterra.service.EncounterService;
import com.monsterra.service.EvolutionResult;
import com.monsterra.service.GameDataCatalog;
import com.monsterra.service.GameSessionService;
import com.monsterra.service.MonsterFactory;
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

    private GameSessionService createDeterministicSession(Path dbPath, double encounterRoll) {
        GameDataCatalog catalog = GameDataCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService(catalog.getSpeciesRegistry());
        CollectionService collection = new CollectionService();
        BattleRewardService reward = new BattleRewardService(progression);

        Random fixedRandom = new Random(12345L) {
            @Override
            public double nextDouble() {
                return encounterRoll;
            }
        };

        DefaultBattleEngine battleEngine = new DefaultBattleEngine(fixedRandom);
        AdaptiveBattleAI ai = new AdaptiveBattleAI(Difficulty.NORMAL, fixedRandom);
        SqliteSaveService saveService = new SqliteSaveService(dbPath, catalog, progression);
        MonsterFactory factory = new MonsterFactory(progression);
        EncounterService encounter = new EncounterService(catalog.getSpeciesRegistry(), factory, fixedRandom);

        return new GameSessionService(
                catalog,
                progression,
                collection,
                reward,
                battleEngine,
                ai,
                saveService,
                encounter,
                factory
        );
    }

    @Test
    void it01AndIt02NewGameValidationAndInitialization() {
        Path dbPath = tempDir.resolve("it01.db");
        GameSessionService session = createDeterministicSession(dbPath, 0.0);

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
    void it06ToIt08AndIt03FullVerticalSliceExploreBattleProgressionSaveAndContinue() {
        Path dbPath = tempDir.resolve("it08.db");
        GameSessionService session = createDeterministicSession(dbPath, 0.0);

        GameState initial = session.startNewGame("Lyra", "sp_pyrodillo");
        Monster starter = initial.getTrainer().getTeam().getActiveMonster();
        starter.setLevel(7);
        starter.setExperience(360); // Needs 375 for Lv. 8 -> 15 EXP away from Level 8 & evolution!

        // IT-06 & IT-07: Move to Verdant Trail and trigger wild encounter
        session.moveToArea("area_verdant_trail");
        GameSessionService.ExploreResult explore = session.exploreCurrentArea();
        assertTrue(explore.encounterTriggered());
        assertEquals(ApplicationState.BATTLE, session.getApplicationState());
        assertNotNull(session.getActiveBattle());

        // Saving during active battle must be rejected (MODULE_CONTRACT §7.2)
        assertThrows(GameException.class, session::saveCurrentGame);

        // Fight until victory using the strongest legal SKILL (with AI driving enemy turns)
        GameSessionService.TurnOutcome finalOutcome = null;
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
        assertTrue(starter.getLevel() >= 8);
        assertTrue(session.canMonsterEvolve(starter));

        // Confirm evolution
        EvolutionResult evo = session.confirmEvolution(starter.getId());
        assertTrue(evo.isSuccess());
        assertEquals("sp_ignisaur", starter.getSpecies().getId());

        int levelAfterWin = starter.getLevel();
        int expAfterWin = starter.getExperience();
        int hpAfterWin = starter.getCurrentHp();

        session.saveCurrentGame();

        // IT-03: Restore into a brand-new GameSessionService ("Continue" after restart)
        GameSessionService restartedSession = createDeterministicSession(dbPath, 0.0);
        GameState restored = restartedSession.continueGame(null);

        assertEquals(ApplicationState.EXPLORATION, restartedSession.getApplicationState());
        assertEquals("Lyra", restored.getTrainer().getName());
        assertEquals("area_verdant_trail", restored.getWorldProgress().getCurrentAreaId());
        Monster restoredStarter = restored.getTrainer().getTeam().getActiveMonster();
        assertEquals("sp_ignisaur", restoredStarter.getSpecies().getId());
        assertEquals(levelAfterWin, restoredStarter.getLevel());
        assertEquals(expAfterWin, restoredStarter.getExperience());
        assertEquals(hpAfterWin, restoredStarter.getCurrentHp());
    }

    @Test
    void it04FailedLoadDoesNotReplaceActiveSession() {
        Path dbPath = tempDir.resolve("it04.db");
        GameSessionService session = createDeterministicSession(dbPath, 0.0);
        session.startNewGame("ActivePlayer", "sp_aquafin");

        assertThrows(PersistenceException.class, () -> session.continueGame("non-existent-slot"));
        assertNotNull(session.getCurrentGameState());
        assertEquals("ActivePlayer", session.getCurrentGameState().getTrainer().getName());
        assertEquals(ApplicationState.EXPLORATION, session.getApplicationState());
    }

    @Test
    void it09TeamDefeatRecoversSafelyAtStarterCamp() {
        Path dbPath = tempDir.resolve("it09.db");
        GameSessionService session = createDeterministicSession(dbPath, 0.0);
        GameState state = session.startNewGame("Kai", "sp_leafelin");
        session.moveToArea("area_whispering_woods");

        Monster starter = state.getTrainer().getTeam().getActiveMonster();
        starter.setCurrentHp(1); // Will faint on first hit

        GameDataCatalog catalog = session.getCatalog();
        Species sp = catalog.getSpeciesRegistry().findById("sp_noctraven").orElseThrow();
        MonsterFactory factory = new MonsterFactory(new DefaultProgressionService(catalog.getSpeciesRegistry()));
        Monster strongWild = factory.createMonster(sp, 10);

        session.startWildBattle(strongWild);
        BattleAction tackle = session.getLegalPlayerActions().stream()
                .filter(a -> a.getType() == ActionType.SKILL)
                .findFirst()
                .orElseThrow();

        GameSessionService.TurnOutcome outcome = session.executeBattleTurn(tackle);
        assertEquals(BattleOutcome.PLAYER_LOSE, outcome.battleResult().getOutcome());
        assertTrue(outcome.recoveredFromDefeat());
        assertEquals(ApplicationState.EXPLORATION, outcome.applicationState());
        assertEquals("area_starter", state.getWorldProgress().getCurrentAreaId());
        assertEquals(starter.getMaxHp(), starter.getCurrentHp());
    }

    @Test
    void it14AndIt15CaptureRoutesToTeamThenStorageWhenFull() {
        Path dbPath = tempDir.resolve("it15.db");
        GameSessionService session = createDeterministicSession(dbPath, 0.0);
        GameState state = session.startNewGame("Mira", "sp_aquafin");
        state.getInventory().addItem("master_orb", 2);

        GameDataCatalog catalog = session.getCatalog();
        MonsterFactory factory = new MonsterFactory(new DefaultProgressionService(catalog.getSpeciesRegistry()));
        Species buglet = catalog.getSpeciesRegistry().findById("sp_gloomlet").orElseThrow();

        // Fill active team to 6
        for (int i = 0; i < 5; i++) {
            state.getTrainer().getTeam().addMonster(factory.createMonster(buglet, 2));
            state.getTrainer().addMonsterToCollection(state.getTrainer().getTeam().getMembers().getLast());
        }
        assertTrue(state.getTrainer().getTeam().isFull());

        Monster wild = factory.createMonster(buglet, 3);
        session.startWildBattle(wild);
        BattleAction throwMasterOrb = BattleAction.createItemAction(
                state.getTrainer().getTeam().getActiveMonster().getId(),
                wild.getId(),
                "master_orb"
        );

        GameSessionService.TurnOutcome outcome = session.executeBattleTurn(throwMasterOrb);
        assertTrue(outcome.captured());
        assertEquals(BattleOutcome.PLAYER_WIN, outcome.battleResult().getOutcome());
        assertEquals(6, state.getTrainer().getTeam().size());
        assertEquals(7, state.getTrainer().getCollection().size());
        assertTrue(state.getTrainer().getCollection().contains(wild));
    }
}
