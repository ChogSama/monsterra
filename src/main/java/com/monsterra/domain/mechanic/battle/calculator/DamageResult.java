package com.monsterra.domain.mechanic.battle.calculator;

/**
 * Immutable result of calculating a skill's damage against a defender.
 *
 * @param damage final damage dealt (0 when missed, immune, or zero-power skill)
 * @param typeMultiplier elemental type effectiveness multiplier
 * @param critical whether the hit landed as a critical hit
 * @param stab whether Same-Type Attack Bonus applied
 * @param hit whether the attack passed accuracy check
 * @param immune whether the defender was immune (typeMultiplier == 0.0)
 */
public record DamageResult(
        int damage,
        double typeMultiplier,
        boolean critical,
        boolean stab,
        boolean hit,
        boolean immune
) {
    public static DamageResult missed() {
        return new DamageResult(0, 1.0, false, false, false, false);
    }

    public static DamageResult immuneResult() {
        return new DamageResult(0, 0.0, false, false, true, true);
    }

    public static DamageResult statusOnly(double typeMultiplier) {
        return new DamageResult(0, typeMultiplier, false, false, true, typeMultiplier == 0.0);
    }
}
