package com.monsterra.infra.persistence;

import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteSaveAdapterTest {
    @TempDir
    Path temporaryDirectory;

    private Path databasePath;
    private SqliteSaveAdapter saveAdapter;

    @BeforeEach
    void setUp() {
        databasePath = temporaryDirectory.resolve("monsterra.sqlite");
        saveAdapter = new SqliteSaveAdapter(databasePath);
    }

    @Test
    void savesAndRestoresCompleteGameState() {
        GameState gameState = gameState();

        saveAdapter.saveGame("slot-1", gameState);

        GameState restored = saveAdapter.loadGame("slot-1").orElseThrow();
        assertEquals("Kai", restored.getTrainer().getName());
        assertEquals(275, restored.getTrainer().getMoney());
        assertEquals(1, restored.getTrainer().getTeam().size());
        assertEquals("monster-1", restored.getTrainer().getTeam().getMembers().getFirst().getId());
        assertEquals(2, restored.getInventory().getItemCount("potion"));
        assertEquals("area_forest", restored.getWorldProgress().getCurrentAreaId());
        assertTrue(restored.getWorldProgress().isAreaUnlocked("area_cave"));
        assertTrue(restored.getWorldProgress().isBossDefeated("boss-1"));
        assertEquals(3, restored.getWorldProgress().getStoryStep());
        assertEquals(0.35, restored.getSettings().getMusicVolume());
        assertEquals("FAST", restored.getSettings().getTextSpeed());
        assertFalse(restored.getSettings().isAutoSaveEnabled());
        assertTrue(restored.getSaveTimestamp() > 0);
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
    void reportsMalformedSavePayload() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO game_saves (save_id, payload, updated_at) VALUES (?, ?, ?)")) {
            statement.setString(1, "slot-broken");
            statement.setString(2, "{invalid json");
            statement.setLong(3, 1);
            statement.executeUpdate();
            statement.setString(1, "slot-incomplete");
            statement.setString(2, "{}");
            statement.setLong(3, 1);
            statement.executeUpdate();
        }

        assertThrows(IllegalStateException.class, () -> saveAdapter.loadGame("slot-broken"));
        assertThrows(IllegalStateException.class, () -> saveAdapter.loadGame("slot-incomplete"));
    }

    private static GameState gameState() {
        Stats stats = new Stats(60, 35, 30, 30, 25, 30);
        Species species = new Species("species-1", "Aquafin", stats, List.of(Type.WATER));
        Monster monster = new Monster("monster-1", species, 8);
        Team team = new Team(List.of(monster));
        Inventory inventory = new Inventory();
        inventory.addItem("potion", 2);
        Trainer trainer = new Trainer(
                "trainer-1", "Kai", team, List.of(monster), inventory, 275, List.of("badge-1"));

        WorldProgress worldProgress = new WorldProgress("area_forest");
        worldProgress.unlockArea("area_cave");
        worldProgress.recordBossDefeated("boss-1");
        worldProgress.setStoryStep(3);
        GameSettings settings = new GameSettings(0.35, 0.6, "FAST", false);
        return new GameState(trainer, inventory, worldProgress, settings, 1);
    }
}