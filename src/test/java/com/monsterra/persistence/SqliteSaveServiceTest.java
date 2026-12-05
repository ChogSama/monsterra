package com.monsterra.persistence;

import com.monsterra.exception.PersistenceException;
import com.monsterra.model.GameState;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.StatusEffect;
import com.monsterra.model.player.Trainer;
import com.monsterra.model.world.GameSettings;
import com.monsterra.model.world.WorldProgress;
import com.monsterra.service.DefaultProgressionService;
import com.monsterra.service.GameDataCatalog;
import com.monsterra.service.MonsterFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class SqliteSaveServiceTest {

    @TempDir
    Path tempDir;

    private SqliteSaveService createService(Path dbPath) {
        GameDataCatalog catalog = GameDataCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService(catalog.getSpeciesRegistry());
        return new SqliteSaveService(dbPath, catalog, progression);
    }

    @Test
    void savesAndRestoresCompleteGameState() {
        Path dbPath = tempDir.resolve("test-save.db");
        GameDataCatalog catalog = GameDataCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService(catalog.getSpeciesRegistry());
        MonsterFactory factory = new MonsterFactory(progression);
        SqliteSaveService saveService = new SqliteSaveService(dbPath, catalog, progression);

        assertFalse(saveService.hasSaveData());

        Species pyrodillo = catalog.getSpeciesRegistry().findById("sp_pyrodillo").orElseThrow();
        Monster starter = factory.createMonster("m-starter", pyrodillo, "Pyro", 6);
        starter.setExperience(75);
        starter.setCurrentHp(42);
        starter.setStatusEffect(StatusEffect.BURN);
        starter.getSkills().getFirst().consumePp();

        Trainer trainer = new Trainer("t-01", "Ash");
        trainer.addMoney(1250);
        trainer.addBadge("badge_1");
        trainer.getTeam().addMonster(starter);
        trainer.addMonsterToCollection(starter);
        trainer.getInventory().addItem("potion", 4);
        trainer.getInventory().addItem("pokeball", 3);

        WorldProgress wp = new WorldProgress("area_verdant_trail");
        wp.unlockArea("area_whispering_woods");
        wp.recordBossDefeated("boss_1");
        wp.setStoryStep(2);

        GameSettings settings = new GameSettings(0.6, 0.9, "FAST", false);
        GameState original = new GameState(trainer, trainer.getInventory(), wp, settings, 0);

        saveService.saveGame("slot-1", original);
        assertTrue(saveService.hasSaveData());
        assertTrue(saveService.getSaveMetadata("slot-1").isPresent());

        GameState restored = saveService.loadGame("slot-1");
        assertEquals("Ash", restored.getTrainer().getName());
        assertEquals(1250, restored.getTrainer().getMoney());
        assertTrue(restored.getTrainer().hasBadge("badge_1"));
        assertEquals(1, restored.getTrainer().getTeam().size());
        assertEquals(1, restored.getTrainer().getCollection().size());

        Monster restoredMon = restored.getTrainer().getTeam().getActiveMonster();
        assertEquals("m-starter", restoredMon.getId());
        assertEquals("Pyro", restoredMon.getNickname());
        assertEquals(6, restoredMon.getLevel());
        assertEquals(75, restoredMon.getExperience());
        assertEquals(42, restoredMon.getCurrentHp());
        assertEquals(StatusEffect.BURN, restoredMon.getStatusEffect());
        assertEquals(
                starter.getSkills().getFirst().getPp(),
                restoredMon.getSkills().getFirst().getPp()
        );

        assertEquals(4, restored.getInventory().getItemCount("potion"));
        assertEquals(3, restored.getInventory().getItemCount("pokeball"));
        assertEquals("area_verdant_trail", restored.getWorldProgress().getCurrentAreaId());
        assertTrue(restored.getWorldProgress().isAreaUnlocked("area_whispering_woods"));
        assertTrue(restored.getWorldProgress().isBossDefeated("boss_1"));
        assertEquals(2, restored.getWorldProgress().getStoryStep());
        assertEquals("FAST", restored.getSettings().getTextSpeed());
        assertFalse(restored.getSettings().isAutoSaveEnabled());

        saveService.deleteSave("slot-1");
        assertFalse(saveService.hasSaveData());
    }

    @Test
    void throwsPersistenceExceptionOnMissingOrCorruptedSave() throws Exception {
        Path dbPath = tempDir.resolve("corrupt.db");
        SqliteSaveService saveService = createService(dbPath);

        PersistenceException missingEx = assertThrows(
                PersistenceException.class,
                () -> saveService.loadGame("missing-slot")
        );
        assertTrue(missingEx.getMessage().contains("SAVE_NOT_FOUND"));

        // Inject corrupted JSON directly into SQLite
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath.toAbsolutePath());
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    INSERT INTO save_slots (save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp, payload_json)
                    VALUES ('bad-slot', 1, 't1', 'Broken', 'area_starter', 1000, '{not valid json')
                    """);
            stmt.executeUpdate("""
                    INSERT INTO save_slots (save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp, payload_json)
                    VALUES ('bad-ver', 99, 't1', 'Old', 'area_starter', 1000, '{}')
                    """);
        }

        assertThrows(PersistenceException.class, () -> saveService.loadGame("bad-slot"));
        assertThrows(PersistenceException.class, () -> saveService.loadGame("bad-ver"));
    }
}
