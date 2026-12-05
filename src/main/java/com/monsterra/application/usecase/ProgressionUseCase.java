package com.monsterra.application.usecase;

import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.mechanic.progression.EvolutionResult;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.mechanic.progression.ProgressionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;

import java.util.List;
import java.util.Objects;

public final class ProgressionUseCase {
    private final ProgressionService progressionService;
    private final SpeciesRegistry speciesRegistry;

    public ProgressionUseCase(ProgressionService progressionService, SpeciesRegistry speciesRegistry) {
        this.progressionService = Objects.requireNonNull(progressionService, "Progression service cannot be null.");
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "Species registry cannot be null.");
    }

    public List<LevelUpResult> awardExperience(Monster monster, int experience) {
        progressionService.grantExperience(monster, experience);
        return progressionService.processLevelUp(monster);
    }

    public int expToNextLevel(int currentLevel) {
        return progressionService.expToNextLevel(currentLevel);
    }

    public boolean canEvolve(Monster monster) {
        if (monster == null) {
            return false;
        }
        return progressionService.canEvolve(monster, findEvolutionTarget(monster));
    }

    public EvolutionResult evolve(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Species currentSpecies = monster.getSpecies();
        if (!currentSpecies.canEvolveAt(monster.getLevel())) {
            return progressionService.evolve(monster, null);
        }

        String targetSpeciesId = currentSpecies.getTargetSpeciesId();
        Species targetSpecies = findEvolutionTarget(monster);
        if (targetSpecies == null) {
            return EvolutionResult.failure("Evolution target species is not registered: "
                    + targetSpeciesId + ".");
        }
        return progressionService.evolve(monster, targetSpecies);
    }

    private Species findEvolutionTarget(Monster monster) {
        String targetSpeciesId = monster.getSpecies().getTargetSpeciesId();
        if (targetSpeciesId == null || targetSpeciesId.isBlank()) {
            return null;
        }
        return speciesRegistry.findById(targetSpeciesId).orElse(null);
    }
}