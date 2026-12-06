package com.monsterra.infra.persistence;

import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.exception.PersistenceException;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;
import com.monsterra.infra.loader.JsonGameCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteSaveAdapterTest {

    @TempDir
    Path temporaryDirectory;

    private JsonGameCatalog catalog;
    private DefaultProgressionService progression;
    private MonsterFactory factory;
    private Path databasePath;
    private SqliteSaveAdapter saveAdapter;

    @BeforeEach
    void setUp() {
        catalog = JsonGameCatalog.loadDefault();
        progression = new DefaultProgressionService();
        factory = new MonsterFactory(progression);
        databasePath = temporaryDirectory.resolve("monsterra.sqlite");
        saveAdapter = new SqliteSaveAdapter(databasePath, catalog, progression);
    }

    @Test
    void savesAndRestoresCompleteGameState() {
        Species pyrodillo = catalog.getSpeciesRegistry().findById("sp_pyrodillo").orElseThrow();
        Monster starter = factory.createMonster("m-starter", pyrodillo, "Pyro", 25);
        starter.setAscensionPhase(1);
        starter.setStats(progression.statsForLevel(pyrodillo, 25, 1));
        starter.setExperience(75);
        starter.setCurrentHp(42);
        starter.setStatusEffect(StatusEffect.BURN);

        Trainer trainer = new Trainer("t-01", "Ash");
        trainer.addMoney(1250);
        trainer.addBadge("badge_1");
        trainer.getTeam().addMonster(starter);
        trainer.addMonsterToCollection(starter);
        trainer.getInventory().addItem("potion", 4);
        trainer.getInventory().addItem("pokeball", 3);

        WorldProgress worldProgress = new WorldProgress("area_verdant_trail");
        worldProgress.unlockArea("area_whispering_woods");
        worldProgress.recordGymDefeated("gym_verdant");
        worldProgress.unlockRegion("region_starter_valley");
        worldProgress.recordBossDefeated("boss_1");
        worldProgress.setStoryStep(2);
        worldProgress.setGameCompleted(true);

        GameSettings settings = new GameSettings(0.6, 0.9, "FAST", false);
        GameState original = new GameState(trainer, trainer.getInventory(), worldProgress, settings, 0);

        assertFalse(saveAdapter.hasSaveData());
        saveAdapter.saveGame("slot-1", original);
        assertTrue(saveAdapter.hasSaveData());
        assertTrue(saveAdapter.getSaveMetadata("slot-1").isPresent());

        GameState restored = saveAdapter.loadGame("slot-1").orElseThrow();
        assertEquals("Ash", restored.getTrainer().getName());
        assertEquals(1250, restored.getTrainer().getMoney());
        assertTrue(restored.getTrainer().hasBadge("badge_1"));
        assertEquals(1, restored.getTrainer().getTeam().size());
        assertEquals(1, restored.getTrainer().getCollection().size());

        Monster restoredMonster = restored.getTrainer().getTeam().getActiveMonster();
        assertEquals("m-starter", restoredMonster.getId());
        assertEquals("Pyro", restoredMonster.getNickname());
        assertEquals(25, restoredMonster.getLevel());
        assertEquals(1, restoredMonster.getAscensionPhase());
        assertEquals(75, restoredMonster.getExperience());
        assertEquals(42, restoredMonster.getCurrentHp());
        assertEquals(StatusEffect.BURN, restoredMonster.getStatusEffect());
        assertEquals(starter.getSkills().stream().map(skill -> skill.getId()).toList(),
                restoredMonster.getSkills().stream().map(skill -> skill.getId()).toList());

        assertEquals(4, restored.getInventory().getItemCount("potion"));
        assertEquals(3, restored.getInventory().getItemCount("pokeball"));
        assertEquals("area_verdant_trail", restored.getWorldProgress().getCurrentAreaId());
        assertTrue(restored.getWorldProgress().isAreaUnlocked("area_whispering_woods"));
        assertTrue(restored.getWorldProgress().isGymDefeated("gym_verdant"));
        assertTrue(restored.getWorldProgress().isRegionUnlocked("region_starter_valley"));
        assertTrue(restored.getWorldProgress().isBossDefeated("boss_1"));
        assertEquals(2, restored.getWorldProgress().getStoryStep());
        assertTrue(restored.getWorldProgress().isGameCompleted());
        assertEquals("FAST", restored.getSettings().getTextSpeed());
        assertFalse(restored.getSettings().isAutoSaveEnabled());

        saveAdapter.deleteSave("slot-1");
        assertFalse(saveAdapter.hasSaveData());
    }

    @Test
    void returnsEmptyForMissingSlotAndReportsSaveAvailability() {
        assertTrue(saveAdapter.loadGame("slot-missing").isEmpty());
        assertFalse(saveAdapter.hasSave("slot-missing"));
        assertFalse(saveAdapter.hasSaveData());

        saveAdapter.saveGame("slot-1", gameState());

        assertTrue(saveAdapter.hasSave("slot-1"));
        assertTrue(saveAdapter.hasSaveData());
    }

    @Test
    void deletesOnlyRequestedSaveSlot() {
        saveAdapter.saveGame("slot-1", gameState());
        saveAdapter.saveGame("slot-2", gameState());

        saveAdapter.deleteSave("slot-1");

        assertTrue(saveAdapter.loadGame("slot-1").isEmpty());
        assertTrue(saveAdapter.hasSave("slot-2"));
        assertTrue(saveAdapter.hasSaveData());
    }

    @Test
    void reportsMalformedOrCorruptedSavePayload() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO save_slots (save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp, payload_json)
                    VALUES ('bad-slot', 1, 't1', 'Broken', 'area_starter', 1000, '{not valid json')
                    """);
            statement.executeUpdate("""
                    INSERT INTO save_slots (save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp, payload_json)
                    VALUES ('bad-ver', 99, 't1', 'Old', 'area_starter', 1000, '{}')
                    """);
        }

        assertThrows(PersistenceException.class, () -> saveAdapter.loadGame("bad-slot"));
        assertThrows(PersistenceException.class, () -> saveAdapter.loadGame("bad-ver"));
    }

    private GameState gameState() {
        Species species = catalog.getSpeciesRegistry().findById("sp_aquafin").orElseThrow();
        Monster monster = factory.createMonster("monster-1", species, "Aqua", 5);
        Trainer trainer = new Trainer("trainer-1", "Kai");
        trainer.getTeam().addMonster(monster);
        trainer.addMonsterToCollection(monster);
        trainer.getInventory().addItem("potion", 2);

        WorldProgress worldProgress = new WorldProgress("area_starter");
        worldProgress.unlockArea("area_verdant_trail");
        worldProgress.recordBossDefeated("boss-1");
        worldProgress.setStoryStep(3);
        GameSettings settings = new GameSettings(0.35, 0.6, "FAST", false);
        return new GameState(trainer, trainer.getInventory(), worldProgress, settings, 1);
    }
}
