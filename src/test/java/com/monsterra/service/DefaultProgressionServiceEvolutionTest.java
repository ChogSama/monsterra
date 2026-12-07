package com.monsterra.service;

import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.domain.mechanic.progression.AscensionResult;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.WorldProgress;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultProgressionServiceAscensionTest {

    private Species species;
    private ProgressionUseCase service;

    @BeforeEach
    void setUp() {
        species = new Species("sp-base", "Ember", new Stats(100, 50, 40, 60), List.of(Type.FIRE));
        service = new ProgressionUseCase(new DefaultProgressionService());
    }

    @Test
    void ascensionRequiresLevelChapterAndMaterials() {
        Monster monster = new Monster("m-1", species, 20);
        Trainer trainer = new Trainer("t-1", "Ada");
        WorldProgress progress = new WorldProgress("area_starter");

        assertFalse(service.canAscend(monster, trainer, progress));
        progress.setStoryStep(1);
        assertFalse(service.canAscend(monster, trainer, progress));

        trainer.getInventory().addItem("fire_stone", 5);
        trainer.addMoney(1_000);
        assertTrue(service.canAscend(monster, trainer, progress));
    }

    @Test
    void successfulAscensionConsumesResourcesAndRaisesPhaseStats() {
        Monster monster = new Monster("m-1", species, "Ember", 20, 0,
                new DefaultProgressionService().statsForLevel(species, 20), List.of());
        monster.setCurrentHp(20);
        Trainer trainer = new Trainer("t-1", "Ada");
        trainer.getInventory().addItem("fire_stone", 5);
        trainer.addMoney(1_000);
        WorldProgress progress = new WorldProgress("area_starter");
        progress.setStoryStep(1);
        Stats statsBefore = monster.getStats();

        AscensionResult result = service.ascend(monster, trainer, progress);

        assertTrue(result.isSuccess());
        assertEquals(1, monster.getAscensionPhase());
        assertEquals(40, monster.getLevelCap());
        assertNotSame(statsBefore, monster.getStats());
        assertTrue(monster.getStats().getAttack() > statsBefore.getAttack());
        assertEquals(0, trainer.getInventory().getItemCount("fire_stone"));
        assertEquals(0, trainer.getMoney());
    }

    @Test
    void failedAscensionDoesNotConsumeAnyResources() {
        Monster monster = new Monster("m-1", species, "Ember", 40, 0,
                new DefaultProgressionService().statsForLevel(species, 40, 1), List.of(), 1);
        Trainer trainer = new Trainer("t-1", "Ada");
        trainer.getInventory().addItem("fire_stone", 15);
        trainer.addMoney(5_000);
        WorldProgress progress = new WorldProgress("area_starter");
        progress.setStoryStep(2);
        trainer.getInventory().addItem("species_shard_sp-base", 4);

        AscensionResult result = service.ascend(monster, trainer, progress);

        assertFalse(result.isSuccess());
        assertEquals(1, monster.getAscensionPhase());
        assertEquals(15, trainer.getInventory().getItemCount("fire_stone"));
        assertEquals(4, trainer.getInventory().getItemCount("species_shard_sp-base"));
        assertEquals(5_000, trainer.getMoney());
    }

    @Test
    void reachingLevelOneHundredAutomaticallyGrantsFinalAscension() {
        DefaultProgressionService progression = new DefaultProgressionService();
        Monster monster = new Monster("m-1", species, "Ember", 99, 6_450,
                progression.statsForLevel(species, 99), List.of(), 4);

        progression.processLevelUp(monster);

        assertEquals(100, monster.getLevel());
        assertEquals(5, monster.getAscensionPhase());
        assertEquals(100, monster.getLevelCap());
    }

    @Test
    void estimatesLevelAfterCandyExperienceWithoutChangingMonster() {
        Monster monster = new Monster("m-1", species, "Ember", 1, 50,
                new DefaultProgressionService().statsForLevel(species, 1), List.of());

        assertEquals(3, service.estimateLevelAfterExperience(monster, 200));
        assertEquals(1, monster.getLevel());
        assertEquals(50, monster.getExperience());
    }

    @Test
    void calculatesCandyNeededToReachCurrentLevelCap() {
        Monster monster = new Monster("m-1", species, "Ember", 19, 0,
                new DefaultProgressionService().statsForLevel(species, 19), List.of());

        assertEquals(1, service.experienceCandiesToLevelCap(monster, 1_000));
        assertEquals(0, service.experienceCandiesToLevelCap(
                new Monster("m-2", species, "Ember", 20, 0,
                        new DefaultProgressionService().statsForLevel(species, 20), List.of()), 1_000));
    }
}
