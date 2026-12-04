package com.monsterra.ai;

import com.monsterra.model.battle.ActionType;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.Type;
import com.monsterra.util.TypeEffectivenessMatrix;

import java.util.List;
import java.util.Objects;

/**
 * Evaluates and scores legal {@link BattleAction} candidates based on observable combat state.
 * Never mutates domain objects.
 */
public class ActionEvaluator {

    private static final double STAB_BONUS = 1.5;
    private static final double LOW_HP_THRESHOLD = 0.35;

    /**
     * Scores a single legal battle action for the AI-controlled monster.
     *
     * @param snapshot read-only battle state snapshot
     * @param action   candidate legal action
     * @param pattern  optional player behavioral pattern
     * @param hardMode whether tactical pattern & survival adjustments should be emphasized
     * @return numeric score (higher is more desirable)
     */
    public double score(BattleSnapshot snapshot, BattleAction action, PlayerPattern pattern, boolean hardMode) {
        Objects.requireNonNull(snapshot, "BattleSnapshot cannot be null.");
        Objects.requireNonNull(action, "BattleAction cannot be null.");

        Monster enemy = snapshot.getEnemyMonster();
        Monster player = snapshot.getPlayerMonster();

        return switch (action.getType()) {
            case SKILL -> scoreSkill(enemy, player, action, pattern, hardMode);
            case ITEM -> scoreItem(enemy, action);
            case SWITCH -> scoreSwitch(enemy, player, hardMode);
            case RUN -> -100.0;
        };
    }

    private double scoreSkill(
            Monster enemy,
            Monster player,
            BattleAction action,
            PlayerPattern pattern,
            boolean hardMode
    ) {
        if (enemy == null) {
            return 1.0;
        }
        Skill skill = enemy.getSkills().stream()
                .filter(s -> s.getId().equals(action.getSkillId()))
                .findFirst()
                .orElse(null);
        if (skill == null) {
            return 0.0;
        }

        double power = Math.max(10.0, skill.getPower());
        double accuracyFactor = skill.getAccuracy() / 100.0;
        double stab = enemy.getTypes().contains(skill.getType()) ? STAB_BONUS : 1.0;
        double effectiveness = 1.0;
        if (player != null) {
            effectiveness = TypeEffectivenessMatrix.getMultiplier(skill.getType(), player.getTypes());
        }

        double attackDefenseRatio = 1.0;
        if (player != null && player.getStats().getDefense() > 0) {
            attackDefenseRatio = (double) enemy.getStats().getAttack() / player.getStats().getDefense();
        }

        double expectedDamage = power * accuracyFactor * stab * effectiveness * Math.clamp(attackDefenseRatio, 0.5, 2.0);

        // Favor finishing off a low-HP opponent and priority moves when opponent is weak
        if (player != null && player.getCurrentHp() <= expectedDamage * 0.6) {
            expectedDamage += 40.0 + skill.getPriority() * 15.0;
        }

        // In HARD/BOSS mode, slightly prefer reliable / aggressive skills against passive players,
        // or high-accuracy moves against frequent switchers
        if (hardMode && pattern != null) {
            if (pattern.getSwitchFrequency() > 0.35 && skill.getAccuracy() >= 95) {
                expectedDamage += 10.0;
            }
            if (pattern.getPreferredType() != null && enemy.getTypes().contains(skill.getType())) {
                double resistanceCheck = TypeEffectivenessMatrix.getMultiplier(pattern.getPreferredType(), enemy.getTypes());
                if (resistanceCheck <= 0.5) {
                    expectedDamage += 8.0;
                }
            }
        }

        return expectedDamage;
    }

    private double scoreItem(Monster enemy, BattleAction action) {
        if (enemy == null || enemy.getMaxHp() <= 0) {
            return 0.0;
        }
        String itemId = action.getItemId() != null ? action.getItemId().toLowerCase() : "";
        double hpRatio = (double) enemy.getCurrentHp() / enemy.getMaxHp();

        if (itemId.contains("potion")) {
            return hpRatio <= LOW_HP_THRESHOLD ? 85.0 : 5.0;
        }
        if (itemId.contains("cure") || itemId.contains("heal")) {
            return enemy.getStatusEffect().name().equals("NONE") ? 0.0 : 65.0;
        }
        if (itemId.contains("boost")) {
            return hpRatio > 0.6 ? 35.0 : 5.0;
        }
        return 1.0;
    }

    private double scoreSwitch(Monster enemy, Monster player, boolean hardMode) {
        if (enemy == null || player == null) {
            return 1.0;
        }
        double hpRatio = enemy.getMaxHp() > 0 ? (double) enemy.getCurrentHp() / enemy.getMaxHp() : 1.0;
        double maxIncomingAdvantage = 1.0;
        for (Type playerType : player.getTypes()) {
            maxIncomingAdvantage = Math.max(
                    maxIncomingAdvantage,
                    TypeEffectivenessMatrix.getMultiplier(playerType, enemy.getTypes())
            );
        }
        if (hardMode && maxIncomingAdvantage >= 2.0 && hpRatio < 0.5) {
            return 60.0;
        }
        return hpRatio < 0.2 ? 30.0 : 2.0;
    }

    /**
     * Picks the deterministic safest fallback from the provided legal actions.
     */
    public BattleAction deterministicFallback(List<BattleAction> legalActions) {
        return legalActions.stream()
                .filter(action -> action.getType() == ActionType.SKILL)
                .findFirst()
                .orElse(legalActions.getFirst());
    }
}
