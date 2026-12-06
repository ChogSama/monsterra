package com.monsterra.application.usecase;

import com.monsterra.application.port.SavePort;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class SaveGameUseCase {
    private final SavePort savePort;
    private final SpeciesRegistry speciesRegistry;

    public SaveGameUseCase(SavePort savePort, SpeciesRegistry speciesRegistry) {
        this.savePort = Objects.requireNonNull(savePort, "Save port cannot be null.");
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "Species registry cannot be null.");
    }

    public Optional<SavedGameSummary> findSave(String saveId) {
        return savePort.loadGame(saveId).map(gameState -> toSummary(saveId, gameState));
    }

    public SavedGameSummary createNewGame(
            String saveId,
            String trainerName,
            String starterSpeciesId,
            GameSettings settings
    ) {
        if (saveId == null || saveId.isBlank()) {
            throw new IllegalArgumentException("Save ID cannot be null or blank.");
        }
        if (trainerName == null || trainerName.isBlank()) {
            throw new IllegalArgumentException("Trainer name cannot be null or blank.");
        }
        Species starterSpecies = speciesRegistry.findById(starterSpeciesId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown starter species: " + starterSpeciesId));

        Species starterSpeciesInstance = copySpecies(starterSpecies);
        Monster starter = new MonsterFactory(new DefaultProgressionService())
                .createMonster(saveId + "-starter", starterSpeciesInstance, starterSpeciesInstance.getName(), 1);
        Inventory inventory = new Inventory();
        inventory.addItem("battle_potion", 2);
        inventory.addItem("capture_orb", 3);
        Trainer trainer = new Trainer(
                saveId + "-trainer",
                trainerName,
                new Team(List.of(starter)),
                List.of(starter),
                inventory,
                0,
                List.of()
        );
        GameState gameState = new GameState(
                trainer,
                inventory,
                new WorldProgress("area_starter"),
                settings,
                System.currentTimeMillis()
        );
        savePort.saveGame(saveId, gameState);
        return toSummary(saveId, gameState);
    }

    public boolean deleteSave(String saveId) {
        if (!savePort.hasSave(saveId)) {
            return false;
        }
        savePort.deleteSave(saveId);
        return true;
    }

    private static SavedGameSummary toSummary(String saveId, GameState gameState) {
        Trainer trainer = gameState.getTrainer();
        Monster starter = trainer.getTeam().getMembers().stream()
                .findFirst()
                .orElseGet(() -> trainer.getCollection().stream().findFirst().orElse(null));
        if (starter == null) {
            return new SavedGameSummary(
                    saveId, trainer.getName(), "", "Chưa có MONSTERRA", "NORMAL", 1,
                    trainer.getBadges().size(), gameState.getWorldProgress().getCurrentAreaId());
        }
        return new SavedGameSummary(
                saveId,
                trainer.getName(),
                starter.getSpecies().getId(),
                starter.getNickname(),
                starter.getSpecies().getTypes().getFirst().name(),
                starter.getLevel(),
                trainer.getBadges().size(),
                gameState.getWorldProgress().getCurrentAreaId()
        );
    }

    private static Species copySpecies(Species source) {
        List<Skill> skills = source.getLearnableSkills().stream()
                .map(skill -> new Skill(
                        skill.getId(),
                        skill.getName(),
                        skill.getType(),
                        skill.getPower(),
                        skill.getAccuracy(),
                        skill.getDescription(),
                        skill.getSlot(),
                        skill.getCategory(),
                        skill.getInitialCooldown(),
                        skill.getEffects()
                ))
                .toList();
        return new Species(
                source.getId(),
                source.getName(),
                source.getBaseStats(),
                source.getTypes(),
                skills,
                source.getDescription(),
                source.getTier()
        );
    }
}