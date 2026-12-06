package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;

/**
 * Strategy interface for calculating skill damage in combat.
 */
public interface DamageCalculator {

    /**
     * Calculates damage using neutral (1.0) temporary attack and defense modifiers.
     */
    default DamageResult calculate(Monster attacker, Monster defender, Skill skill) {
        return calculate(attacker, defender, skill, 1.0, 1.0);
    }

    /**
     * Calculates damage with temporary in-battle attack and defense multipliers.
     *
     * @param attacker attacking monster
     * @param defender defending monster
     * @param skill skill executed
     * @param attackModifier temporary attack multiplier (e.g., from STAT_BOOST items)
     * @param defenseModifier temporary defense multiplier
     * @return calculated {@link DamageResult}
     */
    DamageResult calculate(
            Monster attacker,
            Monster defender,
            Skill skill,
            double attackModifier,
            double defenseModifier
    );

    default DamageResult calculate(
            Monster attacker,
            Monster defender,
            Skill skill,
            double attackModifier,
            double defenseModifier,
            double critRateModifier,
            double critDamageModifier
    ) {
        return calculate(attacker, defender, skill, attackModifier, defenseModifier);
    }
}
