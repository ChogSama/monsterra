package com.monsterra.service;

import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.infra.loader.InMemorySpeciesRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemorySpeciesRegistryTest {

    private static Species species(String id) {
        return new Species(id, "Species-" + id, new Stats(100, 50, 40, 60), List.of(Type.FIRE));
    }

    @Test
    void indexesSpeciesById() {
        Species fire = species("sp-1");
        Species water = species("sp-2");
        InMemorySpeciesRegistry registry = new InMemorySpeciesRegistry(List.of(fire, water));

        assertEquals(fire, registry.findById("sp-1").orElseThrow());
        assertEquals(2, registry.getAll().size());
        assertTrue(registry.findById("missing").isEmpty());
        assertTrue(registry.findById(null).isEmpty());
    }

    @Test
    void rejectsDuplicateIdsAndNullEntries() {
        assertThrows(IllegalArgumentException.class,
                () -> new InMemorySpeciesRegistry(List.of(species("sp-1"), species("sp-1"))));
        assertThrows(IllegalArgumentException.class,
                () -> new InMemorySpeciesRegistry(java.util.Arrays.asList(species("sp-1"), null)));
    }

    @Test
    void emptyRegistryFindsNothing() {
        SpeciesRegistry registry = SpeciesRegistry.empty();

        assertTrue(registry.findById("sp-1").isEmpty());
        assertTrue(registry.getAll().isEmpty());
    }
}
