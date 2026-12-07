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
            case CATCH -> isCaptureAllowed(battleType);
            case ESCAPE -> isEscapeAllowed(battleType);
            case ITEM -> true;
        };
    }

    public boolean isEscapeAllowed(BattleType battleType) {
        if (battleType == null) {
            return false;
        }
        return switch (battleType) {
            case WILD, TRAINER -> true;
            case GYM, BOSS -> false;
        };
    }

    public boolean isCaptureAllowed(BattleType battleType) {
        return battleType == BattleType.WILD;
    }

    public boolean isItemAllowed(BattleType battleType, ItemType itemType) {
        if (battleType == null || itemType == null) {
            return false;
        }
        // healing and status-cure items may be used in any battle; capture balls go through CATCH
        return itemType == ItemType.POTION || itemType == ItemType.STATUS_CURE;
    }
}
