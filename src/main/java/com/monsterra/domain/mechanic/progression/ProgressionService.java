package com.monsterra.domain.mechanic.progression;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Tier;

import java.util.List;

/**
 * Service interface governing experience awards, level ups, stat scaling, and Monster ascension.
 */
public interface ProgressionService {

    /**
     * Returns the experience required to advance from the current level.
     *
     * @param currentLevel the current level
     * @return the experience threshold for the next level
     */
    int expToNextLevel(int currentLevel);

    int expToNextLevel(int currentLevel, Tier tier);

    /**
     * Awards experience points to a target Monster.
     *
     * @param monster the recipient Monster
     * @param exp the amount of experience points to grant
     */
    void grantExperience(Monster monster, int exp);

    int deductExperience(Monster monster, int exp);

    /**
     * Evaluates whether the Monster has accumulated enough EXP to level up and applies all
     * consecutive level-ups if applicable.
     *
     * @param monster the Monster to check and level up
     * @return a list of level-up results for each level gained (empty if no level gained)
     */
    List<LevelUpResult> processLevelUp(Monster monster);

    /**
     * Calculates the derived stats for a species at a given level.
     *
     * @param species the species whose base stats are used
     * @param level   the level to derive stats for
     * @return the derived stats
     */
    Stats statsForLevel(Species species, int level);

    /**
     * Calculates derived stats at a specific Ascension Phase.
     */
    Stats statsForLevel(Species species, int level, int ascensionPhase);

    /**
     * Applies one manual Ascension and recalculates the Monster's stats.
     */
    void applyAscension(Monster monster);
}
