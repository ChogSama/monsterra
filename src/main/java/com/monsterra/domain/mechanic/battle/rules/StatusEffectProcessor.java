package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
  import java.util.function.IntUnaryOperator;

/**
 * Handles pre-action checks, application, removal, and end-of-turn damage ticks for {@link StatusEffect}.
 */
public class StatusEffectProcessor {
    private final Random random;

    public StatusEffectProcessor() {
        this(new Random());
    }

    public StatusEffectProcessor(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    public boolean rollChance(int chance) {
        return chance >= 100 || (chance > 0 && random.nextInt(100) < chance);
    }

    /**
     * Checks whether {@code monster} can execute its selected action this turn.
     *
     * @param monster acting monster
     * @param events event list to record status removal
     * @return true if the monster is allowed to act, false if immobilized
     */
    public boolean canActThisTurn(Monster monster, List<BattleEvent> events) {
        if (monster == null || monster.isFainted()) {
            return false;
        }
        return !monster.hasStatusEffect(StatusEffect.STUN)
                && !monster.hasStatusEffect(StatusEffect.SLEEP)
                && !monster.hasStatusEffect(StatusEffect.FREEZE);
    }

    public boolean canUseSkill(Monster monster, com.monsterra.domain.model.monster.Skill skill) {
        return monster != null && skill != null
                && !(monster.hasStatusEffect(StatusEffect.SILENCE)
                && skill.getCategory() == com.monsterra.domain.model.monster.SkillCategory.SUPPORT);
    }

    /**
     * Applies end-of-turn periodic status damage (BURN / POISON).
     */
    public void applyEndOfTurnEffects(Monster monster, List<BattleEvent> events) {
        applyEndOfTurnEffects(
                monster,
                events,
                monster == null ? damage -> 0 : monster::takeDamage,
                monster == null ? amount -> 0 : monster::heal,
                monster == null ? 0 : monster.getMaxHp()
        );
    }

    public void applyEndOfTurnEffects(
            Monster monster,
            List<BattleEvent> events,
            IntUnaryOperator damageApplier
    ) {
        applyEndOfTurnEffects(
                monster,
                events,
                damageApplier,
                monster == null ? amount -> 0 : monster::heal,
                monster == null ? 0 : monster.getMaxHp()
        );
    }

    public void applyEndOfTurnEffects(
            Monster monster,
            List<BattleEvent> events,
            IntUnaryOperator damageApplier,
            IntUnaryOperator healApplier,
            int effectiveMaxHp
    ) {
        if (monster == null || monster.isFainted()) {
            return;
        }
        Objects.requireNonNull(damageApplier, "Damage applier cannot be null.");
        Objects.requireNonNull(healApplier, "Heal applier cannot be null.");
        for (StatusEffect effect : new ArrayList<>(monster.getStatusEffects())) {
            if (effect == StatusEffect.BURN || effect == StatusEffect.POISON) {
                int divisor = effect == StatusEffect.POISON ? 8 : 16;
                double value = monster.getStatusEffectValue(effect);
                int damage = value > 0.0
                        ? Math.max(1, (int) Math.ceil(value))
                        : Math.max(1, effectiveMaxHp / divisor);
                recordDamage(monster, damage, effect, events, damageApplier);
            } else if (effect == StatusEffect.REGENERATION) {
                double value = monster.getStatusEffectValue(effect);
                int amount = value > 0.0
                        ? Math.max(1, (int) Math.ceil(effectiveMaxHp * value / 100.0))
                        : 0;
                int healed = healApplier.applyAsInt(amount);
                if (events != null && healed > 0) {
                    events.add(new BattleEvent(BattleEvent.TYPE_HEAL, monster.getId(), monster.getId(),
                            monster.getNickname() + " restored " + healed + " HP."));
                }
            }
            if (monster.isFainted()) {
                break;
            }
        }
        monster.decrementStatusEffectDurations();
    }

    private void recordDamage(
            Monster monster,
            int damage,
            StatusEffect effect,
            List<BattleEvent> events,
            IntUnaryOperator damageApplier
    ) {
        int actualDamage = damageApplier.applyAsInt(damage);
        if (events == null) {
            return;
        }
        events.add(new BattleEvent(BattleEvent.TYPE_DAMAGE_DEALT, monster.getId(), monster.getId(),
                monster.getNickname() + " took " + actualDamage + " damage from " + effect.name() + "."));
        if (monster.isFainted()) {
            events.add(new BattleEvent(BattleEvent.TYPE_MONSTER_DEFEATED, monster.getId(), monster.getId(),
                    monster.getNickname() + " fainted due to " + effect.name() + "."));
        }
    }

    /**
     * Attempts to inflict a status condition if the target does not already have one.
     */
    public boolean tryApplyStatus(Monster target, StatusEffect effect, List<BattleEvent> events) {
        return tryApplyStatus(target, effect, -1, events);
    }

    public boolean tryApplyStatus(Monster target, StatusEffect effect, int duration, List<BattleEvent> events) {
        return tryApplyStatus(target, effect, duration, 0.0, events);
    }

    public boolean tryApplyStatus(
            Monster target,
            StatusEffect effect,
            int duration,
            double value,
            List<BattleEvent> events
    ) {
        if (target == null || target.isFainted() || effect == null || effect == StatusEffect.NONE
                || (isNegativeStatus(effect) && target.hasStatusEffect(StatusEffect.IMMUNITY))) {
            return false;
        }
        if (!target.addStatusEffect(effect, duration, value)) {
            return false;
        }
        if (events != null) {
            events.add(new BattleEvent(
                    BattleEvent.TYPE_STATUS_APPLIED,
                    null,
                    target.getId(),
                    target.getNickname() + " is afflicted with " + effect.name() + "."
            ));
        }
        return true;
    }

    private boolean isNegativeStatus(StatusEffect effect) {
        return effect == StatusEffect.BURN || effect == StatusEffect.POISON || effect == StatusEffect.PARALYSIS
                || effect == StatusEffect.STUN || effect == StatusEffect.SLEEP || effect == StatusEffect.FREEZE
                || effect == StatusEffect.SILENCE;
    }

    /**
     * Clears any active status condition on {@code target} and emits {@link BattleEvent#TYPE_STATUS_REMOVED}.
     */
    public boolean clearStatus(Monster target, List<BattleEvent> events, String description) {
        if (target == null || target.getStatusEffect() == StatusEffect.NONE) {
            return false;
        }
        StatusEffect previous = target.getStatusEffect();
        target.removeStatusEffect(previous);
        if (events != null) {
            String message = (description != null && !description.isBlank())
                    ? description
                    : target.getNickname() + " recovered from " + previous.name() + ".";
            events.add(new BattleEvent(
                    BattleEvent.TYPE_STATUS_REMOVED,
                    null,
                    target.getId(),
                    message
            ));
        }
        return true;
    }
}
