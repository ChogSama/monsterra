package com.monsterra.infra.loader;

import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.application.port.GameCatalog;
import com.monsterra.domain.model.monster.Species;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonGameCatalogTest {

    @Test
    void loadsAndValidatesDefaultSeedData() {
        GameCatalog catalog = JsonGameCatalog.loadDefault();

        assertEquals(3, catalog.getStarterSpecies().size());
        assertFalse(catalog.getAllSkills().isEmpty());
        assertTrue(catalog.getSpeciesRegistry().getAll().size() >= 12);

        for (Species starter : catalog.getStarterSpecies()) {
            assertFalse(starter.getLearnableSkills().isEmpty());
            assertTrue(starter.getEvolutionLevel() > 0);
            assertTrue(catalog.getSpeciesRegistry().findById(starter.getTargetSpeciesId()).isPresent());
        }

        List<AreaDefinition> areas = catalog.getAllAreas();
        assertEquals(3, areas.size());
        assertTrue(catalog.findAreaById("area_starter").orElseThrow().isSafeZone());
        assertTrue(catalog.findAreaById("area_verdant_trail").orElseThrow().supportsWildEncounters());
    }
}
