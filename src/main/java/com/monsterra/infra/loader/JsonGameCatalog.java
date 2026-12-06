package com.monsterra.infra.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.SkillCategory;
import com.monsterra.domain.model.monster.SkillEffect;
import com.monsterra.domain.model.monster.SkillEffectCategory;
import com.monsterra.domain.model.monster.SkillEffectModifier;
import com.monsterra.domain.model.monster.SkillEffectTarget;
import com.monsterra.domain.model.monster.SkillSlot;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Tier;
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
            SkillCategory category = s.category == null || s.category.isBlank()
                    ? SkillCategory.ATTACK
                    : SkillCategory.valueOf(s.category.trim().toUpperCase());
            List<SkillEffect> effects = s.effects == null ? List.of() : s.effects.stream()
                    .map(JsonGameCatalog::toSkillEffect)
                    .toList();
            Skill skill = new Skill(s.id, s.name, skillType, s.power, s.accuracy,
                    s.description, SkillSlot.SIGNATURE_SKILL, category, 0, effects);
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
                    sp.baseStats.speed,
                    sp.baseStats.critRate,
                    sp.baseStats.critDamage
            );
            Tier tier = sp.tier == null || sp.tier.isBlank()
                    ? Tier.COMMON
                    : Tier.valueOf(sp.tier.trim().toUpperCase());
            int coreTotal = stats.getMaxHp() + stats.getAttack() + stats.getDefense() + stats.getSpeed();
            int expectedCoreTotal = (int) Math.round(300.0 * tier.getMultiplier());
            if (coreTotal != expectedCoreTotal || stats.getCritRate() != 5.0 || stats.getCritDamage() != 150.0) {
                throw new GameException("Species '" + sp.id + "' has invalid base Core Stats or CR/CD.");
            }
            if ((sp.signatureCooldown > 0 && (sp.signatureCooldown < 2 || sp.signatureCooldown > 3))
                    || (sp.speciesSkillCooldown > 0
                    && (sp.speciesSkillCooldown < 2 || sp.speciesSkillCooldown > 3))) {
                throw new GameException("Species '" + sp.id + "' has a skill cooldown outside 2-3 turns.");
            }
            List<Type> types = new ArrayList<>();
            if (sp.types != null) {
                for (String t : sp.types) {
                    types.add(Type.valueOf(t.trim().toUpperCase()));
                }
            }
            Type speciesType = types.isEmpty() ? null : types.getFirst();
            if (speciesType == null) {
                throw new GameException("Species has no Type: " + sp.id);
            }
            List<Skill> learnable = new ArrayList<>();
            int basicPower = speciesType == Type.NORMAL ? 120 : 100;
            learnable.add(new Skill(
                    "basic_" + sp.id,
                    "Basic Attack",
                    speciesType,
                    basicPower,
                    100,
                    "A reliable direct attack.",
                    SkillSlot.BASIC_ATTACK,
                    SkillCategory.ATTACK,
                    0
            ));

            String signatureId = sp.signatureSkillId;
            if (signatureId == null && sp.skillIds != null) {
                signatureId = sp.skillIds.stream()
                        .filter(skillId -> skills.containsKey(skillId)
                                && skills.get(skillId).getType() == speciesType)
                        .findFirst()
                        .orElse(null);
            }
            Skill signature = skills.get(signatureId);
            if (signature == null || signature.getType() != speciesType) {
                throw new GameException("Species '" + sp.id + "' requires a Signature Skill matching its Type.");
            }
            String resolvedSignatureId = signatureId;
            learnable.add(copySkillForSlot(signature, "signature_" + sp.id, SkillSlot.SIGNATURE_SKILL,
                    sp.signatureCooldown > 0 ? sp.signatureCooldown : 2));

            List<String> speciesSkillIds = sp.speciesSkillIds;
            if ((speciesSkillIds == null || speciesSkillIds.isEmpty()) && sp.skillIds != null) {
                speciesSkillIds = sp.skillIds.stream()
                        .filter(skillId -> skills.containsKey(skillId)
                                && skills.get(skillId).getType() == Type.NORMAL
                                && !skillId.equals(resolvedSignatureId))
                        .limit(1)
                        .toList();
            }
            if (speciesSkillIds != null) {
                for (String skillId : speciesSkillIds) {
                    Skill speciesSkill = skills.get(skillId);
                    if (speciesSkill == null || speciesSkill.getType() != Type.NORMAL) {
                        throw new GameException("Species '" + sp.id + "' has an invalid Species Skill: " + skillId);
                    }
                    learnable.add(copySkillForSlot(speciesSkill, "species_" + sp.id + "_" + skillId,
                            SkillSlot.SPECIES_SKILL,
                            sp.speciesSkillCooldown > 0 ? sp.speciesSkillCooldown : 2));
                }
            }
            list.add(new Species(
                    sp.id,
                    sp.name,
                    stats,
                    types,
                    learnable,
                    sp.description,
                    tier
            ));
        }
        return list;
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
        Optional<Skill> speciesSkill = speciesRegistry.getAll().stream()
                .flatMap(species -> species.getLearnableSkills().stream())
                .filter(skill -> skill.getId().equals(skillId))
                .findFirst();
        return speciesSkill.isPresent() ? speciesSkill : Optional.ofNullable(skillsById.get(skillId));
    }

    @Override
    public Collection<Skill> getAllSkills() {
        Map<String, Skill> allSkills = new LinkedHashMap<>();
        speciesRegistry.getAll().forEach(species -> species.getLearnableSkills()
                .forEach(skill -> allSkills.putIfAbsent(skill.getId(), skill)));
        skillsById.forEach(allSkills::putIfAbsent);
        return List.copyOf(allSkills.values());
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
        String description;
        String category;
        List<SkillEffectDto> effects;
    }

    private static SkillEffect toSkillEffect(SkillEffectDto dto) {
        if (dto == null || dto.category == null || dto.category.isBlank()
                || dto.modifier == null || dto.modifier.isBlank()
                || dto.target == null || dto.target.isBlank()) {
            throw new GameException("Skill effect must define category, modifier, and target.");
        }
        try {
            SkillEffectCategory category = SkillEffectCategory.valueOf(normalizeEnum(dto.category));
            int duration = dto.duration == null ? switch (category) {
                case STAT_BUFF, STAT_DEBUFF -> -1;
                case STATUS_CONDITION, SHIELD, HEAL, DAMAGE, RECOIL, CLEANSE, DISPEL -> 0;
            } : dto.duration;
            return new SkillEffect(
                    category,
                    SkillEffectModifier.valueOf(normalizeEnum(dto.modifier)),
                    SkillEffectTarget.valueOf(normalizeEnum(dto.target)),
                    dto.chance == null ? 100 : dto.chance,
                    dto.value == null ? 0.0 : dto.value,
                    duration,
                    dto.name
            );
        } catch (IllegalArgumentException ex) {
            throw new GameException("Skill effect has an invalid category, modifier, target, or value.", ex);
        }
    }

    private static String normalizeEnum(String value) {
        return value.trim().replaceAll("[\\s-]+", "_").toUpperCase(java.util.Locale.ROOT);
    }

    private static final class SkillEffectDto {
        String name;
        String category;
        String modifier;
        String target;
        Integer chance;
        Double value;
        Integer duration;
    }

    private static final class SpeciesDto {
        String id;
        String name;
        List<String> types;
        StatsDto baseStats;
        List<String> skillIds;
        String signatureSkillId;
        List<String> speciesSkillIds;
        int signatureCooldown;
        int speciesSkillCooldown;
        String description;
        String tier;
    }

    private static Skill copySkillForSlot(Skill source, String id, SkillSlot slot, int cooldown) {
        return new Skill(
                id,
                source.getName(),
                source.getType(),
                source.getPower(),
                source.getAccuracy(),
                source.getDescription(),
                slot,
                source.getCategory(),
                cooldown,
                source.getEffects()
        );
    }

    private static final class StatsDto {
        int maxHp;
        int attack;
        int defense;
        int speed;
        double critRate;
        double critDamage;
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
