package com.monsterra.application.usecase;

import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.infra.loader.JsonGameCatalog;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EncounterServiceTest {

    @Test
    void safeZoneNeverProducesEncounter() {
        JsonGameCatalog catalog = JsonGameCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        EncounterService service = new EncounterService(
                catalog.getSpeciesRegistry(),
                new MonsterFactory(progression),
                new Random(1L)
        );

        AreaDefinition safeZone = catalog.findAreaById("area_starter").orElseThrow();
        assertTrue(service.tryGenerateWildEncounter(safeZone).isEmpty());
    }

    @Test
    void spawnsValidWildMonsterInEligibleArea() {
        JsonGameCatalog catalog = JsonGameCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        EncounterService service = new EncounterService(
                catalog.getSpeciesRegistry(),
                new MonsterFactory(progression),
                new Random(7L)
        );

        AreaDefinition trail = catalog.findAreaById("area_verdant_trail").orElseThrow();
        Monster wild = service.spawnWildMonster(trail);

        assertNotNull(wild);
        assertTrue(wild.getLevel() >= trail.getMinLevel() && wild.getLevel() <= trail.getMaxLevel());
        assertFalse(wild.getSkills().isEmpty());
        assertTrue(wild.getCurrentHp() > 0);

        // Verify two spawned monsters do not share mutable Skill PP state
        Monster second = service.spawnWildMonster(trail);
        wild.getSkills().getFirst().consumePp();
        assertEquals(second.getSkills().getFirst().getMaxPp(), second.getSkills().getFirst().getPp());
    }

    @Test
    void deterministicRandomCanSuppressOrTriggerEncounter() {
        JsonGameCatalog catalog = JsonGameCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        AreaDefinition trail = catalog.findAreaById("area_verdant_trail").orElseThrow();

        Random alwaysHigh = new Random() {
            @Override
            public double nextDouble() {
                return 0.99;
            }
        };
        EncounterService missService = new EncounterService(
                catalog.getSpeciesRegistry(),
                new MonsterFactory(progression),
                alwaysHigh
        );
        assertTrue(missService.tryGenerateWildEncounter(trail).isEmpty());

        Random alwaysLow = new Random() {
            @Override
            public double nextDouble() {
                return 0.0;
            }
        };
        EncounterService hitService = new EncounterService(
                catalog.getSpeciesRegistry(),
                new MonsterFactory(progression),
                alwaysLow
        );
        Optional<Monster> wild = hitService.tryGenerateWildEncounter(trail);
        assertTrue(wild.isPresent());
    }
}
