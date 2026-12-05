package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.StatusEffect;

import java.util.Objects;
import java.util.Random;

/**
 * Default turn order resolver:
 * 1. ActionType precedence: RUN > SWITCH > ITEM > SKILL
 * 2. Skill priority (when both actions are SKILL)
 * 3. Effective Speed (factoring PARALYSIS penalty and temporary stat boosts)
 * 4. Seeded random tie-breaker
 */
public class DefaultTurnOrderResolver implements TurnOrderResolver {
    private static final double PARALYSIS_SPEED_PENALTY = 0.5;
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

        if (playerAction.getType() == ActionType.SKILL && enemyAction.getType() == ActionType.SKILL) {
            int playerSkillPriority = findSkillPriority(playerMonster, playerAction.getSkillId());
            int enemySkillPriority = findSkillPriority(enemyMonster, enemyAction.getSkillId());
            if (playerSkillPriority != enemySkillPriority) {
                return playerSkillPriority > enemySkillPriority;
            }
        }

        double playerSpeed = effectiveSpeed(playerMonster, playerSpeedModifier);
        double enemySpeed = effectiveSpeed(enemyMonster, enemySpeedModifier);
        if (Double.compare(playerSpeed, enemySpeed) != 0) {
            return playerSpeed > enemySpeed;
        }

        return random.nextBoolean();
    }

    private int actionTier(ActionType type) {
        return switch (type) {
            case RUN -> 4;
            case SWITCH -> 3;
            case ITEM -> 2;
            case SKILL -> 1;
        };
    }

    private int findSkillPriority(Monster monster, String skillId) {
        if (monster == null || skillId == null) {
            return 0;
        }
        return monster.getSkills().stream()
                .filter(skill -> skill.getId().equals(skillId))
                .findFirst()
                .map(Skill::getPriority)
                .orElse(0);
    }

    private double effectiveSpeed(Monster monster, double speedModifier) {
        if (monster == null) {
            return 0.0;
        }
        double base = monster.getStats().getSpeed() * Math.max(0.1, speedModifier);
        if (monster.getStatusEffect() == StatusEffect.PARALYSIS) {
            base *= PARALYSIS_SPEED_PENALTY;
        }
        return base;
    }
}
