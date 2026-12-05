package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;

/**
 * Strategy interface for determining whether a flee (RUN) attempt succeeds in wild battles.
 */
public interface RunCalculator {

    /**
     * Evaluates whether a run attempt succeeds.
     *
     * @param playerMonster active player monster
     * @param enemyMonster active enemy monster
     * @param escapeAttempts number of run attempts already made in this battle (1-based)
     * @return true if escape succeeds, false otherwise
     */
    boolean canEscape(Monster playerMonster, Monster enemyMonster, int escapeAttempts);
}
