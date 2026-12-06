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
        assertFalse(catalog.getAllGyms().isEmpty());
        assertFalse(catalog.getAllBosses().isEmpty());
        assertFalse(catalog.getAllRegions().isEmpty());
        assertTrue(catalog.findGymById("gym_verdant").isPresent());
        assertTrue(catalog.findBossById("boss_valley_warden").isPresent());
        assertEquals(0.0, catalog.getAllSkills().stream()
                .filter(skill -> skill.getId().equals("sk_ember_spark"))
                .findFirst().orElseThrow().getEffects().getFirst().value());

        for (Species starter : catalog.getStarterSpecies()) {
            assertFalse(starter.getLearnableSkills().isEmpty());
            assertNotNull(starter.getTier());
        }

        List<AreaDefinition> areas = catalog.getAllAreas();
        assertEquals(6, areas.size());
        assertTrue(catalog.findAreaById("area_starter").orElseThrow().isSafeZone());
        assertTrue(catalog.findAreaById("area_verdant_trail").orElseThrow().supportsWildEncounters());
    }
}
