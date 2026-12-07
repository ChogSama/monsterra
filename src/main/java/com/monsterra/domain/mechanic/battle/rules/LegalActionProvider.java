package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.mechanic.battle.engine.BattleActionValidator;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Generates authoritative lists of legal {@link BattleAction}s for Player or AI,
 * backed directly by {@link BattleActionValidator}.
 */
public class LegalActionProvider {
    private final BattleActionValidator validator;

    public LegalActionProvider(BattleActionValidator validator) {
        this.validator = Objects.requireNonNull(validator, "BattleActionValidator cannot be null.");
    }

    public List<BattleAction> getLegalActionsForPlayer(Battle battle) {
        if (battle == null || battle.isFinished()) {
            return List.of();
        }
        return buildLegalActions(
                battle,
                battle.getPlayerActiveMonster(),
                battle.getEnemyActiveMonster(),
                battle.getPlayerTrainer(),
                true
        );
    }

    public List<BattleAction> getLegalActionsForEnemy(Battle battle) {
        if (battle == null || battle.isFinished()) {
            return List.of();
        }
        return buildLegalActions(
                battle,
                battle.getEnemyActiveMonster(),
                battle.getPlayerActiveMonster(),
                battle.getEnemyTrainer(),
                false
        );
    }

    private List<BattleAction> buildLegalActions(
            Battle battle,
            Monster actor,
            Monster opponent,
            Trainer ownerTrainer,
            boolean isPlayer
    ) {
        if (actor == null) {
            return List.of();
        }

        List<BattleAction> candidates = new ArrayList<>();

        // Skills against active opponent
        if (opponent != null && opponent.canFight()) {
            for (Skill skill : actor.getSkills()) {
                BattleAction skillAction = BattleAction.createSkillAction(
                        actor.getId(),
                        opponent.getId(),
                        skill.getId()
                );
                if (validator.isValid(battle, skillAction)) {
                    candidates.add(skillAction);
                }
            }
        }

        // Switches and catch actions for Trainer-owned sides
        if (ownerTrainer != null) {
            Team battleTeam = isPlayer ? battle.getPlayerBattleTeam() : battle.getEnemyBattleTeam();
            for (Monster member : battleTeam.getMembers()) {
                if (!member.getId().equals(actor.getId())) {
                    BattleAction switchAction = BattleAction.createSwitchAction(actor.getId(), member.getId());
                    if (validator.isValid(battle, switchAction)) {
                        candidates.add(switchAction);
                    }
                }
            }

            if (isPlayer) {
                ownerTrainer.getInventory().getItems().keySet().forEach(itemId -> {
                    BattleAction itemAction = BattleAction.createItemAction(actor.getId(), actor.getId(), itemId);
                    if (validator.isValid(battle, itemAction)) {
                        candidates.add(itemAction);
                    }
                });
            }

            if (isPlayer && battle.isWild() && opponent != null) {
                ownerTrainer.getInventory().getItems().keySet().forEach(itemId -> {
                    BattleAction catchAction = BattleAction.createCatchAction(actor.getId(), opponent.getId(), itemId);
                    if (validator.isValid(battle, catchAction)) {
                        candidates.add(catchAction);
                    }
                });
            }
        }

        // Escape (player side in eligible battle types)
        if (isPlayer) {
            BattleAction escapeAction = BattleAction.createEscapeAction(actor.getId());
            if (validator.isValid(battle, escapeAction)) {
                candidates.add(escapeAction);
            }
        }

        return List.copyOf(candidates);
    }
}
