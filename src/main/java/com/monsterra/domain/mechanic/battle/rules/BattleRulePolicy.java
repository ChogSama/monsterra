package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.ItemType;

/**
 * Encapsulates approved gameplay action policies per {@link BattleType} (BAT-003, CAP-001).
 */
public class BattleRulePolicy {
    private final boolean allowBossRun;
    private final boolean allowBossItems;

    public BattleRulePolicy() {
        this(false, true);
    }

    public BattleRulePolicy(boolean allowBossRun, boolean allowBossItems) {
        this.allowBossRun = allowBossRun;
        this.allowBossItems = allowBossItems;
    }

    public boolean isAllowBossRun() {
        return allowBossRun;
    }

    public boolean isAllowBossItems() {
        return allowBossItems;
    }

    public boolean isActionAllowed(BattleType battleType, ActionType actionType) {
        if (battleType == null || actionType == null) {
            return false;
        }
        return switch (actionType) {
            case SKILL, SWITCH -> true;
            case RUN -> isRunAllowed(battleType);
            case ITEM -> battleType != BattleType.BOSS || allowBossItems;
        };
    }

    public boolean isRunAllowed(BattleType battleType) {
        if (battleType == null) {
            return false;
        }
        return switch (battleType) {
            case WILD -> true;
            case TRAINER, GYM -> false;
            case BOSS -> allowBossRun;
        };
    }

    public boolean isCaptureAllowed(BattleType battleType) {
        return battleType == BattleType.WILD;
    }

    public boolean isItemAllowed(BattleType battleType, ItemType itemType) {
        if (battleType == null || itemType == null) {
            return false;
        }
        if (itemType == ItemType.KEY_ITEM) {
            return false;
        }
        if (itemType == ItemType.POKEBALL) {
            return isCaptureAllowed(battleType);
        }
        return battleType != BattleType.BOSS || allowBossItems;
    }
}
