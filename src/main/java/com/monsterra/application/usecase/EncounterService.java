package com.monsterra.application.usecase;

import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.world.AreaDefinition;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Evaluates wild encounter triggers and spawns wild Monsters from an area's configured encounter table.
 */
public class EncounterService {

    private final SpeciesRegistry speciesRegistry;
    private final MonsterFactory monsterFactory;
    private final Random random;

    public EncounterService(SpeciesRegistry speciesRegistry, MonsterFactory monsterFactory) {
        this(speciesRegistry, monsterFactory, new Random());
    }

    public EncounterService(SpeciesRegistry speciesRegistry, MonsterFactory monsterFactory, Random random) {
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "SpeciesRegistry cannot be null.");
        this.monsterFactory = Objects.requireNonNull(monsterFactory, "MonsterFactory cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    /**
     * Rolls for a wild encounter in the given area.
     *
     * @param area the area currently being explored
     * @return a spawned wild {@link Monster} when an encounter triggers, or empty otherwise
     */
    public Optional<Monster> tryGenerateWildEncounter(AreaDefinition area) {
        Objects.requireNonNull(area, "Area cannot be null.");
        if (!area.supportsWildEncounters()) {
            return Optional.empty();
        }
        if (random.nextDouble() >= area.getEncounterRate()) {
            return Optional.empty();
        }
        return Optional.of(spawnWildMonster(area));
    }

    /**
     * Deterministically or randomly spawns a wild Monster from an eligible area's encounter table.
     */
    public Monster spawnWildMonster(AreaDefinition area) {
        Objects.requireNonNull(area, "Area cannot be null.");
        if (!area.supportsWildEncounters()) {
            throw new GameException("Area '" + area.getName() + "' does not support wild encounters.");
        }

        AreaDefinition.EncounterEntry selected = pickWeightedEntry(area.getEncounters());
        Species species = speciesRegistry.findById(selected.speciesId())
                .orElseThrow(() -> new GameException("Unknown encounter species: " + selected.speciesId()));

        int levelRange = area.getMaxLevel() - area.getMinLevel() + 1;
        int level = area.getMinLevel() + (levelRange > 1 ? random.nextInt(levelRange) : 0);
        return monsterFactory.createMonster(species, level);
    }

    private AreaDefinition.EncounterEntry pickWeightedEntry(List<AreaDefinition.EncounterEntry> entries) {
        int totalWeight = entries.stream().mapToInt(AreaDefinition.EncounterEntry::weight).sum();
        int roll = random.nextInt(totalWeight);
        int cumulative = 0;
        for (AreaDefinition.EncounterEntry entry : entries) {
            cumulative += entry.weight();
            if (roll < cumulative) {
                return entry;
            }
        }
        return entries.getLast();
    }
}
