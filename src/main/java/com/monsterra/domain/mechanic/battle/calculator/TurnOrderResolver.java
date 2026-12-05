package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;

/**
 * Determines which side acts first during simultaneous turn resolution.
 */
public interface TurnOrderResolver {

    /**
     * Resolves action priority for a turn.
     *
     * @param battle current battle
     * @param playerAction player's chosen action
     * @param enemyAction enemy's chosen action
     * @return true if the player's action executes before the enemy's action
     */
    boolean isPlayerFirst(Battle battle, BattleAction playerAction, BattleAction enemyAction);

    /**
     * Resolves action priority taking temporary in-battle speed modifiers into account.
     */
    default boolean isPlayerFirst(
            Battle battle,
            BattleAction playerAction,
            BattleAction enemyAction,
            double playerSpeedModifier,
            double enemySpeedModifier
    ) {
        return isPlayerFirst(battle, playerAction, enemyAction);
    }
}
