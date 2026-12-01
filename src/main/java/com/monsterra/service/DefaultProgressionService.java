package com.monsterra.service;

import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.Stats;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Default implementation of {@link ProgressionService}.
 *
 * <p>Responsibilities:</p>
 * <ul>
 *     <li>EXP thresholds for levels 1-100 (tiered curve from the gameplay design document).</li>
 *     <li>Applying one or more consecutive level ups from a single EXP reward.</li>
 *     <li>Recalculating derived stats from the Species base stats and the new level.</li>
 *     <li>Validating and executing Evolution using a {@link SpeciesRegistry}.</li>
 * </ul>
 *
 * <p>The service mutates the supplied {@link Monster} in place, which keeps a single owned instance
 * per Monster and avoids duplicate ownership records.</p>
 */
public class DefaultProgressionService implements ProgressionService {

    /** Maximum level a Monster can reach in the initial release. */
    public static final int MAX_LEVEL = 100;

    /** EXP required to move from level 1 to level 2. */
    public static final int LEVEL_ONE_REQUIRED_EXP = 100;

    /** Stat growth applied per level: stat = floor(base * (1 + 0.05 * (level - 1))). */
    public static final double STAT_GROWTH_PER_LEVEL = 0.05;

    private final SpeciesRegistry speciesRegistry;

    /**
     * Creates a service without evolution data. Evolution checks will report that no target species
     * is registered until a registry is supplied.
     */
    public DefaultProgressionService() {
        this(SpeciesRegistry.empty());
    }

    /**
     * Creates a service backed by the given species registry.
     *
     * @param speciesRegistry registry used to resolve evolution targets
     */
    public DefaultProgressionService(SpeciesRegistry speciesRegistry) {
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "Species registry cannot be null.");
    }

    /**
     * Returns the EXP required to advance from {@code currentLevel} to the next level.
     *
     * <p>Curve (Tier Multiplier 1.0):</p>
     * <ul>
     *     <li>Level 1: 100</li>
     *     <li>Levels 2-19: 75 + 50 * (level - 1)</li>
     *     <li>Levels 20-39: 525 + 50 * (level - 20)</li>
     *     <li>Levels 40-59: 1050 + 100 * (level - 40)</li>
     *     <li>Levels 60-79: 2550 + 100 * (level - 60)</li>
     *     <li>Levels 80-99: 4550 + 100 * (level - 80)</li>
     * </ul>
     *
     * @param currentLevel the current level
     * @return the EXP required for the next level, or 0 at {@link #MAX_LEVEL}
     */
    public int expToNextLevel(int currentLevel) {
        validateLevel(currentLevel, "Current level");
        if (currentLevel >= MAX_LEVEL) {
            return 0;
        }
        if (currentLevel == 1) {
            return LEVEL_ONE_REQUIRED_EXP;
        }
        if (currentLevel < 20) {
            return 75 + 50 * (currentLevel - 1);
        }
        if (currentLevel < 40) {
            return 525 + 50 * (currentLevel - 20);
        }
        if (currentLevel < 60) {
            return 1050 + 100 * (currentLevel - 40);
        }
        if (currentLevel < 80) {
            return 2550 + 100 * (currentLevel - 60);
        }
        return 4550 + 100 * (currentLevel - 80);
    }

    /**
     * Returns the total accumulated EXP required to reach {@code targetLevel} from level 1.
     *
     * @param targetLevel the target level
     * @return total EXP required to reach the target level
     */
    public int totalExpToLevel(int targetLevel) {
        validateLevel(targetLevel, "Target level");
        int total = 0;
        for (int level = 1; level < targetLevel; level++) {
            total += expToNextLevel(level);
        }
        return total;
    }

    /**
     * Checks whether the Monster has enough EXP for at least one level up.
     *
     * @param monster the Monster to inspect
     * @return true when a level up is available
     */
    public boolean canLevelUp(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        return monster.getLevel() < MAX_LEVEL
                && monster.getExperience() >= expToNextLevel(monster.getLevel());
    }

    @Override
    public void grantExperience(Monster monster, int exp) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (exp < 0) {
            throw new IllegalArgumentException("Experience award cannot be negative.");
        }
        if (exp == 0 || monster.getLevel() >= MAX_LEVEL) {
            return;
        }
        monster.addExperience(exp);
    }

    @Override
    public List<LevelUpResult> processLevelUp(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        List<LevelUpResult> results = new ArrayList<>();

        while (monster.getLevel() < MAX_LEVEL
                && monster.getExperience() >= expToNextLevel(monster.getLevel())) {
            int previousLevel = monster.getLevel();
            Stats previousStats = monster.getStats();
            int currentHp = monster.getCurrentHp();
            int requiredExp = expToNextLevel(previousLevel);

            monster.setExperience(monster.getExperience() - requiredExp);
            monster.setLevel(previousLevel + 1);

            Stats newStats = statsForLevel(monster.getSpecies(), monster.getLevel());
            monster.setStats(newStats);
            monster.setCurrentHp(preservedHpAfterGrowth(currentHp, previousStats.getMaxHp(), newStats.getMaxHp()));

            results.add(new LevelUpResult(previousLevel, monster.getLevel(), previousStats, newStats));
        }

        if (monster.getLevel() >= MAX_LEVEL) {
            monster.setExperience(0);
        }
        return results;
    }

    @Override
    public boolean canEvolve(Monster monster) {
        if (monster == null) {
            return false;
        }
        Species species = monster.getSpecies();
        if (!species.canEvolveAt(monster.getLevel())) {
            return false;
        }
        return speciesRegistry.findById(species.getTargetSpeciesId())
                .filter(target -> !target.equals(species))
                .isPresent();
    }

    @Override
    public EvolutionResult evolve(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Species currentSpecies = monster.getSpecies();

        if (!currentSpecies.canEvolveAt(monster.getLevel())) {
            return EvolutionResult.failure(
                    "Monster has not reached the required level to evolve from " + currentSpecies.getName() + ".");
        }

        String targetSpeciesId = currentSpecies.getTargetSpeciesId();
        Optional<Species> targetSpecies = speciesRegistry.findById(targetSpeciesId);
        if (targetSpecies.isEmpty()) {
            return EvolutionResult.failure("Evolution target species is not registered: " + targetSpeciesId + ".");
        }
        if (targetSpecies.get().equals(currentSpecies)) {
            return EvolutionResult.failure("Evolution target must differ from the current species.");
        }

        int currentHp = monster.getCurrentHp();
        Species evolvedSpecies = targetSpecies.get();

        // Mutate the existing instance so ownership, identity, and history are preserved.
        monster.setSpecies(evolvedSpecies);
        Stats evolvedStats = statsForLevel(evolvedSpecies, monster.getLevel());
        monster.setStats(evolvedStats);
        monster.setCurrentHp(Math.min(currentHp, evolvedStats.getMaxHp()));

        return EvolutionResult.success(
                monster,
                currentSpecies.getName() + " evolved into " + evolvedSpecies.getName() + "!");
    }

    /**
     * Calculates the derived stats for a species at a given level.
     *
     * @param species the species whose base stats are used
     * @param level the level to derive stats for
     * @return the derived stats
     */
    public Stats statsForLevel(Species species, int level) {
        Objects.requireNonNull(species, "Species cannot be null.");
        validateLevel(level, "Level");
        double growthFactor = 1.0 + STAT_GROWTH_PER_LEVEL * (level - 1);
        return species.getBaseStats().scale(growthFactor);
    }

    private static int preservedHpAfterGrowth(int currentHp, int previousMaxHp, int newMaxHp) {
        if (currentHp <= 0) {
            return 0;
        }
        int gainedMaxHp = Math.max(0, newMaxHp - previousMaxHp);
        return Math.min(newMaxHp, currentHp + gainedMaxHp);
    }

    private static void validateLevel(int level, String label) {
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException(label + " must be between 1 and " + MAX_LEVEL + ".");
        }
    }
}
