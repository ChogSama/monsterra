package com.monsterra.domain.mechanic.reward;

import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Tier;

import java.util.Objects;
import java.util.Random;

public final class BattleRewardRules {
    public static final int BASE_EXP_YIELD = 100;
    public static final int BASE_GOLD_REWARD = 100;
    public static final int EXP_PER_CANDY = 1_000;

    private BattleRewardRules() {
    }

    public static int calculateExperience(BattleType type, int enemyLevel) {
        if (type == null) {
            return 0;
        }
        return calculateExperienceYield(Tier.COMMON, enemyLevel);
    }

    public static int calculateExperienceYield(Tier tier, int enemyLevel) {
        if (tier == null || enemyLevel < 1) {
            return 0;
        }
        return (int) Math.floor(BASE_EXP_YIELD * tier.getMultiplier() * (1.0 + 0.05 * (enemyLevel - 1)));
    }

    public static int calculateExperienceCandies(int totalExperienceYield) {
        if (totalExperienceYield <= 0) {
            return 0;
        }
        return Math.max(1, totalExperienceYield / EXP_PER_CANDY);
    }

    public static int calculateMoney(BattleType type, int enemyLevel) {
        return calculateMoney(type, Tier.COMMON, enemyLevel);
    }

    public static int calculateMoney(BattleType type, Tier tier, int enemyLevel) {
        if (type == null || tier == null || enemyLevel < 1 || type == BattleType.WILD) {
            return 0;
        }
        return (int) Math.floor(BASE_GOLD_REWARD * tier.getMultiplier() * (1.0 + 0.05 * (enemyLevel - 1)));
    }

    public static int calculateTypeStoneQuantity(Tier tier, Random random) {
        Objects.requireNonNull(random, "Random cannot be null.");
        if (tier == null) {
            return 0;
        }
        return switch (tier) {
            case COMMON -> 1;
            case ELITE -> random.nextBoolean() ? 1 : 2;
            case EPIC -> 2;
            case LEGENDARY -> random.nextBoolean() ? 2 : 3;
            case MYTHICAL -> 3;
        };
    }
}