package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.player.Trainer;

/**
 * Port responsible for placing a successfully captured wild monster into a trainer's team or collection.
 */
public interface CaptureHandler {

    /**
     * Destination where a captured monster was stored.
     */
    enum CapturePlacement {
        ACTIVE_TEAM,
        COLLECTION,
        REJECTED
    }

    /**
     * Handles ownership placement for a captured wild monster.
     *
     * @param trainer capturing trainer
     * @param capturedMonster captured wild monster
     * @return placement outcome
     */
    CapturePlacement handleCapture(Trainer trainer, Monster capturedMonster);
}
