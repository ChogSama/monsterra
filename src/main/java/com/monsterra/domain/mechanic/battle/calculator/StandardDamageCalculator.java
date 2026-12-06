package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;

import java.util.Objects;
import java.util.Random;

/**
 * Calculates direct damage using the Battle ATK, skill multiplier, DEF, critical stats, and Type.
 */
public class StandardDamageCalculator implements DamageCalculator {
    public static final double DEFAULT_CRIT_CHANCE = 1.0 / 16.0;

    private final AccuracyCalculator accuracyCalculator;
    private final Random random;
    private final Double critChanceOverride;

    public StandardDamageCalculator() {
        this(new Random());
    }

    public StandardDamageCalculator(Random random) {
        this(new StandardAccuracyCalculator(random), random, null);
    }

    public StandardDamageCalculator(AccuracyCalculator accuracyCalculator, Random random, double critChance) {
        this(accuracyCalculator, random, Math.clamp(critChance, 0.0, 1.0), true);
    }

    private StandardDamageCalculator(
            AccuracyCalculator accuracyCalculator,
            Random random,
            Double critChanceOverride
    ) {
        this(accuracyCalculator, random, critChanceOverride, true);
    }

    private StandardDamageCalculator(
            AccuracyCalculator accuracyCalculator,
            Random random,
            Double critChanceOverride,
            boolean ignored
    ) {
        this.accuracyCalculator = Objects.requireNonNull(accuracyCalculator, "AccuracyCalculator cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
        this.critChanceOverride = critChanceOverride;
    }

    @Override
    public DamageResult calculate(
            Monster attacker,
            Monster defender,
            Skill skill,
            double attackModifier,
            double defenseModifier
    ) {
        return calculate(attacker, defender, skill, attackModifier, defenseModifier, 1.0, 1.0);
    }

    @Override
    public DamageResult calculate(
            Monster attacker,
            Monster defender,
            Skill skill,
            double attackModifier,
            double defenseModifier,
            double critRateModifier,
            double critDamageModifier
    ) {
        if (attacker == null || defender == null || skill == null) {
            throw new IllegalArgumentException("Attacker, defender, and skill must not be null.");
        }

        if (skill.getSlot() != com.monsterra.domain.model.monster.SkillSlot.BASIC_ATTACK
                && !accuracyCalculator.isHit(attacker, defender, skill)) {
            return DamageResult.missed();
        }

        double typeMultiplier = TypeEffectivenessMatrix.getMultiplier(skill.getType(), defender.getTypes());
        if (typeMultiplier == 0.0) {
            return DamageResult.immuneResult();
        }

        if (skill.getPower() <= 0) {
            return DamageResult.statusOnly(typeMultiplier);
        }

        double effectiveAttack = Math.max(0.0, attacker.getStats().getAttack() * attackModifier);
        double effectiveDefense = Math.max(0.0, defender.getStats().getDefense() * defenseModifier);
        double baseDamage = effectiveAttack * (skill.getPower() / 100.0)
                * (100.0 / (100.0 + effectiveDefense));

        double critChance = critChanceOverride != null
                ? critChanceOverride
                : attacker.getStats().getCritRate() * Math.max(0.0, critRateModifier) / 100.0;
        critChance = Math.clamp(critChance, 0.0, 1.0);
        boolean critical = critChance > 0.0 && random.nextDouble() < critChance;
        double critFactor = critical
                ? attacker.getStats().getCritDamage() * Math.max(0.0, critDamageModifier) / 100.0
                : 1.0;
        double speciesSkillBonus = skill.getSlot() == com.monsterra.domain.model.monster.SkillSlot.SPECIES_SKILL
                && attacker.getTypes().contains(com.monsterra.domain.model.monster.Type.NORMAL) ? 1.1 : 1.0;
        double protectionFactor = defender.hasStatusEffect(com.monsterra.domain.model.monster.StatusEffect.PROTECTION)
                ? Math.clamp(1.0 - defender.getStatusEffectValue(
                        com.monsterra.domain.model.monster.StatusEffect.PROTECTION) / 100.0, 0.0, 1.0)
                : 1.0;
        double calculatedDamage = baseDamage * critFactor * typeMultiplier * speciesSkillBonus * protectionFactor;
        int finalDamage = protectionFactor == 0.0 ? 0 : Math.max(1, (int) Math.floor(calculatedDamage));

        return new DamageResult(finalDamage, typeMultiplier, critical, false, true, false);
    }
}
