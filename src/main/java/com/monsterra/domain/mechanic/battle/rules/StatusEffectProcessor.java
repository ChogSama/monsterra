package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Handles pre-action checks, application, removal, and end-of-turn damage ticks for {@link StatusEffect}.
 */
public class StatusEffectProcessor {
    private static final double SLEEP_WAKE_CHANCE = 0.33;
    private static final double FREEZE_THAW_CHANCE = 0.20;
    private static final double PARALYSIS_FULL_BLOCK_CHANCE = 0.25;

    private final Random random;

    public StatusEffectProcessor() {
        this(new Random());
    }

    public StatusEffectProcessor(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    /**
     * Checks whether {@code monster} can execute its action this turn, possibly curing SLEEP/FREEZE.
     *
     * @param monster acting monster
     * @param events event list to record status removal
     * @return true if the monster is allowed to act, false if immobilized
     */
    public boolean canActThisTurn(Monster monster, List<BattleEvent> events) {
        if (monster == null || monster.isFainted()) {
            return false;
        }
        StatusEffect effect = monster.getStatusEffect();
        if (effect == null || effect == StatusEffect.NONE) {
            return true;
        }

        return switch (effect) {
            case SLEEP -> {
                if (random.nextDouble() < SLEEP_WAKE_CHANCE) {
                    clearStatus(monster, events, monster.getNickname() + " woke up!");
                    yield true;
                }
                yield false;
            }
            case FREEZE -> {
                if (random.nextDouble() < FREEZE_THAW_CHANCE) {
                    clearStatus(monster, events, monster.getNickname() + " thawed out!");
                    yield true;
                }
                yield false;
            }
            case PARALYSIS -> random.nextDouble() >= PARALYSIS_FULL_BLOCK_CHANCE;
            case BURN, POISON, NONE -> true;
        };
    }

    /**
     * Applies end-of-turn periodic status damage (BURN / POISON).
     */
    public void applyEndOfTurnEffects(Monster monster, List<BattleEvent> events) {
        if (monster == null || monster.isFainted()) {
            return;
        }
        StatusEffect effect = monster.getStatusEffect();
        if (effect != StatusEffect.BURN && effect != StatusEffect.POISON) {
            return;
        }

        int divisor = (effect == StatusEffect.POISON) ? 8 : 16;
        int tickDamage = Math.max(1, monster.getMaxHp() / divisor);
        int actualDamage = monster.takeDamage(tickDamage);

        if (events != null) {
            events.add(new BattleEvent(
                    BattleEvent.TYPE_DAMAGE_DEALT,
                    monster.getId(),
                    monster.getId(),
                    monster.getNickname() + " took " + actualDamage + " damage from " + effect.name() + "."
            ));
            if (monster.isFainted()) {
                events.add(new BattleEvent(
                        BattleEvent.TYPE_MONSTER_DEFEATED,
                        monster.getId(),
                        monster.getId(),
                        monster.getNickname() + " fainted due to " + effect.name() + "."
                ));
            }
        }
    }

    /**
     * Attempts to inflict a status condition if the target does not already have one.
     */
    public boolean tryApplyStatus(Monster target, StatusEffect effect, List<BattleEvent> events) {
        if (target == null || target.isFainted() || effect == null || effect == StatusEffect.NONE) {
            return false;
        }
        if (target.getStatusEffect() != StatusEffect.NONE) {
            return false;
        }
        target.setStatusEffect(effect);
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

    /**
     * Clears any active status condition on {@code target} and emits {@link BattleEvent#TYPE_STATUS_REMOVED}.
     */
    public boolean clearStatus(Monster target, List<BattleEvent> events, String description) {
        if (target == null || target.getStatusEffect() == StatusEffect.NONE) {
            return false;
        }
        StatusEffect previous = target.getStatusEffect();
        target.setStatusEffect(StatusEffect.NONE);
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
