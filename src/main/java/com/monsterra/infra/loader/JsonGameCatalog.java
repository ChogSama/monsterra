package com.monsterra.infra.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.world.AreaDefinition;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads, validates, and serves static game catalog data (skills, species, starters, and areas)
 * from read-only classpath resources.
 */
public class JsonGameCatalog implements GameCatalog {

    public static final String DEFAULT_SPECIES_RESOURCE = "/data/entity/species.json";
    public static final String DEFAULT_AREAS_RESOURCE = "/data/map/areas.json";

    private final Map<String, Skill> skillsById;
    private final SpeciesRegistry speciesRegistry;
    private final List<Species> starterSpecies;
    private final Map<String, AreaDefinition> areasById;

    private JsonGameCatalog(
            Map<String, Skill> skillsById,
            SpeciesRegistry speciesRegistry,
            List<Species> starterSpecies,
            Map<String, AreaDefinition> areasById
    ) {
        this.skillsById = Map.copyOf(skillsById);
        this.speciesRegistry = speciesRegistry;
        this.starterSpecies = List.copyOf(starterSpecies);
        this.areasById = Map.copyOf(areasById);
    }

    /**
     * Loads and validates the default game catalog from classpath JSON resources.
     */
    public static JsonGameCatalog loadDefault() {
        return loadFromResources(DEFAULT_SPECIES_RESOURCE, DEFAULT_AREAS_RESOURCE);
    }

    /**
     * Loads and validates game catalog data from the given classpath resource paths.
     */
    public static JsonGameCatalog loadFromResources(String speciesResourcePath, String areasResourcePath) {
        Gson gson = new GsonBuilder().create();
        SpeciesFileDto speciesFile = readJson(gson, speciesResourcePath, SpeciesFileDto.class);
        AreasFileDto areasFile = readJson(gson, areasResourcePath, AreasFileDto.class);

        Map<String, Skill> skills = parseSkills(speciesFile);
        List<Species> speciesList = parseSpecies(speciesFile, skills);
        SpeciesRegistry registry = new InMemorySpeciesRegistry(speciesList);
        validateEvolutionTargets(speciesList, registry);

        List<Species> starters = resolveStarters(speciesFile, registry);
        Map<String, AreaDefinition> areas = parseAreas(areasFile, registry);

        return new JsonGameCatalog(skills, registry, starters, areas);
    }

    private static <T> T readJson(Gson gson, String resourcePath, Class<T> type) {
        try (InputStream stream = JsonGameCatalog.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new GameException("Missing seed resource: " + resourcePath);
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                T parsed = gson.fromJson(reader, type);
                if (parsed == null) {
                    throw new GameException("Empty seed resource: " + resourcePath);
                }
                return parsed;
            }
        } catch (IOException ex) {
            throw new GameException("Failed to read seed resource: " + resourcePath, ex);
        }
    }

    private static Map<String, Skill> parseSkills(SpeciesFileDto dto) {
        if (dto.skills == null || dto.skills.isEmpty()) {
            throw new GameException("Seed data must define at least one skill.");
        }
        Map<String, Skill> map = new LinkedHashMap<>();
        for (SkillDto s : dto.skills) {
            Type skillType = Type.valueOf(s.type.trim().toUpperCase());
            StatusEffect inflictedStatus = (s.inflictedStatus != null && !s.inflictedStatus.isBlank())
                    ? StatusEffect.valueOf(s.inflictedStatus.trim().toUpperCase())
                    : StatusEffect.NONE;
            Skill skill = new Skill(
                    s.id,
                    s.name,
                    skillType,
                    s.power,
                    s.accuracy,
                    s.maxPp,
                    s.priority,
                    s.description,
                    inflictedStatus,
                    s.statusChance
            );
            if (map.putIfAbsent(skill.getId(), skill) != null) {
                throw new GameException("Duplicate skill ID in seed data: " + skill.getId());
            }
        }
        return map;
    }

    private static List<Species> parseSpecies(SpeciesFileDto dto, Map<String, Skill> skills) {
        if (dto.species == null || dto.species.isEmpty()) {
            throw new GameException("Seed data must define at least one species.");
        }
        List<Species> list = new ArrayList<>();
        for (SpeciesDto sp : dto.species) {
            if (sp.baseStats == null) {
                throw new GameException("Species missing baseStats: " + sp.id);
            }
            Stats stats = new Stats(
                    sp.baseStats.maxHp,
                    sp.baseStats.attack,
                    sp.baseStats.defense,
                    sp.baseStats.specialAttack,
                    sp.baseStats.specialDefense,
                    sp.baseStats.speed
            );
            List<Type> types = new ArrayList<>();
            if (sp.types != null) {
                for (String t : sp.types) {
                    types.add(Type.valueOf(t.trim().toUpperCase()));
                }
            }
            List<Skill> learnable = new ArrayList<>();
            if (sp.skillIds != null) {
                for (String skillId : sp.skillIds) {
                    Skill skill = skills.get(skillId);
                    if (skill == null) {
                        throw new GameException("Species '" + sp.id + "' references unknown skill: " + skillId);
                    }
                    learnable.add(skill);
                }
            }
            list.add(new Species(
                    sp.id,
                    sp.name,
                    stats,
                    types,
                    learnable,
                    sp.evolutionLevel,
                    sp.targetSpeciesId,
                    sp.description
            ));
        }
        return list;
    }

    private static void validateEvolutionTargets(List<Species> speciesList, SpeciesRegistry registry) {
        for (Species sp : speciesList) {
            if (sp.getTargetSpeciesId() != null && !sp.getTargetSpeciesId().isBlank()) {
                if (registry.findById(sp.getTargetSpeciesId()).isEmpty()) {
                    throw new GameException("Species '" + sp.getId() + "' references unknown evolution target: "
                            + sp.getTargetSpeciesId());
                }
            }
        }
    }

    private static List<Species> resolveStarters(SpeciesFileDto dto, SpeciesRegistry registry) {
        if (dto.starterSpeciesIds == null || dto.starterSpeciesIds.isEmpty()) {
            throw new GameException("Seed data must define at least one starter species.");
        }
        List<Species> starters = new ArrayList<>();
        for (String starterId : dto.starterSpeciesIds) {
            Species species = registry.findById(starterId)
                    .orElseThrow(() -> new GameException("Starter species not found in registry: " + starterId));
            starters.add(species);
        }
        return starters;
    }

    private static Map<String, AreaDefinition> parseAreas(AreasFileDto dto, SpeciesRegistry registry) {
        if (dto.areas == null || dto.areas.isEmpty()) {
            throw new GameException("Seed data must define at least one area.");
        }
        Map<String, AreaDefinition> map = new LinkedHashMap<>();
        for (AreaDto areaDto : dto.areas) {
            List<AreaDefinition.EncounterEntry> entries = new ArrayList<>();
            if (areaDto.encounters != null) {
                for (EncounterDto e : areaDto.encounters) {
                    if (registry.findById(e.speciesId).isEmpty()) {
                        throw new GameException("Area '" + areaDto.id + "' references unknown species: " + e.speciesId);
                    }
                    entries.add(new AreaDefinition.EncounterEntry(e.speciesId, e.weight));
                }
            }
            AreaDefinition area = new AreaDefinition(
                    areaDto.id,
                    areaDto.name,
                    areaDto.description,
                    areaDto.encounterRate,
                    areaDto.safeZone,
                    areaDto.minLevel,
                    areaDto.maxLevel,
                    areaDto.unlockedByDefault,
                    entries
            );
            if (map.putIfAbsent(area.getId(), area) != null) {
                throw new GameException("Duplicate area ID in seed data: " + area.getId());
            }
        }
        return map;
    }

    @Override
    public SpeciesRegistry getSpeciesRegistry() {
        return speciesRegistry;
    }

    @Override
    public Optional<Skill> findSkillById(String skillId) {
        if (skillId == null || skillId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(skillsById.get(skillId));
    }

    @Override
    public Collection<Skill> getAllSkills() {
        return List.copyOf(skillsById.values());
    }

    @Override
    public List<Species> getStarterSpecies() {
        return starterSpecies;
    }

    @Override
    public Optional<AreaDefinition> findAreaById(String areaId) {
        if (areaId == null || areaId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(areasById.get(areaId));
    }

    @Override
    public List<AreaDefinition> getAllAreas() {
        return List.copyOf(areasById.values());
    }

    private static final class SpeciesFileDto {
        List<SkillDto> skills;
        List<String> starterSpeciesIds;
        List<SpeciesDto> species;
    }

    private static final class SkillDto {
        String id;
        String name;
        String type;
        int power;
        int accuracy;
        int maxPp;
        int priority;
        String description;
        String inflictedStatus;
        int statusChance;
    }

    private static final class SpeciesDto {
        String id;
        String name;
        List<String> types;
        StatsDto baseStats;
        List<String> skillIds;
        int evolutionLevel;
        String targetSpeciesId;
        String description;
    }

    private static final class StatsDto {
        int maxHp;
        int attack;
        int defense;
        int specialAttack;
        int specialDefense;
        int speed;
    }

    private static final class AreasFileDto {
        List<AreaDto> areas;
    }

    private static final class AreaDto {
        String id;
        String name;
        String description;
        double encounterRate;
        boolean safeZone;
        int minLevel;
        int maxLevel;
        boolean unlockedByDefault;
        List<EncounterDto> encounters;
    }

    private static final class EncounterDto {
        String speciesId;
        int weight;
    }
}
