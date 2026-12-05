package com.monsterra.domain.mechanic.battle.ai;

import java.util.Objects;

/**
 * Strategy configuration per {@link Difficulty} tier governing randomness,
 * item/switch permissions, healing thresholds, and adaptive pattern weighting.
 */
public final class AIStrategyProfile {
    private final Difficulty difficulty;
    private final double randomness;
    private final boolean allowItems;
    private final boolean allowSwitching;
    private final double patternWeight;
    private final double healHpThreshold;
    private final double switchThreshold;
    private final int minHistoryForAdaptation;

    public AIStrategyProfile(
            Difficulty difficulty,
            double randomness,
            boolean allowItems,
            boolean allowSwitching,
            double patternWeight,
            double healHpThreshold,
            double switchThreshold,
            int minHistoryForAdaptation
    ) {
        this.difficulty = Objects.requireNonNull(difficulty, "Difficulty cannot be null.");
        this.randomness = Math.clamp(randomness, 0.0, 1.0);
        this.allowItems = allowItems;
        this.allowSwitching = allowSwitching;
        this.patternWeight = Math.clamp(patternWeight, 0.0, 1.0);
        this.healHpThreshold = Math.clamp(healHpThreshold, 0.05, 0.95);
        this.switchThreshold = switchThreshold;
        this.minHistoryForAdaptation = Math.max(1, minHistoryForAdaptation);
    }

    /**
     * Returns the standard profile for a given {@link Difficulty} level:
     * <ul>
     *   <li>{@code EASY} (Wild Monster / Quái): basic skill selection with randomness, no items/switches/adaptation.</li>
     *   <li>{@code NORMAL} (NPC Trainer): considers HP, type advantage, STAB, basic items &amp; defensive switches.</li>
     *   <li>{@code HARD} (Gym Leader): full adaptive AI with PatternAnalyzer counter-play and tactical switching.</li>
     *   <li>{@code BOSS} (Boss / Ace Gym): deterministic peak adaptive strategy with strong lethal/counter priority.</li>
     * </ul>
     */
    public static AIStrategyProfile forDifficulty(Difficulty difficulty) {
        Objects.requireNonNull(difficulty, "Difficulty cannot be null.");
        return switch (difficulty) {
            case EASY -> new AIStrategyProfile(Difficulty.EASY, 0.65, false, false, 0.0, 0.25, 999.0, 99);
            case NORMAL -> new AIStrategyProfile(Difficulty.NORMAL, 0.18, true, true, 0.0, 0.35, 24.0, 99);
            case HARD -> new AIStrategyProfile(Difficulty.HARD, 0.05, true, true, 0.85, 0.42, 14.0, 2);
            case BOSS -> new AIStrategyProfile(Difficulty.BOSS, 0.0, true, true, 1.0, 0.45, 11.0, 2);
        };
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public double getRandomness() {
        return randomness;
    }

    public boolean isAllowItems() {
        return allowItems;
    }

    public boolean isAllowSwitching() {
        return allowSwitching;
    }

    public double getPatternWeight() {
        return patternWeight;
    }

    public double getHealHpThreshold() {
        return healHpThreshold;
    }

    public double getSwitchThreshold() {
        return switchThreshold;
    }

    public int getMinHistoryForAdaptation() {
        return minHistoryForAdaptation;
    }
}
