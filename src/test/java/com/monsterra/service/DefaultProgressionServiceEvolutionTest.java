package com.monsterra.service;

import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.EvolutionResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.infra.loader.InMemorySpeciesRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultProgressionServiceEvolutionTest {

    private Species baseSpecies;
    private Species evolvedSpecies;
    private ProgressionUseCase service;

    @BeforeEach
    void setUp() {
        baseSpecies = new Species(
                "sp-base", "Ember", new Stats(100, 50, 40, 60), List.of(Type.FIRE),
                List.of(), 16, "sp-evolved", "Base form");
        evolvedSpecies = new Species(
                "sp-evolved", "Blaze", new Stats(150, 80, 60, 90), List.of(Type.FIRE),
                List.of(), 0, null, "Evolved form");
        service = new ProgressionUseCase(
                new DefaultProgressionService(),
                new InMemorySpeciesRegistry(List.of(baseSpecies, evolvedSpecies))
        );
    }

    @Test
    void evolutionIsOnlyAvailableAtOrAboveRequiredLevel() {
        Monster monster = new Monster("m-1", baseSpecies, 15);
        assertFalse(service.canEvolve(monster));

        monster.setLevel(16);
        assertTrue(service.canEvolve(monster));
    }

    @Test
    void evolutionBelowRequiredLevelFailsWithoutMutation() {
        Monster monster = new Monster("m-1", baseSpecies, 15);

        EvolutionResult result = service.evolve(monster);

        assertFalse(result.isSuccess());
        assertSame(baseSpecies, monster.getSpecies());
    }

    @Test
    void successfulEvolutionPreservesIndividualData() {
        Monster monster = new Monster("m-1", baseSpecies, 16);
        monster.setNickname("Sparky");
        monster.setExperience(123);
        monster.setCurrentHp(30);
        Skill skill = new Skill("sk-1", "Ember", Type.FIRE, 40, 100, 10, "A small flame.");
        monster.learnSkill(skill);

        EvolutionResult result = service.evolve(monster);

        assertTrue(result.isSuccess());
        assertSame(monster, result.getEvolvedMonster());
        assertSame(evolvedSpecies, monster.getSpecies());
        assertEquals("Sparky", monster.getNickname());
        assertEquals(16, monster.getLevel());
        assertEquals(123, monster.getExperience());
        assertEquals(1, monster.getSkills().size());
        assertEquals(skill, monster.getSkills().getFirst());
        assertEquals(30, monster.getCurrentHp());
        assertEquals(new Stats(262, 140, 105, 140, 105, 157), monster.getStats());
        assertTrue(result.getMessage().contains("Ember"));
        assertTrue(result.getMessage().contains("Blaze"));
    }

    @Test
    void evolutionClampsCurrentHpToNewMaximum() {
        Species shrinkingBase = new Species(
                "sp-shrinking-base", "Cinderling", new Stats(100, 50, 40, 60), List.of(Type.FIRE),
                List.of(), 16, "sp-smaller", "Base form with a smaller evolution");
        Species smallerEvolution = new Species(
                "sp-smaller", "Cinder", new Stats(50, 40, 30, 50), List.of(Type.FIRE),
                List.of(), 0, null, "Smaller evolved form");
        ProgressionUseCase shrinkingService = new ProgressionUseCase(
                new DefaultProgressionService(),
                new InMemorySpeciesRegistry(List.of(shrinkingBase, smallerEvolution))
        );
        Monster monster = new Monster("m-1", shrinkingBase, 16);
        monster.setCurrentHp(100);

        shrinkingService.evolve(monster);

        assertEquals(87, monster.getMaxHp());
        assertEquals(87, monster.getCurrentHp());
    }

    @Test
    void evolutionFailsWhenTargetSpeciesIsMissing() {
        Species orphan = new Species(
                "sp-orphan", "Orphan", new Stats(100, 50, 40, 60), List.of(Type.FIRE),
                List.of(), 10, "sp-missing", "Broken evolution data");
        ProgressionUseCase orphanService = new ProgressionUseCase(
                new DefaultProgressionService(),
                new InMemorySpeciesRegistry(List.of(orphan))
        );
        Monster monster = new Monster("m-2", orphan, 20);

        assertFalse(orphanService.canEvolve(monster));
        EvolutionResult result = orphanService.evolve(monster);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("sp-missing"));
        assertSame(orphan, monster.getSpecies());
    }

    @Test
    void speciesWithoutEvolutionRuleCannotEvolve() {
        Monster monster = new Monster("m-3", evolvedSpecies, 50);

        assertFalse(service.canEvolve(monster));
        assertFalse(service.evolve(monster).isSuccess());
    }

    @Test
    void cannotEvolveIntoSpeciesNotConfiguredAsTarget() {
        Species unrelatedSpecies = new Species(
                "sp-unrelated", "Unrelated", new Stats(90, 45, 45, 45), List.of(Type.WATER)
        );
        Monster monster = new Monster("m-4", baseSpecies, 16);
        DefaultProgressionService progressionService = new DefaultProgressionService();

        assertFalse(progressionService.canEvolve(monster, unrelatedSpecies));
        assertFalse(progressionService.evolve(monster, unrelatedSpecies).isSuccess());
        assertSame(baseSpecies, monster.getSpecies());
    }

    @Test
    void nullMonsterIsRejected() {
        assertThrows(NullPointerException.class, () -> service.evolve(null));
    }
}
