package com.monsterra.battle.rules;

import com.monsterra.model.monster.Monster;
import com.monsterra.model.player.Trainer;

/**
 * Default {@link CaptureHandler} following TEAM-002:
 * adds captured monster to active Team if size &lt; 6, otherwise stores in Collection.
 */
public class DefaultCaptureHandler implements CaptureHandler {

    @Override
    public CapturePlacement handleCapture(Trainer trainer, Monster capturedMonster) {
        if (trainer == null || capturedMonster == null) {
            return CapturePlacement.REJECTED;
        }
        if (!trainer.getTeam().isFull()) {
            boolean addedToTeam = trainer.getTeam().addMonster(capturedMonster);
            trainer.addMonsterToCollection(capturedMonster);
            return addedToTeam ? CapturePlacement.ACTIVE_TEAM : CapturePlacement.REJECTED;
        }
        boolean addedToCollection = trainer.addMonsterToCollection(capturedMonster);
        return addedToCollection ? CapturePlacement.COLLECTION : CapturePlacement.REJECTED;
    }
}
