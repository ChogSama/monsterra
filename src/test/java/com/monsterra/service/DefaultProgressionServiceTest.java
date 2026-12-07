package com.monsterra.service;

import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultProgressionServiceTest {

    private Species species;
    private DefaultProgressionService service;

    @BeforeEach
    void setUp() {
        species = new Species("sp-1", "Testmon", new Stats(100, 50, 40, 60), List.of(Type.FIRE));
        service = new DefaultProgressionService();
    }

    @Test
    void expCurveMatchesDesignTiers() {
        assertEquals(100, service.expToNextLevel(1));
        assertEquals(125, service.expToNextLevel(2));
        assertEquals(975, service.expToNextLevel(19));
        assertEquals(525, service.expToNextLevel(20));
        assertEquals(1475, service.expToNextLevel(39));
        assertEquals(1050, service.expToNextLevel(40));
        assertEquals(2950, service.expToNextLevel(59));
        assertEquals(2550, service.expToNextLevel(60));
        assertEquals(4450, service.expToNextLevel(79));
        assertEquals(4550, service.expToNextLevel(80));
        assertEquals(6450, service.expToNextLevel(99));
        assertEquals(0, service.expToNextLevel(100));
    }

    @Test
    void totalExpMatchesDesignCandyTable() {
        assertEquals(0, service.totalExpToLevel(1));
        assertEquals(10_000, service.totalExpToLevel(20));
        assertEquals(30_000, service.totalExpToLevel(40));
        assertEquals(250_000, service.totalExpToLevel(100));
    }

    @Test
    void rejectsInvalidLevelsAndExperience() {
        assertThrows(IllegalArgumentException.class, () -> service.expToNextLevel(0));
        assertThrows(IllegalArgumentException.class, () -> service.expToNextLevel(101));
        assertThrows(IllegalArgumentException.class, () -> service.totalExpToLevel(0));

        Monster monster = new Monster("m-1", species, 1);
        assertThrows(IllegalArgumentException.class, () -> service.grantExperience(monster, -1));
        assertThrows(NullPointerException.class, () -> service.grantExperience(null, 10));
    }

    @Test
    void processesMultipleConsecutiveLevelUpsAndCarriesOverflow() {
        Monster monster = new Monster("m-1", species, 1);

        service.grantExperience(monster, 250);
        List<LevelUpResult> results = service.processLevelUp(monster);

        assertEquals(2, results.size());
        assertEquals(1, results.get(0).getPreviousLevel());
        assertEquals(2, results.get(0).getNewLevel());
        assertEquals(2, results.get(1).getPreviousLevel());
        assertEquals(3, results.get(1).getNewLevel());
        assertEquals(3, monster.getLevel());
        assertEquals(25, monster.getExperience());
        assertFalse(service.canLevelUp(monster));
    }

    @Test
    void processesAllLevelUpsInOneReward() {
        Monster monster = new Monster("m-1", species, 1);

        service.grantExperience(monster, 10_000);
        List<LevelUpResult> results = service.processLevelUp(monster);

        assertEquals(19, results.size());
        assertEquals(20, monster.getLevel());
        assertEquals(0, monster.getExperience());
    }

    @Test
    void doesNotExceedMaximumLevel() {
        Monster monster = new Monster("m-1", species, DefaultProgressionService.MAX_LEVEL);

        service.grantExperience(monster, 5_000);
        List<LevelUpResult> results = service.processLevelUp(monster);

        assertTrue(results.isEmpty());
        assertEquals(DefaultProgressionService.MAX_LEVEL, monster.getLevel());
        assertEquals(0, monster.getExperience());
    }

    @Test
    void recalculatesStatsFromSpeciesBaseAndLevel() {
        Monster monster = new Monster("m-1", species, 1);

        service.grantExperience(monster, 100);
        service.processLevelUp(monster);

        Stats expected = new Stats(16, 7, 6, 7, 5, 150);
        assertEquals(expected, monster.getStats());
        assertEquals(expected, service.statsForLevel(species, 2));
    }

    @Test
    void preservesMissingHpWhenMaximumHpGrows() {
        Monster monster = new Monster("m-1", species, "Testmon", 1, 0, service.statsForLevel(species, 1), List.of());
        monster.setCurrentHp(5);

        service.grantExperience(monster, 100);
        service.processLevelUp(monster);

        // max HP 13 -> 16: the 8 missing HP stay missing, the 3 new ones are gained
        assertEquals(8, monster.getCurrentHp());
        assertEquals(16, monster.getMaxHp());
    }

    @Test
    void doesNotReviveFaintedMonsterOnLevelUp() {
        Monster monster = new Monster("m-1", species, 1);
        monster.takeDamage(10_000);

        service.grantExperience(monster, 100);
        service.processLevelUp(monster);

        assertTrue(monster.isFainted());
        assertEquals(0, monster.getCurrentHp());
    }
}
