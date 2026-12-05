package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;

import java.util.Objects;
import java.util.Random;

/**
 * Standard escape calculator based on speed ratio and repeated escape attempts.
 */
public class StandardRunCalculator implements RunCalculator {
    private final Random random;

    public StandardRunCalculator() {
        this(new Random());
    }

    public StandardRunCalculator(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public boolean canEscape(Monster playerMonster, Monster enemyMonster, int escapeAttempts) {
        if (playerMonster == null || enemyMonster == null) {
            return true;
        }
        int playerSpeed = playerMonster.getStats().getSpeed();
        int enemySpeed = Math.max(1, enemyMonster.getStats().getSpeed());
        if (playerSpeed >= enemySpeed) {
            return true;
        }
        int attempts = Math.max(1, escapeAttempts);
        double odds = ((playerSpeed * 128.0) / enemySpeed + 30.0 * attempts) / 256.0;
        if (odds >= 1.0) {
            return true;
        }
        return random.nextDouble() < odds;
    }
}
