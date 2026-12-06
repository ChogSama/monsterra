package com.monsterra.application.usecase;

import com.monsterra.application.port.SavePort;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.state.GameState;
import com.monsterra.infra.loader.JsonSpeciesRegistry;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleUseCaseTest {
    @Test
    void submitsSkillAndReturnsUpdatedBattleSnapshot() {
        BattleUseCase battleUseCase = newBattleUseCase();
        BattleUseCase.BattleView before = battleUseCase.startWildBattle(
                "Ada",
                combatant("starter", "Starter", 80, 35),
                combatant("wild", "Wild", 80, 25)
        );

        BattleUseCase.BattleView after = battleUseCase.submit(BattleUseCase.BattleCommand.skill(0));

        assertTrue(after.actionAccepted());
        assertEquals(before.player().moves().getFirst().cooldown(), after.player().moves().getFirst().cooldown());
        assertTrue(after.opponent().hp() < before.opponent().hp());
        assertFalse(after.events().isEmpty());
    }

    @Test
    void rejectsUnknownSkillWithoutResolvingOpponentTurn() {
        BattleUseCase battleUseCase = newBattleUseCase();
        BattleUseCase.BattleView before = battleUseCase.startWildBattle(
                "Ada",
                combatant("starter", "Starter", 80, 35),
                combatant("wild", "Wild", 80, 25)
        );

        BattleUseCase.BattleView after = battleUseCase.submit(BattleUseCase.BattleCommand.skill(4));

        assertFalse(after.actionAccepted());
        assertEquals(before.player().hp(), after.player().hp());
        assertEquals(before.opponent().hp(), after.opponent().hp());
        assertEquals(before.player().moves().getFirst().cooldown(), after.player().moves().getFirst().cooldown());
    }

    @Test
    void grantsExperienceCandyWithoutApplyingExperienceToTheMonster() {
        BattleUseCase battleUseCase = newBattleUseCase();
        battleUseCase.startWildBattle(
                "Ada",
                combatant("starter", "Starter", 100, 100),
                combatant("wild", "Wild", 1, 10)
        );

        BattleUseCase.BattleView result = battleUseCase.submit(BattleUseCase.BattleCommand.skill(0));

        assertTrue(result.finished());
        assertEquals("PLAYER_WIN", result.outcome());
        assertEquals(120, result.experienceAwarded());
        assertEquals(1, result.experienceCandiesAwarded());
        assertEquals(0, result.moneyAwarded());
        assertEquals(0, result.player().experience());
    }

    @Test
    void usesCatalogSpeciesWithoutMutatingSharedMoveDefinitions() {
        BattleUseCase battleUseCase = newBattleUseCase(new JsonSpeciesRegistry());
        BattleUseCase.CombatantSetup sp_aquafin = combatant("sp_aquafin", "sp_aquafin", 50, 35);
        BattleUseCase.CombatantSetup sp_pyrodillo = combatant("sp_pyrodillo", "sp_pyrodillo", 48, 25);

        BattleUseCase.BattleView firstBattle = battleUseCase.startWildBattle("Ada", sp_aquafin, sp_pyrodillo);
        battleUseCase.submit(BattleUseCase.BattleCommand.skill(0));
        BattleUseCase.BattleView nextBattle = battleUseCase.startWildBattle("Ada", sp_aquafin, sp_pyrodillo);

        assertEquals(2, firstBattle.player().moves().size());
        assertEquals("Basic Attack", firstBattle.player().moves().getFirst().name());
        assertEquals(0, nextBattle.player().moves().getFirst().cooldown());
    }

    @Test
    void loadsAndPersistsTrainerProgressForSaveSlotBattles() {
        SpeciesRegistry speciesRegistry = new JsonSpeciesRegistry();
        TestSavePort savePort = new TestSavePort();
        SaveGameUseCase saveGameUseCase = new SaveGameUseCase(savePort, speciesRegistry);
        saveGameUseCase.createNewGame("slot-1", "Ada", "sp_aquafin", new com.monsterra.common.settings.GameSettings());
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(new DefaultProgressionService());
        BattleUseCase battleUseCase = new BattleUseCase(
                new DefaultBattleEngine(new Random(7)),
                new BattleRewardUseCase(progressionUseCase),
                progressionUseCase,
                speciesRegistry,
                savePort
        );

        BattleUseCase.BattleView initial = battleUseCase.startWildBattle(
                "slot-1",
                "Ada",
                combatant("sp_aquafin", "sp_aquafin", 50, 100),
                combatant("wild", "Wild", 1, 10)
        );
        BattleUseCase.BattleView result = battleUseCase.submit(BattleUseCase.BattleCommand.skill(0));
        GameState restored = savePort.loadGame("slot-1").orElseThrow();
        Monster savedStarter = restored.getTrainer().getTeam().getMembers().getFirst();

        assertEquals(1, initial.player().level());
        assertEquals(120, result.experienceAwarded());
        assertEquals(1, result.experienceCandiesAwarded());
        assertEquals(0, savedStarter.getExperience());
        assertEquals(1, restored.getInventory().getItemCount(BattleRewardUseCase.EXP_CANDY_ITEM_ID));
        assertEquals(2, restored.getTrainer().getInventory().getItemCount(BattleUseCase.POTION_ITEM_ID));
        assertEquals(0, speciesRegistry.findById("sp_aquafin").orElseThrow()
                .getLearnableSkills().getFirst().getCooldown());
    }

    private static BattleUseCase.CombatantSetup combatant(String key, String name, int hp, int power) {
        return new BattleUseCase.CombatantSetup(
                key,
                name,
                "NORMAL",
                5,
                hp,
                List.of(new BattleUseCase.MoveSetup(key + "-strike", "Strike", "NORMAL", power))
        );
    }

    private static BattleUseCase newBattleUseCase() {
        return newBattleUseCase(SpeciesRegistry.empty());
    }

    private static BattleUseCase newBattleUseCase(SpeciesRegistry speciesRegistry) {
        return newBattleUseCase(speciesRegistry, new TestSavePort());
    }

    private static BattleUseCase newBattleUseCase(SpeciesRegistry speciesRegistry, SavePort savePort) {
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(new DefaultProgressionService());
        BattleRewardUseCase rewardUseCase = new BattleRewardUseCase(progressionUseCase);
        return new BattleUseCase(
                new DefaultBattleEngine(new Random(7)), rewardUseCase, progressionUseCase, speciesRegistry, savePort);
    }

    private static final class TestSavePort implements SavePort {
        private final Map<String, GameState> saves = new HashMap<>();

        @Override
        public void saveGame(String saveId, GameState gameState) {
            saves.put(saveId, gameState);
        }

        @Override
        public Optional<GameState> loadGame(String saveId) {
            return Optional.ofNullable(saves.get(saveId));
        }

        @Override
        public boolean hasSave(String saveId) {
            return saves.containsKey(saveId);
        }

        @Override
        public boolean hasSaveData() {
            return !saves.isEmpty();
        }

        @Override
        public void deleteSave(String saveId) {
            saves.remove(saveId);
        }
    }
}