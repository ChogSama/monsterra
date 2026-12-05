package com.monsterra.application.usecase;

import com.monsterra.common.settings.GameSettings;
import com.monsterra.infra.loader.JsonSpeciesRegistry;
import com.monsterra.infra.persistence.SqliteSaveAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveGameUseCaseTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void createsFindsAndDeletesSavedGameThroughApplicationContract() {
        SaveGameUseCase saveGameUseCase = new SaveGameUseCase(
                new SqliteSaveAdapter(temporaryDirectory.resolve("saves.sqlite")),
                new JsonSpeciesRegistry()
        );

        SavedGameSummary created = saveGameUseCase.createNewGame(
                "slot-1", "Kai", "sp_aquafin", new GameSettings());
        SavedGameSummary loaded = saveGameUseCase.findSave("slot-1").orElseThrow();

        assertEquals("Kai", created.trainerName());
        assertEquals("sp_aquafin", loaded.starterSpeciesId());
        assertEquals(1, loaded.level());
        assertEquals("area_starter", loaded.areaId());
        assertTrue(saveGameUseCase.deleteSave("slot-1"));
        assertFalse(saveGameUseCase.findSave("slot-1").isPresent());
        assertFalse(saveGameUseCase.deleteSave("slot-missing"));
    }
}