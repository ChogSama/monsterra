package com.monsterra.domain.model.monster;

import java.util.Objects;

public record SkillEffect(
        SkillEffectCategory category,
        SkillEffectModifier modifier,
        SkillEffectTarget target,
        int chance,
        double value,
        int duration,
        String name
) {
    public SkillEffect(
            SkillEffectCategory category,
            SkillEffectModifier modifier,
            SkillEffectTarget target,
            int chance,
            double value,
            int duration
    ) {
        this(category, modifier, target, chance, value, duration, null);
    }

    public SkillEffect {
        Objects.requireNonNull(category, "Effect category cannot be null.");
        Objects.requireNonNull(modifier, "Effect modifier cannot be null.");
        Objects.requireNonNull(target, "Effect target cannot be null.");
        if (chance < 1 || chance > 100 || duration < -1 || !Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("Skill effect values are invalid.");
        }
        switch (category) {
            case STAT_BUFF, STAT_DEBUFF -> {
                if (!isBattleStat(modifier)) {
                    throw new IllegalArgumentException("Stat effects must target a documented battle stat.");
                }
                if (duration == 0) {
                    throw new IllegalArgumentException("Stat effects must have a positive or permanent duration.");
                }
            }
            case STATUS_CONDITION -> {
                if (!isStatusCondition(modifier) || duration < 0 || !hasValidStatusValue(modifier, value)) {
                    throw new IllegalArgumentException("Status condition effect has an invalid modifier or duration.");
                }
            }
            case HEAL -> {
                if (modifier != SkillEffectModifier.HP || duration != 0 || value <= 0.0) {
                    throw new IllegalArgumentException("Heal effects must use modifier HP and duration 0.");
                }
            }
            case SHIELD -> {
                if (modifier != SkillEffectModifier.SHIELD || duration <= 0 || value <= 0.0) {
                    throw new IllegalArgumentException("Shield effects require a positive value and duration.");
                }
            }
            case DAMAGE -> {
                if ((modifier != SkillEffectModifier.HP && modifier != SkillEffectModifier.MAX_HP_DAMAGE
                        && modifier != SkillEffectModifier.REFLECT_DAMAGE) || duration != 0 || value <= 0.0) {
                    throw new IllegalArgumentException("Damage effects require a supported modifier and duration 0.");
                }
            }
            case RECOIL -> {
                if (modifier != SkillEffectModifier.HP || duration != 0 || value <= 0.0) {
                    throw new IllegalArgumentException("Recoil effects must use modifier HP and duration 0.");
                }
            }
            case CLEANSE, DISPEL -> {
                if (duration != 0 || value != 0.0
                        || (category == SkillEffectCategory.CLEANSE && !isCleanseSelector(modifier))
                        || (category == SkillEffectCategory.DISPEL && !isDispelSelector(modifier))) {
                    throw new IllegalArgumentException("Cleanse and Dispel effects must be instant.");
                }
            }
        }
        if (name != null && name.isBlank()) {
            throw new IllegalArgumentException("Effect name cannot be blank.");
        }
    }

    private static boolean isBattleStat(SkillEffectModifier modifier) {
        return modifier == SkillEffectModifier.ATK || modifier == SkillEffectModifier.DEF
                || modifier == SkillEffectModifier.SPD || modifier == SkillEffectModifier.CR
                || modifier == SkillEffectModifier.CD || modifier == SkillEffectModifier.MAX_HP;
    }

    private static boolean isStatusCondition(SkillEffectModifier modifier) {
        return switch (modifier) {
            case BURN, POISON, STUN, FREEZE, SILENCE, SLEEP, REGENERATION,
                    PROTECTION, IMMUNITY, EVASION -> true;
            default -> false;
        };
    }

    private static boolean hasValidStatusValue(SkillEffectModifier modifier, double value) {
        return switch (modifier) {
            case REGENERATION, PROTECTION, EVASION -> value > 0.0;
            default -> value == 0.0;
        };
    }

    private static boolean isCleanseSelector(SkillEffectModifier modifier) {
        return modifier == SkillEffectModifier.BURN || modifier == SkillEffectModifier.POISON
                || modifier == SkillEffectModifier.STUN || modifier == SkillEffectModifier.NEGATIVE_STATUS_CONDITIONS
                || modifier == SkillEffectModifier.STAT_DEBUFFS || modifier == SkillEffectModifier.ALL_NEGATIVE_EFFECTS;
    }

    private static boolean isDispelSelector(SkillEffectModifier modifier) {
        return modifier == SkillEffectModifier.ATK_BUFF || modifier == SkillEffectModifier.DEF_BUFF
                || modifier == SkillEffectModifier.SPD_BUFF || modifier == SkillEffectModifier.STAT_BUFFS
                || modifier == SkillEffectModifier.ALL_STAT_BUFFS
                || modifier == SkillEffectModifier.POSITIVE_STATUS_CONDITIONS
                || modifier == SkillEffectModifier.ALL_POSITIVE_EFFECTS;
    }
}
