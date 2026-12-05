package com.monsterra.application.port;

import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.world.AreaDefinition;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Read-only contract for static game content (skills, species, starters, and areas).
 *
 * <p>Application use cases consume this port; {@code infra/loader} provides the
 * classpath-backed implementation.</p>
 */
public interface GameCatalog {

    /**
     * @return the registry of every configured species
     */
    SpeciesRegistry getSpeciesRegistry();

    /**
     * @param skillId the skill identifier
     * @return the skill template, or empty when unknown
     */
    Optional<Skill> findSkillById(String skillId);

    /**
     * @return every configured skill template
     */
    Collection<Skill> getAllSkills();

    /**
     * @return the species offered as starters, in catalog order
     */
    List<Species> getStarterSpecies();

    /**
     * @param areaId the area identifier
     * @return the area definition, or empty when unknown
     */
    Optional<AreaDefinition> findAreaById(String areaId);

    /**
     * @return every configured area
     */
    List<AreaDefinition> getAllAreas();
}
