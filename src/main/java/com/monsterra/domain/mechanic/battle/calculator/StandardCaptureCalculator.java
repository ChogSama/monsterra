package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;

import java.util.Objects;
import java.util.Random;

/**
 * Standard capture probability calculator implementing CAP-003:
 * {@code Capture Chance = Base Rate * HP Modifier * Status Modifier * Item Modifier}.
 */
public class StandardCaptureCalculator implements CaptureCalculator {
    private static final double DEFAULT_BASE_RATE = 0.35;
    private final Random random;

    public StandardCaptureCalculator() {
        this(new Random());
    }

    public StandardCaptureCalculator(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public double calculateCaptureChance(Monster target, Item captureItem) {
        if (target == null || target.isFainted() || captureItem == null || captureItem.getType() != ItemType.POKEBALL) {
            return 0.0;
        }
        if (captureItem.getEffectValue() >= 255) {
            return 1.0;
        }

        double maxHp = Math.max(1.0, target.getMaxHp());
        double hpModifier = (3.0 * maxHp - 2.0 * target.getCurrentHp()) / (3.0 * maxHp);
        double statusModifier = statusMultiplier(target);
        double itemModifier = itemMultiplier(captureItem);

        return Math.clamp(DEFAULT_BASE_RATE * hpModifier * statusModifier * itemModifier, 0.0, 1.0);
    }

    @Override
    public boolean attemptCapture(Monster target, Item captureItem) {
        double chance = calculateCaptureChance(target, captureItem);
        if (chance <= 0.0) {
            return false;
        }
        if (chance >= 1.0) {
            return true;
        }
        return random.nextDouble() < chance;
    }

    private double statusMultiplier(Monster target) {
        if (target.hasStatusEffect(StatusEffect.SLEEP) || target.hasStatusEffect(StatusEffect.FREEZE)
                || target.hasStatusEffect(StatusEffect.STUN)) {
            return 2.0;
        }
        if (target.hasStatusEffect(StatusEffect.PARALYSIS) || target.hasStatusEffect(StatusEffect.BURN)
                || target.hasStatusEffect(StatusEffect.POISON)) {
            return 1.5;
        }
        return 1.0;
    }

    private double itemMultiplier(Item captureItem) {
        int value = captureItem.getEffectValue();
        if (value <= 0) {
            return 1.0;
        }
        return value / 100.0 + 1.0;
    }
}
