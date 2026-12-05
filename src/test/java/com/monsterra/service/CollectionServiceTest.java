package com.monsterra.service;

import com.monsterra.domain.mechanic.collection.CollectionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionServiceTest {

    private Species species;
    private Trainer trainer;
    private CollectionService collectionService;

    @BeforeEach
    void setUp() {
        species = new Species("sp-1", "Testmon", new Stats(100, 50, 40, 60), List.of(Type.WATER));
        trainer = new Trainer("t-1", "Ash");
        collectionService = new CollectionService();
    }

    @Test
    void addMonsterAddsToCollectionWithoutChangingTeam() {
        Monster monster = new Monster("m-1", species, 5);

        assertTrue(collectionService.addMonster(trainer, monster));
        assertEquals(1, trainer.getCollection().size());
        assertTrue(trainer.getTeam().isEmpty());
        assertFalse(collectionService.addMonster(trainer, monster));
    }

    @Test
    void capturedMonsterJoinsTeamWhileSpaceIsAvailable() {
        Monster monster = new Monster("m-1", species, 5);

        assertTrue(collectionService.addCapturedMonster(trainer, monster));
        assertEquals(1, trainer.getTeam().size());
        assertEquals(monster, trainer.getTeam().getActiveMonster());
    }

    @Test
    void capturedMonsterGoesToStorageWhenTeamIsFull() {
        for (int index = 0; index < Team.MAX_TEAM_SIZE; index++) {
            assertTrue(collectionService.addCapturedMonster(trainer, new Monster("m-" + index, species, 5)));
        }
        Monster overflow = new Monster("m-overflow", species, 5);

        assertTrue(collectionService.addCapturedMonster(trainer, overflow));

        assertEquals(Team.MAX_TEAM_SIZE, trainer.getTeam().size());
        assertEquals(7, trainer.getCollection().size());
        assertEquals(List.of(overflow), collectionService.getStorage(trainer));
    }

    @Test
    void promotesAndDemotesMonstersBetweenStorageAndTeam() {
        Monster active = new Monster("m-1", species, 5);
        Monster stored = new Monster("m-2", species, 5);
        collectionService.addCapturedMonster(trainer, active);
        collectionService.addCapturedMonster(trainer, stored);
        collectionService.moveToStorage(trainer, stored);

        assertEquals(1, trainer.getTeam().size());
        assertEquals(List.of(stored), collectionService.getStorage(trainer));

        assertTrue(collectionService.moveToTeam(trainer, stored));
        assertEquals(2, trainer.getTeam().size());
        assertTrue(collectionService.getStorage(trainer).isEmpty());
        assertFalse(collectionService.moveToTeam(trainer, stored));
    }

    @Test
    void lastTeamMemberCannotBeMovedToStorage() {
        Monster only = new Monster("m-1", species, 5);
        collectionService.addCapturedMonster(trainer, only);

        assertFalse(collectionService.moveToStorage(trainer, only));
        assertEquals(1, trainer.getTeam().size());
    }

    @Test
    void releaseRemovesMonsterButKeepsTeamUsable() {
        Monster first = new Monster("m-1", species, 5);
        Monster second = new Monster("m-2", species, 5);
        collectionService.addCapturedMonster(trainer, first);
        collectionService.addCapturedMonster(trainer, second);

        assertTrue(collectionService.releaseMonster(trainer, first));
        assertEquals(1, trainer.getCollection().size());
        assertEquals(second, trainer.getTeam().getActiveMonster());
        assertFalse(collectionService.releaseMonster(trainer, second));
    }

    @Test
    void findsMonstersByIdAndSpecies() {
        Monster first = new Monster("m-1", species, 5);
        Monster second = new Monster("m-2", species, 5);
        collectionService.addMonster(trainer, first);
        collectionService.addMonster(trainer, second);

        assertEquals(first, collectionService.findById(trainer, "m-1").orElseThrow());
        assertTrue(collectionService.findById(trainer, "missing").isEmpty());
        assertEquals(2, collectionService.findBySpeciesId(trainer, species.getId()).size());
        assertTrue(collectionService.findBySpeciesId(trainer, "missing").isEmpty());
    }

    @Test
    void healAllFullyRestoresOwnedMonsters() {
        Monster monster = new Monster("m-1", species, 5);
        collectionService.addMonster(trainer, monster);
        monster.takeDamage(50);
        monster.setStatusEffect(com.monsterra.domain.model.monster.StatusEffect.BURN);

        collectionService.healAll(trainer);

        assertEquals(monster.getMaxHp(), monster.getCurrentHp());
        assertEquals(com.monsterra.domain.model.monster.StatusEffect.NONE, monster.getStatusEffect());
    }

    @Test
    void enforcesCollectionCapacity() {
        for (int index = 0; index < CollectionService.MAX_COLLECTION_SIZE; index++) {
            assertTrue(collectionService.addMonster(trainer, new Monster("m-" + index, species, 5)));
        }

        assertTrue(collectionService.isCollectionFull(trainer));
        assertFalse(collectionService.addMonster(trainer, new Monster("m-extra", species, 5)));
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> collectionService.addMonster(null, new Monster("m", species, 5)));
        assertThrows(NullPointerException.class, () -> collectionService.addMonster(trainer, null));
    }
}
