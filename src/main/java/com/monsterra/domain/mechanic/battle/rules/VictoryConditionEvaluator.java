package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.monster.Monster;

/**
 * Evaluates win/loss/ongoing conditions for an active {@link Battle}.
 */
public class VictoryConditionEvaluator {

    public boolean isPlayerDefeated(Battle battle) {
        if (battle == null || battle.getPlayerTrainer() == null) {
            return true;
        }
        return !battle.getPlayerTrainer().getTeam().hasAliveMonster();
    }

    public boolean isEnemyDefeated(Battle battle) {
        if (battle == null) {
            return true;
        }
        if (battle.isWild()) {
            Monster wild = battle.getWildMonster();
            return wild == null || wild.isFainted();
        }
        if (battle.getEnemyTrainer() == null) {
            return true;
        }
        return !battle.getEnemyTrainer().getTeam().hasAliveMonster();
    }

    public BattleOutcome evaluateOutcome(Battle battle) {
        boolean playerLost = isPlayerDefeated(battle);
        boolean enemyLost = isEnemyDefeated(battle);

        if (playerLost && enemyLost) {
            return BattleOutcome.DRAW;
        }
        if (enemyLost) {
            return BattleOutcome.PLAYER_WIN;
        }
        if (playerLost) {
            return BattleOutcome.PLAYER_LOSE;
        }
        return BattleOutcome.ONGOING;
    }
}
