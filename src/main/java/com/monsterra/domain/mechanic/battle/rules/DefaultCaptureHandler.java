package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.mechanic.collection.CollectionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.player.Trainer;

import java.util.Objects;

/**
 * Default {@link CaptureHandler} following TEAM-002:
 * adds captured monster to active Team if size &lt; 6, otherwise stores in Collection.
 */
public class DefaultCaptureHandler implements CaptureHandler {
    private final CollectionService collectionService;

    public DefaultCaptureHandler() {
        this(new CollectionService());
    }

    public DefaultCaptureHandler(CollectionService collectionService) {
        this.collectionService = Objects.requireNonNull(collectionService, "Collection service cannot be null.");
    }

    @Override
    public CapturePlacement handleCapture(Trainer trainer, Monster capturedMonster) {
        if (trainer == null || capturedMonster == null) {
            return CapturePlacement.REJECTED;
        }
        boolean teamHasSpace = !trainer.getTeam().isFull();
        Monster ownedCapture = new MonsterFactory(new DefaultProgressionService())
                .createMonster(capturedMonster.getId(), capturedMonster.getSpecies(), capturedMonster.getNickname(), capturedMonster.getLevel());
        ownedCapture.setCurrentHp(capturedMonster.getCurrentHp()); // keeps the level and HP it was caught with
        if (!collectionService.addCapturedMonster(trainer, ownedCapture)) {
            return CapturePlacement.REJECTED;
        }
        return teamHasSpace ? CapturePlacement.ACTIVE_TEAM : CapturePlacement.COLLECTION;
    }
}
