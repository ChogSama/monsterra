package com.monsterra.domain.mechanic.battle.engine;

import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.ItemResolver;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

import java.util.Objects;
import java.util.Optional;

/**
 * Default {@link BattleActionValidator} enforcing all gameplay policies,
 * forced-switch constraints, cooldown/inventory checks, and active monster ownership.
 */
public class DefaultBattleActionValidator implements BattleActionValidator {
    private final BattleRulePolicy rulePolicy;
    private final ItemResolver itemResolver;

    public DefaultBattleActionValidator() {
        this(new BattleRulePolicy(), new InMemoryItemResolver());
    }

    public DefaultBattleActionValidator(BattleRulePolicy rulePolicy, ItemResolver itemResolver) {
        this.rulePolicy = Objects.requireNonNull(rulePolicy, "BattleRulePolicy cannot be null.");
        this.itemResolver = Objects.requireNonNull(itemResolver, "ItemResolver cannot be null.");
    }

    @Override
    public boolean isValid(Battle battle, BattleAction action) {
        if (battle == null || action == null || battle.isFinished()) {
            return false;
        }
        String actorId = action.getActorMonsterId();
        if (isBlank(actorId)) {
            return false;
        }

        Monster playerActive = battle.getPlayerActiveMonster();
        Monster enemyActive = battle.getEnemyActiveMonster();

        boolean isPlayer;
        Monster actor;
        Monster opponent;
        Trainer ownerTrainer;

        if (playerActive != null && actorId.equals(playerActive.getId())) {
            isPlayer = true;
            actor = playerActive;
            opponent = enemyActive;
            ownerTrainer = battle.getPlayerTrainer();
        } else if (enemyActive != null && actorId.equals(enemyActive.getId())) {
            isPlayer = false;
            actor = enemyActive;
            opponent = playerActive;
            ownerTrainer = battle.getEnemyTrainer();
        } else {
            return false;
        }

        // Forced-switch rule: a fainted active monster can only be replaced via SWITCH
        if (actor.isFainted()) {
            if (action.getType() != ActionType.SWITCH) {
                return false;
            }
            return isValidSwitch(battle, isPlayer, actor, action.getTargetMonsterId());
        }

        if (!rulePolicy.isActionAllowed(battle.getType(), action.getType())) {
            return false;
        }

        return switch (action.getType()) {
            case SKILL -> isValidSkill(actor, opponent, action);
            case SWITCH -> isValidSwitch(battle, isPlayer, actor, action.getTargetMonsterId());
            case CATCH -> isValidCatch(battle, isPlayer, ownerTrainer, opponent, action);
            case ITEM -> isValidItem(battle, isPlayer, ownerTrainer, actor, opponent, action);
            case ESCAPE -> isPlayer && rulePolicy.isEscapeAllowed(battle.getType());
        };
    }

    private boolean isValidCatch(
            Battle battle,
            boolean isPlayer,
            Trainer ownerTrainer,
            Monster opponent,
            BattleAction action
    ) {
        if (!isPlayer || ownerTrainer == null || !battle.isWild()
                || isBlank(action.getItemId()) || !ownerTrainer.getInventory().hasItem(action.getItemId())
                || opponent == null || !opponent.canFight()
                || !opponent.getId().equals(action.getTargetMonsterId())) {
            return false;
        }
        return itemResolver.findById(action.getItemId())
                .map(item -> item.getType() == ItemType.POKEBALL)
                .orElse(false);
    }

    private boolean isValidSkill(Monster actor, Monster opponent, BattleAction action) {
        if (isBlank(action.getSkillId()) || isBlank(action.getTargetMonsterId())) {
            return false;
        }
        if (opponent == null || !opponent.canFight() || !action.getTargetMonsterId().equals(opponent.getId())) {
            return false;
        }
        Optional<Skill> skillOpt = actor.getSkills().stream()
                .filter(skill -> skill.getId().equals(action.getSkillId()))
                .findFirst();
        return skillOpt.isPresent()
                && (skillOpt.get().getSlot() != com.monsterra.domain.model.monster.SkillSlot.SPECIES_SKILL
                || actor.getAscensionPhase() >= 1)
                && !(actor.hasStatusEffect(StatusEffect.SILENCE)
                && skillOpt.get().getCategory() == com.monsterra.domain.model.monster.SkillCategory.SUPPORT)
                && skillOpt.get().isUsable();
    }

    private boolean isValidSwitch(Battle battle, boolean isPlayer, Monster currentActive, String targetMonsterId) {
        Team team = isPlayer ? battle.getPlayerBattleTeam() : battle.getEnemyBattleTeam();
        if (team == null || isBlank(targetMonsterId) || targetMonsterId.equals(currentActive.getId())) {
            return false;
        }
        return team.findMonsterById(targetMonsterId)
                .map(Monster::canFight)
                .orElse(false);
    }

    private boolean isValidItem(
            Battle battle,
            boolean isPlayer,
            Trainer ownerTrainer,
            Monster actor,
            Monster opponent,
            BattleAction action
    ) {
        String itemId = action.getItemId();
        if (ownerTrainer == null || isBlank(itemId) || !ownerTrainer.getInventory().hasItem(itemId)) {
            return false;
        }

        Optional<Item> itemOpt = itemResolver.findById(itemId);
        if (itemOpt.isEmpty()) {
            return false;
        }
        Item item = itemOpt.get();
        if (!rulePolicy.isItemAllowed(battle.getType(), item.getType())) {
            return false;
        }

        return switch (item.getType()) {
            case POKEBALL -> isPlayer
                    && battle.isWild()
                    && opponent != null
                    && opponent.canFight()
                    && (isBlank(action.getTargetMonsterId()) || action.getTargetMonsterId().equals(opponent.getId()));
            case POTION -> findTeamTarget(battle, isPlayer, action.getTargetMonsterId())
                    .map(target -> target.canFight() && target.getCurrentHp() < target.getMaxHp())
                    .orElse(false);
            case STATUS_CURE -> findTeamTarget(battle, isPlayer, action.getTargetMonsterId())
                    .map(target -> target.canFight() && target.getStatusEffect() != StatusEffect.NONE)
                    .orElse(false);
            case STAT_BOOST -> !isBlank(action.getTargetMonsterId())
                    && action.getTargetMonsterId().equals(actor.getId())
                    && actor.canFight();
            case EXP_CANDY, KEY_ITEM -> false;
        };
    }

    private Optional<Monster> findTeamTarget(Battle battle, boolean isPlayer, String targetMonsterId) {
        if (isBlank(targetMonsterId)) {
            return Optional.empty();
        }
        Team team = isPlayer ? battle.getPlayerBattleTeam() : battle.getEnemyBattleTeam();
        return team.findMonsterById(targetMonsterId);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
