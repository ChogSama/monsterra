package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Read-only snapshot of observable combat state passed to the AI to make decisions.
 * Never exposes hidden opponent bench/inventory state.
 */
public class BattleSnapshot {
    private final Monster playerMonster;
    private final Monster enemyMonster;
    private final List<BattleAction> legalActions;
    private final int currentTurn;
    private final BattleType battleType;
    private final List<BattleEvent> battleHistory;
    private final List<Monster> enemyTeam;

    public BattleSnapshot(Monster playerMonster, Monster enemyMonster, List<BattleAction> legalActions, int currentTurn) {
        this(playerMonster, enemyMonster, legalActions, currentTurn, null, Collections.emptyList(), Collections.emptyList());
    }

    public BattleSnapshot(
            Monster playerMonster,
            Monster enemyMonster,
            List<BattleAction> legalActions,
            int currentTurn,
            BattleType battleType,
            List<BattleEvent> battleHistory,
            List<Monster> enemyTeam
    ) {
        this.playerMonster = playerMonster;
        this.enemyMonster = enemyMonster;
        this.legalActions = legalActions != null ? List.copyOf(legalActions) : Collections.emptyList();
        this.currentTurn = Math.max(1, currentTurn);
        this.battleType = battleType;
        this.battleHistory = battleHistory != null ? List.copyOf(battleHistory) : Collections.emptyList();
        this.enemyTeam = enemyTeam != null ? List.copyOf(enemyTeam) : Collections.emptyList();
    }

    /**
     * Builds an observation snapshot from an active {@link Battle} without leaking hidden player bench state.
     */
    public static BattleSnapshot fromBattle(
            Battle battle,
            List<BattleAction> legalActions,
            List<BattleEvent> battleHistory
    ) {
        Objects.requireNonNull(battle, "Battle cannot be null.");
        List<Monster> ownTeam = battle.getEnemyTrainer() != null
                ? battle.getEnemyTrainer().getTeam().getMembers()
                : Collections.emptyList();
        return new BattleSnapshot(
                battle.getPlayerActiveMonster(),
                battle.getEnemyActiveMonster(),
                legalActions,
                battle.getTurnNumber(),
                battle.getType(),
                battleHistory,
                ownTeam
        );
    }

    public Monster getPlayerMonster() {
        return playerMonster;
    }

    public Monster getEnemyMonster() {
        return enemyMonster;
    }

    public List<BattleAction> getLegalActions() {
        return legalActions;
    }

    public int getCurrentTurn() {
        return currentTurn;
    }

    public BattleType getBattleType() {
        return battleType;
    }

    public List<BattleEvent> getBattleHistory() {
        return battleHistory;
    }

    public List<Monster> getEnemyTeam() {
        return enemyTeam;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BattleSnapshot that = (BattleSnapshot) o;
        return currentTurn == that.currentTurn &&
                battleType == that.battleType &&
                Objects.equals(playerMonster, that.playerMonster) &&
                Objects.equals(enemyMonster, that.enemyMonster) &&
                Objects.equals(legalActions, that.legalActions) &&
                Objects.equals(battleHistory, that.battleHistory) &&
                Objects.equals(enemyTeam, that.enemyTeam);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerMonster, enemyMonster, legalActions, currentTurn, battleType, battleHistory, enemyTeam);
    }

    @Override
    public String toString() {
        return "BattleSnapshot{" +
                "turn=" + currentTurn +
                ", battleType=" + battleType +
                ", playerMonster=" + (playerMonster != null ? playerMonster.getNickname() : "none") +
                ", enemyMonster=" + (enemyMonster != null ? enemyMonster.getNickname() : "none") +
                ", legalActionCount=" + legalActions.size() +
                ", historySize=" + battleHistory.size() +
                ", enemyTeamSize=" + enemyTeam.size() +
                '}';
    }
}
