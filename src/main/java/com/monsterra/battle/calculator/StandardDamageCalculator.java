package com.monsterra.battle.calculator;

import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.StatusEffect;
import com.monsterra.util.TypeEffectivenessMatrix;

import java.util.Objects;
import java.util.Random;

/**
 * Standard turn-based damage calculator integrating accuracy, STAB, burn penalty,
 * type effectiveness via {@link TypeEffectivenessMatrix}, critical hits, and variance.
 */
public class StandardDamageCalculator implements DamageCalculator {
    public static final double DEFAULT_CRIT_CHANCE = 1.0 / 16.0;
    private static final double STAB_MULTIPLIER = 1.5;
    private static final double CRIT_MULTIPLIER = 1.5;
    private static final double BURN_ATTACK_PENALTY = 0.5;

    private final AccuracyCalculator accuracyCalculator;
    private final Random random;
    private final double critChance;

    public StandardDamageCalculator() {
        this(new Random());
    }

    public StandardDamageCalculator(Random random) {
        this(new StandardAccuracyCalculator(random), random, DEFAULT_CRIT_CHANCE);
    }

    public StandardDamageCalculator(AccuracyCalculator accuracyCalculator, Random random, double critChance) {
        this.accuracyCalculator = Objects.requireNonNull(accuracyCalculator, "AccuracyCalculator cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
        this.critChance = Math.clamp(critChance, 0.0, 1.0);
    }

    @Override
    public DamageResult calculate(
            Monster attacker,
            Monster defender,
            Skill skill,
            double attackModifier,
            double defenseModifier
    ) {
        if (attacker == null || defender == null || skill == null) {
            throw new IllegalArgumentException("Attacker, defender, and skill must not be null.");
        }

        if (!accuracyCalculator.isHit(attacker, defender, skill)) {
            return DamageResult.missed();
        }

        double typeMultiplier = TypeEffectivenessMatrix.getMultiplier(skill.getType(), defender.getTypes());
        if (typeMultiplier == 0.0) {
            return DamageResult.immuneResult();
        }

        if (skill.getPower() <= 0) {
            return DamageResult.statusOnly(typeMultiplier);
        }

        double effectiveAttack = Math.max(1.0, attacker.getStats().getAttack() * Math.max(0.1, attackModifier));
        double effectiveDefense = Math.max(1.0, defender.getStats().getDefense() * Math.max(0.1, defenseModifier));

        double levelFactor = (2.0 * attacker.getLevel() / 5.0) + 2.0;
        double baseDamage = ((levelFactor * skill.getPower() * (effectiveAttack / effectiveDefense)) / 50.0) + 2.0;

        boolean stab = attacker.getTypes().contains(skill.getType());
        double stabFactor = stab ? STAB_MULTIPLIER : 1.0;
        double burnFactor = attacker.getStatusEffect() == StatusEffect.BURN ? BURN_ATTACK_PENALTY : 1.0;

        boolean critical = critChance > 0.0 && random.nextDouble() < critChance;
        double critFactor = critical ? CRIT_MULTIPLIER : 1.0;

        double variance = 0.85 + (0.15 * random.nextDouble());
        int finalDamage = Math.max(1, (int) Math.floor(
                baseDamage * stabFactor * burnFactor * typeMultiplier * critFactor * variance
        ));

        return new DamageResult(finalDamage, typeMultiplier, critical, stab, true, false);
    }
}
