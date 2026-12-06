package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.monster.Monster;

import java.util.Objects;
import java.util.Random;

/**
 * Default turn order resolver:
 * 1. ActionType precedence: SWITCH (3) > CATCH / ITEM / ESCAPE (2) > SKILL (1)
 * 2. Effective Speed, including temporary stat boosts
 * 3. Seeded random tie-breaker
 */
public class DefaultTurnOrderResolver implements TurnOrderResolver {
    private final Random random;

    public DefaultTurnOrderResolver() {
        this(new Random());
    }

    public DefaultTurnOrderResolver(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public boolean isPlayerFirst(Battle battle, BattleAction playerAction, BattleAction enemyAction) {
        return isPlayerFirst(battle, playerAction, enemyAction, 1.0, 1.0);
    }

    @Override
    public boolean isPlayerFirst(
            Battle battle,
            BattleAction playerAction,
            BattleAction enemyAction,
            double playerSpeedModifier,
            double enemySpeedModifier
    ) {
        if (battle == null || playerAction == null) {
            return false;
        }
        if (enemyAction == null) {
            return true;
        }

        int playerTier = actionTier(playerAction.getType());
        int enemyTier = actionTier(enemyAction.getType());
        if (playerTier != enemyTier) {
            return playerTier > enemyTier;
        }

        Monster playerMonster = battle.getPlayerActiveMonster();
        Monster enemyMonster = battle.getEnemyActiveMonster();

        double playerSpeed = effectiveSpeed(playerMonster, playerSpeedModifier);
        double enemySpeed = effectiveSpeed(enemyMonster, enemySpeedModifier);
        if (Double.compare(playerSpeed, enemySpeed) != 0) {
            return playerSpeed > enemySpeed;
        }

        return random.nextBoolean();
    }

    private int actionTier(ActionType type) {
        return switch (type) {
            case SWITCH -> 3;
            case CATCH, ITEM, ESCAPE -> 2;
            case SKILL -> 1;
        };
    }


    private double effectiveSpeed(Monster monster, double speedModifier) {
        if (monster == null) {
            return 0.0;
        }
        double base = monster.getStats().getSpeed() * Math.max(0.1, speedModifier);
        return base;
    }
}
