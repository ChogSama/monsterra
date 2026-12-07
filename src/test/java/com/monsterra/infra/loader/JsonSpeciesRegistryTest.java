package com.monsterra.infra.loader;

import com.monsterra.domain.model.monster.Species;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonSpeciesRegistryTest {
    @Test
    void loadsBundledSpeciesAndTheirBattleMoves() {
        JsonSpeciesRegistry speciesRegistry = new JsonSpeciesRegistry();

        Species aquafin = speciesRegistry.findById("sp_aquafin").orElseThrow();

        assertEquals(70, speciesRegistry.getAll().size());
        assertEquals(95, aquafin.getBaseStats().getMaxHp());
        assertEquals("Basic Attack", aquafin.getLearnableSkills().getFirst().getName());
        assertEquals(4, aquafin.getLearnableSkills().size());
        assertTrue(speciesRegistry.findById("missing").isEmpty());
    }
}
