package com.monsterra.domain.model.monster;

/**
 * Monster rarity tier and its gameplay scaling multiplier.
 */
public enum Tier {
    COMMON(1.0),
    ELITE(1.2),
    EPIC(1.5),
    LEGENDARY(1.8),
    MYTHICAL(2.0);

    private final double multiplier;

    Tier(double multiplier) {
        this.multiplier = multiplier;
    }

    public double getMultiplier() {
        return multiplier;
    }
}