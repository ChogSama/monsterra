package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.monster.Monster;

/**
 * Strategy interface for calculating capture probability and resolving capture rolls (CAP-003).
 */
public interface CaptureCalculator {

    /**
     * Calculates capture probability in [0.0, 1.0].
     *
     * @param target wild monster being targeted
     * @param captureItem pokeball/capture item used
     * @return capture probability between 0.0 and 1.0
     */
    double calculateCaptureChance(Monster target, Item captureItem);

    /**
     * Rolls whether a capture attempt succeeds.
     *
     * @param target wild monster being targeted
     * @param captureItem capture item used
     * @return true if captured, false otherwise
     */
    boolean attemptCapture(Monster target, Item captureItem);
}
