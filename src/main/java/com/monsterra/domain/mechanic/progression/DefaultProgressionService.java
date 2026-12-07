package com.monsterra.domain.mechanic.progression;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Tier;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Default implementation of {@link ProgressionService}.
 *
 * <p>Responsibilities:</p>
 * <ul>
 *     <li>EXP thresholds for levels 1-100 (tiered curve from the gameplay design document).</li>
 *     <li>Applying one or more consecutive level ups from a single EXP reward.</li>
 *     <li>Recalculating derived stats from the Species base stats, level, and Ascension Phase.</li>
 *     <li>Applying permanent stat growth when a Monster ascends.</li>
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

    public DefaultProgressionService() {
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
    @Override
    public int expToNextLevel(int currentLevel) {
        return expToNextLevel(currentLevel, Tier.COMMON);
    }

    @Override
    public int expToNextLevel(int currentLevel, Tier tier) {
        validateLevel(currentLevel, "Current level");
        Objects.requireNonNull(tier, "Tier cannot be null.");
        if (currentLevel >= MAX_LEVEL) {
            return 0;
        }
        int baseExp;
        if (currentLevel == 1) {
            baseExp = LEVEL_ONE_REQUIRED_EXP;
        } else if (currentLevel < 20) {
            baseExp = 75 + 50 * (currentLevel - 1);
        } else if (currentLevel < 40) {
            baseExp = 525 + 50 * (currentLevel - 20);
        } else if (currentLevel < 60) {
            baseExp = 1050 + 100 * (currentLevel - 40);
        } else if (currentLevel < 80) {
            baseExp = 2550 + 100 * (currentLevel - 60);
        } else {
            baseExp = 4550 + 100 * (currentLevel - 80);
        }
        return (int) Math.floor(baseExp * tier.getMultiplier());
    }

    /**
     * Returns the total accumulated EXP required to reach {@code targetLevel} from level 1.
     *
     * @param targetLevel the target level
     * @return total EXP required to reach the target level
     */
    public int totalExpToLevel(int targetLevel) {
        return totalExpToLevel(targetLevel, Tier.COMMON);
    }

    public int totalExpToLevel(int targetLevel, Tier tier) {
        validateLevel(targetLevel, "Target level");
        int total = 0;
        for (int level = 1; level < targetLevel; level++) {
            total += expToNextLevel(level, tier);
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
        return monster.getLevel() < monster.getLevelCap()
                && monster.getExperience() >= expToNextLevel(monster.getLevel(), monster.getSpecies().getTier());
    }

    @Override
    public void grantExperience(Monster monster, int exp) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (exp < 0) {
            throw new IllegalArgumentException("Experience award cannot be negative.");
        }
        if (exp == 0 || monster.getLevel() >= monster.getLevelCap()) {
            return;
        }
        monster.addExperience(exp);
    }

    @Override
    public int deductExperience(Monster monster, int exp) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (exp < 0) {
            throw new IllegalArgumentException("Experience deduction cannot be negative.");
        }
        int phaseStartLevel = monster.getAscensionPhase() * 20;
        int minimumLevel = Math.max(1, phaseStartLevel);
        int phaseExperience = monster.getExperience();
        for (int level = minimumLevel; level < monster.getLevel(); level++) {
            phaseExperience += expToNextLevel(level, monster.getSpecies().getTier());
        }
        int actualDeduction = Math.min(exp, phaseExperience);
        int remainingPhaseExperience = phaseExperience - actualDeduction;
        int previousLevel = monster.getLevel();
        int level = minimumLevel;
        while (level < monster.getLevel() && level < monster.getLevelCap()) {
            int requiredExp = expToNextLevel(level, monster.getSpecies().getTier());
            if (remainingPhaseExperience < requiredExp) {
                break;
            }
            remainingPhaseExperience -= requiredExp;
            level++;
        }
        monster.setLevel(level);
        monster.setExperience(remainingPhaseExperience);
        if (level != previousLevel) {
            monster.setStats(statsForLevel(monster.getSpecies(), level, monster.getAscensionPhase()));
        }
        return actualDeduction;
    }

    @Override
    public List<LevelUpResult> processLevelUp(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        List<LevelUpResult> results = new ArrayList<>();

        while (monster.getLevel() < monster.getLevelCap()
                && monster.getExperience() >= expToNextLevel(monster.getLevel(), monster.getSpecies().getTier())) {
            int previousLevel = monster.getLevel();
            Stats previousStats = monster.getStats();
            int currentHp = monster.getCurrentHp();
            int requiredExp = expToNextLevel(previousLevel, monster.getSpecies().getTier());

            monster.setExperience(monster.getExperience() - requiredExp);
            monster.setLevel(previousLevel + 1);

            if (monster.getLevel() == MAX_LEVEL && monster.getAscensionPhase() == 4) {
                monster.setAscensionPhase(5);
            }

            Stats newStats = statsForLevel(monster.getSpecies(), monster.getLevel(), monster.getAscensionPhase());
            monster.setStats(newStats);
            monster.setCurrentHp(preservedHpAfterGrowth(currentHp, previousStats.getMaxHp(), newStats.getMaxHp()));

            results.add(new LevelUpResult(previousLevel, monster.getLevel(), previousStats, newStats));
        }

        if (monster.getLevel() >= monster.getLevelCap()) {
            monster.setExperience(0);
        }
        return results;
    }

    @Override
    public void applyAscension(Monster monster) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (monster.getAscensionPhase() >= 4) {
            throw new IllegalStateException("Ascension to Phase 5 is automatic at Level 100.");
        }

        int previousPhase = monster.getAscensionPhase();
        int currentHp = monster.getCurrentHp();
        Stats previousStats = monster.getStats();
        monster.setAscensionPhase(previousPhase + 1);
        Stats ascendedStats = statsForLevel(monster.getSpecies(), monster.getLevel(), monster.getAscensionPhase());
        monster.setStats(ascendedStats);
        monster.setCurrentHp(preservedHpAfterGrowth(currentHp, previousStats.getMaxHp(), ascendedStats.getMaxHp()));
    }

    /**
     * Calculates the derived stats for a species at a given level.
     *
     * @param species the species whose base stats are used
     * @param level the level to derive stats for
     * @return the derived stats
     */
    public Stats statsForLevel(Species species, int level) {
        return statsForLevel(species, level, 0);
    }

    @Override
    public Stats statsForLevel(Species species, int level, int ascensionPhase) {
        Objects.requireNonNull(species, "Species cannot be null.");
        validateLevel(level, "Level");
        if (ascensionPhase < 0 || ascensionPhase > 5) {
            throw new IllegalArgumentException("Ascension phase must be between 0 and 5.");
        }
        // Main-series style curve: HP = floor(2*B*L/100) + L + 10, other stats = floor(2*B*L/100) + 5.
        // Ascension keeps its +20% per phase on top.
        double ascensionFactor = 1.0 + 0.20 * ascensionPhase;
        Stats baseStats = species.getBaseStats();
        int maxHp = (int) Math.floor((Math.floor(2.0 * baseStats.getMaxHp() * level / 100.0) + level + 10) * ascensionFactor);
        int attack = scaledStat(baseStats.getAttack(), level, ascensionFactor);
        int defense = scaledStat(baseStats.getDefense(), level, ascensionFactor);
        int speed = scaledStat(baseStats.getSpeed(), level, ascensionFactor);
        int criticalGrowth = Math.max(0, ascensionPhase - 2);
        double critRate = 5.0 + 2.5 * criticalGrowth * (criticalGrowth + 1);
        double critDamage = 150.0 + 5.0 * criticalGrowth * (criticalGrowth + 1);
        return new Stats(
                maxHp,
                attack,
                defense,
                speed,
                critRate,
                critDamage
        );
    }

    private static int scaledStat(int base, int level, double ascensionFactor) {
        return (int) Math.floor((Math.floor(2.0 * base * level / 100.0) + 5) * ascensionFactor);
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
