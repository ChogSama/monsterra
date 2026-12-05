package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.ItemResolver;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.mechanic.battle.calculator.TypeEffectivenessMatrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure, non-mutating {@link ActionEvaluator} that scores legal {@link BattleAction}s
 * based on expected damage, STAB, type effectiveness, lethal KO opportunities,
 * survivability, item utility, tactical switching, and adaptive {@link PlayerPattern}s.
 */
public class DefaultActionEvaluator implements ActionEvaluator {
    private static final double STAB_MULTIPLIER = 1.5;
    private static final double BURN_ATTACK_PENALTY = 0.5;
    private static final double PARALYSIS_SPEED_PENALTY = 0.5;
    private static final double AVERAGE_DAMAGE_VARIANCE = 0.925;
    private static final double DISALLOWED_ACTION_SCORE = -900.0;
    private static final double IMMUNE_SKILL_SCORE = -500.0;

    private final ItemResolver itemResolver;

    public DefaultActionEvaluator() {
        this(new InMemoryItemResolver());
    }

    public DefaultActionEvaluator(ItemResolver itemResolver) {
        this.itemResolver = Objects.requireNonNull(itemResolver, "ItemResolver cannot be null.");
    }

    @Override
    public List<ActionScore> evaluate(BattleSnapshot snapshot, PlayerPattern pattern, AIStrategyProfile profile) {
        if (snapshot == null || snapshot.getLegalActions().isEmpty()) {
            return List.of();
        }
        AIStrategyProfile activeProfile = profile != null ? profile : AIStrategyProfile.forDifficulty(Difficulty.NORMAL);
        Monster enemy = snapshot.getEnemyMonster();
        Monster player = snapshot.getPlayerMonster();

        if (enemy == null || player == null) {
            return fallbackNeutralScores(snapshot.getLegalActions());
        }

        boolean hasFasterLethal = hasFasterLethalSkill(snapshot, enemy, player);
        List<ActionScore> scored = new ArrayList<>(snapshot.getLegalActions().size());

        for (BattleAction action : snapshot.getLegalActions()) {
            if (action == null) {
                continue;
            }
            ActionScore actionScore = switch (action.getType()) {
                case SKILL -> scoreSkill(action, enemy, player, pattern, activeProfile);
                case ITEM -> scoreItem(action, snapshot, enemy, player, pattern, activeProfile, hasFasterLethal);
                case SWITCH -> scoreSwitch(action, snapshot, enemy, player, pattern, activeProfile, hasFasterLethal);
                case RUN -> new ActionScore(action, DISALLOWED_ACTION_SCORE, "Enemy does not flee trainer battles.");
            };
            scored.add(actionScore);
        }

        Collections.sort(scored);
        return List.copyOf(scored);
    }

    private ActionScore scoreSkill(
            BattleAction action,
            Monster enemy,
            Monster player,
            PlayerPattern pattern,
            AIStrategyProfile profile
    ) {
        Optional<Skill> skillOpt = enemy.getSkills().stream()
                .filter(s -> s.getId().equals(action.getSkillId()))
                .findFirst();

        if (skillOpt.isEmpty() || !skillOpt.get().isUsable()) {
            return new ActionScore(action, DISALLOWED_ACTION_SCORE, "Skill missing or out of PP.");
        }

        Skill skill = skillOpt.get();
        double typeMultiplier = TypeEffectivenessMatrix.getMultiplier(skill.getType(), player.getTypes());
        if (typeMultiplier == 0.0) {
            return new ActionScore(action, IMMUNE_SKILL_SCORE, "Target is immune to " + skill.getType() + ".");
        }

        double accuracyFactor = Math.clamp(skill.getAccuracy() / 100.0, 0.0, 1.0);
        if (skill.getPower() <= 0) {
            double statusScore = (player.getStatusEffect() == StatusEffect.NONE ? 26.0 : 3.0) * accuracyFactor;
            return new ActionScore(action, statusScore, "Utility/status skill evaluation.");
        }

        double expectedDamage = estimateExpectedDamage(enemy, player, skill, typeMultiplier);
        double effectiveExpectedDamage = expectedDamage * accuracyFactor;
        double hpRatioTarget = effectiveExpectedDamage / Math.max(1.0, player.getCurrentHp());

        // Wild/EASY AI uses shallower scoring; NORMAL/HARD/BOSS use full tactical damage & KO math
        double score = Math.min(100.0, hpRatioTarget * 75.0);

        if (profile.getDifficulty() != Difficulty.EASY) {
            boolean stab = enemy.getTypes().contains(skill.getType());
            if (typeMultiplier >= 2.0) {
                score += 18.0 * (typeMultiplier / 2.0);
            } else if (typeMultiplier < 1.0) {
                score -= 12.0;
            }
            if (stab) {
                score += 5.0;
            }

            if (expectedDamage >= player.getCurrentHp() && skill.getAccuracy() >= 70) {
                score += 65.0 * accuracyFactor;
                if (actsBefore(enemy, player, skill.getPriority())) {
                    score += 25.0;
                }
            } else if (skill.getPriority() > 0 && hpRatio(enemy) <= 0.35) {
                score += 12.0;
            }
        } else {
            if (typeMultiplier >= 2.0) {
                score += 8.0;
            } else if (typeMultiplier < 1.0) {
                score -= 4.0;
            }
        }

        // Adaptive Pattern adjustments (HARD / BOSS)
        double pWeight = profile.getPatternWeight();
        if (pattern != null && pWeight > 0.0) {
            if (pattern.getSwitchFrequency() >= 0.35) {
                if (typeMultiplier >= 1.0 && skill.getAccuracy() >= 90) {
                    score += 8.0 * pWeight;
                } else if (skill.getAccuracy() < 80) {
                    score -= 10.0 * pWeight;
                }
            }
            if (pattern.getAggressionScore() >= 0.70 && hpRatio(enemy) <= 0.45 && skill.getPriority() > 0) {
                score += 18.0 * pWeight;
            }
        }

        String reason = String.format(
                "Skill %s (typeMult=%.2f, expDmg=%.1f, acc=%d%%)",
                skill.getName(), typeMultiplier, expectedDamage, skill.getAccuracy()
        );
        return new ActionScore(action, score, reason);
    }

    private ActionScore scoreItem(
            BattleAction action,
            BattleSnapshot snapshot,
            Monster enemy,
            Monster player,
            PlayerPattern pattern,
            AIStrategyProfile profile,
            boolean hasFasterLethal
    ) {
        if (!profile.isAllowItems()) {
            return new ActionScore(action, DISALLOWED_ACTION_SCORE, "Items disabled for this AI tier.");
        }

        Optional<Item> itemOpt = itemResolver.findById(action.getItemId());
        if (itemOpt.isEmpty()) {
            return new ActionScore(action, IMMUNE_SKILL_SCORE, "Unknown item: " + action.getItemId());
        }
        Item item = itemOpt.get();
        Monster target = findTeamMonster(snapshot, enemy, action.getTargetMonsterId());
        if (target == null || target.isFainted()) {
            return new ActionScore(action, DISALLOWED_ACTION_SCORE, "Invalid item target.");
        }

        boolean targetingActive = target.getId().equals(enemy.getId());
        double targetHpRatio = hpRatio(target);

        return switch (item.getType()) {
            case POTION -> {
                if (!targetingActive || target.getCurrentHp() >= target.getMaxHp()) {
                    yield new ActionScore(action, 2.0, "Non-active or full-HP potion avoided.");
                }
                if (targetHpRatio > profile.getHealHpThreshold()) {
                    yield new ActionScore(action, 6.0, "HP above heal threshold.");
                }
                double healFraction = Math.min(target.getMaxHp() - target.getCurrentHp(), item.getEffectValue())
                        / (double) Math.max(1, target.getMaxHp());
                double score = 46.0 + (1.0 - targetHpRatio) * 38.0 + healFraction * 20.0;

                if (hasFasterLethal) {
                    score -= 45.0;
                }
                double threatMult = maxIncomingTypeMultiplier(player, target, pattern, profile.getPatternWeight());
                if (threatMult >= 2.0 && effectiveSpeed(player) > effectiveSpeed(target) && healFraction < 0.45) {
                    score -= 22.0;
                }
                if (pattern != null && profile.getPatternWeight() > 0.0 && pattern.getAggressionScore() >= 0.70) {
                    score += 10.0 * profile.getPatternWeight();
                }
                yield new ActionScore(action, score, "Potion heal at " + Math.round(targetHpRatio * 100) + "% HP.");
            }
            case STATUS_CURE -> {
                if (!targetingActive || target.getStatusEffect() == StatusEffect.NONE) {
                    yield new ActionScore(action, DISALLOWED_ACTION_SCORE, "No status condition to cure.");
                }
                double score = switch (target.getStatusEffect()) {
                    case SLEEP, FREEZE -> 74.0;
                    case PARALYSIS, BURN -> 56.0;
                    case POISON -> 46.0;
                    case NONE -> DISALLOWED_ACTION_SCORE;
                };
                if (hasFasterLethal && target.getStatusEffect() != StatusEffect.SLEEP && target.getStatusEffect() != StatusEffect.FREEZE) {
                    score -= 30.0;
                }
                yield new ActionScore(action, score, "Cure " + target.getStatusEffect() + ".");
            }
            case STAT_BOOST -> {
                if (!targetingActive) {
                    yield new ActionScore(action, DISALLOWED_ACTION_SCORE, "Stat boost must target active monster.");
                }
                double bestOffense = bestOffensiveMultiplier(enemy, player);
                if (targetHpRatio < 0.55 || bestOffense < 1.0 || hasFasterLethal) {
                    yield new ActionScore(action, 8.0, "Unsafe or unnecessary to stat boost.");
                }
                double score = 38.0;
                if (pattern != null && profile.getPatternWeight() > 0.0 && pattern.getSwitchFrequency() >= 0.35) {
                    score += 12.0 * profile.getPatternWeight();
                }
                yield new ActionScore(action, score, "Stat boost while healthy.");
            }
            case POKEBALL, KEY_ITEM -> new ActionScore(action, DISALLOWED_ACTION_SCORE, "Item type unusable by AI.");
        };
    }

    private ActionScore scoreSwitch(
            BattleAction action,
            BattleSnapshot snapshot,
            Monster enemy,
            Monster player,
            PlayerPattern pattern,
            AIStrategyProfile profile,
            boolean hasFasterLethal
    ) {
        if (!profile.isAllowSwitching()) {
            return new ActionScore(action, DISALLOWED_ACTION_SCORE, "Switching disabled for this AI tier.");
        }

        Monster candidate = snapshot.getEnemyTeam().stream()
                .filter(m -> m != null && m.getId().equals(action.getTargetMonsterId()))
                .findFirst()
                .orElse(null);

        if (candidate == null) {
            return new ActionScore(action, 5.0, "Bench metadata unavailable; neutral switch fallback.");
        }
        if (candidate.isFainted() || candidate.getId().equals(enemy.getId())) {
            return new ActionScore(action, DISALLOWED_ACTION_SCORE, "Invalid or fainted switch target.");
        }
        if (hasFasterLethal) {
            return new ActionScore(action, 2.0, "Keep active monster for guaranteed KO.");
        }

        double currentMatchup = evaluateMatchup(enemy, player, pattern, profile.getPatternWeight());
        double candidateMatchup = evaluateMatchup(candidate, player, pattern, profile.getPatternWeight());
        double improvement = candidateMatchup - currentMatchup;

        if (improvement <= profile.getSwitchThreshold()) {
            return new ActionScore(action, 6.0, "Current matchup sufficient (delta=" + Math.round(improvement) + ").");
        }

        double score = 32.0 + (improvement * 1.45);
        double incomingToCurrent = maxIncomingTypeMultiplier(player, enemy, pattern, profile.getPatternWeight());
        double incomingToCandidate = maxIncomingTypeMultiplier(player, candidate, pattern, profile.getPatternWeight());

        if (incomingToCurrent >= 2.0 && incomingToCandidate <= 1.0) {
            score += 16.0;
        }
        if (hpRatio(enemy) <= 0.35 && effectiveSpeed(player) > effectiveSpeed(enemy) && incomingToCandidate < 1.0) {
            score += 14.0;
        }
        if (pattern != null && pattern.getPreferredType() != null && profile.getPatternWeight() > 0.0) {
            double predictedMult = TypeEffectivenessMatrix.getMultiplier(pattern.getPreferredType(), candidate.getTypes());
            if (predictedMult <= 0.5) {
                score += (predictedMult == 0.0 ? 22.0 : 14.0) * profile.getPatternWeight();
            }
        }

        String reason = String.format(
                "Switch to %s (matchup %.1f -> %.1f)",
                candidate.getNickname(), currentMatchup, candidateMatchup
        );
        return new ActionScore(action, score, reason);
    }

    private double evaluateMatchup(Monster mine, Monster opponent, PlayerPattern pattern, double patternWeight) {
        double bestOffense = bestOffensiveMultiplier(mine, opponent);
        double incomingRisk = maxIncomingTypeMultiplier(opponent, mine, pattern, patternWeight);
        return (bestOffense * 22.0) - (incomingRisk * 24.0) + (hpRatio(mine) * 15.0);
    }

    private double bestOffensiveMultiplier(Monster attacker, Monster defender) {
        double best = 0.0;
        for (Skill skill : attacker.getSkills()) {
            if (skill != null && skill.isUsable() && skill.getPower() > 0) {
                double mult = TypeEffectivenessMatrix.getMultiplier(skill.getType(), defender.getTypes());
                if (mult > best) {
                    best = mult;
                }
            }
        }
        return best;
    }

    private double maxIncomingTypeMultiplier(Monster attacker, Monster defender, PlayerPattern pattern, double patternWeight) {
        double worst = attacker.getTypes().isEmpty() ? 1.0 : 0.0;
        for (Type attackerType : attacker.getTypes()) {
            double mult = TypeEffectivenessMatrix.getMultiplier(attackerType, defender.getTypes());
            if (mult > worst) {
                worst = mult;
            }
        }
        if (pattern != null && pattern.getPreferredType() != null && patternWeight > 0.0) {
            double patternMult = TypeEffectivenessMatrix.getMultiplier(pattern.getPreferredType(), defender.getTypes());
            double weightedPattern = worst + (patternMult - worst) * patternWeight;
            if (weightedPattern > worst) {
                worst = weightedPattern;
            }
        }
        return worst;
    }

    private boolean hasFasterLethalSkill(BattleSnapshot snapshot, Monster enemy, Monster player) {
        for (BattleAction action : snapshot.getLegalActions()) {
            if (action == null || action.getType() != ActionType.SKILL) {
                continue;
            }
            Optional<Skill> skillOpt = enemy.getSkills().stream()
                    .filter(s -> s.getId().equals(action.getSkillId()) && s.isUsable() && s.getPower() > 0)
                    .findFirst();
            if (skillOpt.isEmpty()) {
                continue;
            }
            Skill skill = skillOpt.get();
            double typeMult = TypeEffectivenessMatrix.getMultiplier(skill.getType(), player.getTypes());
            if (typeMult == 0.0 || skill.getAccuracy() < 75) {
                continue;
            }
            double minDamage = estimateExpectedDamage(enemy, player, skill, typeMult) * (0.85 / AVERAGE_DAMAGE_VARIANCE);
            if (minDamage >= player.getCurrentHp() && actsBefore(enemy, player, skill.getPriority())) {
                return true;
            }
        }
        return false;
    }

    private double estimateExpectedDamage(Monster attacker, Monster defender, Skill skill, double typeMultiplier) {
        double effectiveAttack = Math.max(1.0, attacker.getStats().getAttack());
        double effectiveDefense = Math.max(1.0, defender.getStats().getDefense());
        double levelFactor = (2.0 * attacker.getLevel() / 5.0) + 2.0;
        double baseDamage = ((levelFactor * skill.getPower() * (effectiveAttack / effectiveDefense)) / 50.0) + 2.0;
        double stab = attacker.getTypes().contains(skill.getType()) ? STAB_MULTIPLIER : 1.0;
        double burn = attacker.getStatusEffect() == StatusEffect.BURN ? BURN_ATTACK_PENALTY : 1.0;
        return Math.max(1.0, baseDamage * stab * burn * typeMultiplier * AVERAGE_DAMAGE_VARIANCE);
    }

    private boolean actsBefore(Monster enemy, Monster player, int enemySkillPriority) {
        if (enemySkillPriority > 0) {
            return true;
        }
        return effectiveSpeed(enemy) > effectiveSpeed(player);
    }

    private double effectiveSpeed(Monster monster) {
        double speed = monster.getStats().getSpeed();
        if (monster.getStatusEffect() == StatusEffect.PARALYSIS) {
            speed *= PARALYSIS_SPEED_PENALTY;
        }
        return speed;
    }

    private double hpRatio(Monster monster) {
        return monster.getMaxHp() > 0 ? (double) monster.getCurrentHp() / monster.getMaxHp() : 0.0;
    }

    private Monster findTeamMonster(BattleSnapshot snapshot, Monster enemy, String monsterId) {
        if (monsterId == null) {
            return null;
        }
        if (enemy.getId().equals(monsterId)) {
            return enemy;
        }
        return snapshot.getEnemyTeam().stream()
                .filter(m -> m != null && monsterId.equals(m.getId()))
                .findFirst()
                .orElse(null);
    }

    private List<ActionScore> fallbackNeutralScores(List<BattleAction> legalActions) {
        List<ActionScore> list = new ArrayList<>(legalActions.size());
        for (BattleAction action : legalActions) {
            if (action != null) {
                double base = action.getType() == ActionType.SKILL ? 10.0 : 1.0;
                list.add(new ActionScore(action, base, "Fallback neutral score."));
            }
        }
        Collections.sort(list);
        return List.copyOf(list);
    }
}
