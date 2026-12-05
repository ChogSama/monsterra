package com.monsterra.domain.mechanic.reward;

import com.monsterra.domain.model.battle.BattleType;

public final class BattleRewardRules {
    public static final int BASE_EXP_PER_ENEMY_LEVEL = 10;
    public static final int BASE_MONEY_PER_ENEMY_LEVEL = 20;

    private BattleRewardRules() {
    }

    public static int calculateExperience(BattleType type, int enemyLevel) {
        if (type == null || enemyLevel <= 0) {
            return 0;
        }
        double multiplier = switch (type) {
            case WILD -> 1.0;
            case TRAINER -> 1.5;
            case GYM -> 2.0;
            case BOSS -> 3.0;
        };
        return (int) Math.floor(enemyLevel * BASE_EXP_PER_ENEMY_LEVEL * multiplier);
    }

    public static int calculateMoney(BattleType type, int enemyLevel) {
        if (type == null || enemyLevel <= 0) {
            return 0;
        }
        double multiplier = switch (type) {
            case WILD -> 0.0;
            case TRAINER -> 1.0;
            case GYM -> 2.5;
            case BOSS -> 5.0;
        };
        return (int) Math.floor(enemyLevel * BASE_MONEY_PER_ENEMY_LEVEL * multiplier);
    }
}