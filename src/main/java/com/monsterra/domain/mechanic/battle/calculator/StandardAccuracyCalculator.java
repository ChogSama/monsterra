package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;

import java.util.Objects;
import java.util.Random;

/**
 * Standard accuracy roll implementation based on {@link Skill#getAccuracy()}.
 */
public class StandardAccuracyCalculator implements AccuracyCalculator {
    private final Random random;

    public StandardAccuracyCalculator() {
        this(new Random());
    }

    public StandardAccuracyCalculator(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public boolean isHit(Monster attacker, Monster defender, Skill skill) {
        if (attacker == null || defender == null || skill == null) {
            return false;
        }
        int accuracy = skill.getAccuracy();
        if (defender.hasStatusEffect(com.monsterra.domain.model.monster.StatusEffect.EVASION)) {
            double evasion = Math.clamp(defender.getStatusEffectValue(
                    com.monsterra.domain.model.monster.StatusEffect.EVASION), 0.0, 100.0);
            accuracy = (int) Math.floor(accuracy * (1.0 - evasion / 100.0));
        }
        if (accuracy >= 100) {
            return true;
        }
        if (accuracy <= 0) {
            return false;
        }
        return random.nextInt(100) < accuracy;
    }
}
