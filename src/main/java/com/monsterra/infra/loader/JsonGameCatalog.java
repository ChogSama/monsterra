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
import com.monsterra.domain.model.gym.Badge;
import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.domain.model.world.BossDefinition;
import com.monsterra.domain.model.world.GymDefinition;
import com.monsterra.domain.model.world.MemberSpec;
import com.monsterra.domain.model.world.RegionDefinition;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads, validates, and serves static game catalog data (skills, species, starters, areas,
 * regions, Gyms, and Bosses) from read-only classpath resources.
 */
public class JsonGameCatalog implements GameCatalog {

    public static final String DEFAULT_SPECIES_RESOURCE = "/data/entity/species.json";
    public static final String DEFAULT_AREAS_RESOURCE = "/data/map/areas.json";
    public static final String DEFAULT_PROGRESSION_RESOURCE = "/data/map/progression.json";

    private final Map<String, Skill> skillsById;
    private final SpeciesRegistry speciesRegistry;
    private final List<Species> starterSpecies;
    private final Map<String, AreaDefinition> areasById;
    private final Map<String, GymDefinition> gymsById;
    private final Map<String, BossDefinition> bossesById;
    private final Map<String, RegionDefinition> regionsById;

    private JsonGameCatalog(
            Map<String, Skill> skillsById,
            SpeciesRegistry speciesRegistry,
            List<Species> starterSpecies,
            Map<String, AreaDefinition> areasById,
            Map<String, GymDefinition> gymsById,
            Map<String, BossDefinition> bossesById,
            Map<String, RegionDefinition> regionsById
    ) {
        this.skillsById = Map.copyOf(skillsById);
        this.speciesRegistry = speciesRegistry;
        this.starterSpecies = List.copyOf(starterSpecies);
        this.areasById = Map.copyOf(areasById);
        this.gymsById = Collections.unmodifiableMap(new LinkedHashMap<>(gymsById));
        this.bossesById = Collections.unmodifiableMap(new LinkedHashMap<>(bossesById));
        this.regionsById = Collections.unmodifiableMap(new LinkedHashMap<>(regionsById));
    }

    /**
     * Loads and validates the default game catalog from classpath JSON resources.
     */
    public static JsonGameCatalog loadDefault() {
        return loadFromResources(DEFAULT_SPECIES_RESOURCE, DEFAULT_AREAS_RESOURCE, DEFAULT_PROGRESSION_RESOURCE);
    }

    /**
     * Loads and validates game catalog data from the given classpath resource paths,
     * using the default progression resource.
     */
    public static JsonGameCatalog loadFromResources(String speciesResourcePath, String areasResourcePath) {
        return loadFromResources(speciesResourcePath, areasResourcePath, DEFAULT_PROGRESSION_RESOURCE);
    }

    /**
     * Loads and validates game catalog data from the given classpath resource paths.
     */
    public static JsonGameCatalog loadFromResources(
            String speciesResourcePath,
            String areasResourcePath,
            String progressionResourcePath
    ) {
        Gson gson = new GsonBuilder().create();
        SpeciesFileDto speciesFile = readJson(gson, speciesResourcePath, SpeciesFileDto.class);
        AreasFileDto areasFile = readJson(gson, areasResourcePath, AreasFileDto.class);

        Map<String, Skill> skills = parseSkills(speciesFile);
        List<Species> speciesList = parseSpecies(speciesFile, skills);
        SpeciesRegistry registry = new InMemorySpeciesRegistry(speciesList);

        List<Species> starters = resolveStarters(speciesFile, registry);
        Map<String, AreaDefinition> areas = parseAreas(areasFile, registry);
        ProgressionData progression = progressionResourcePath == null || progressionResourcePath.isBlank()
                ? ProgressionData.empty()
                : parseProgression(readJson(gson, progressionResourcePath, ProgressionFileDto.class), registry, areas);

        return new JsonGameCatalog(skills, registry, starters, areas,
                progression.gymsById(), progression.bossesById(), progression.regionsById());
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

    private static ProgressionData parseProgression(
            ProgressionFileDto dto,
            SpeciesRegistry registry,
            Map<String, AreaDefinition> areas
    ) {
        if (dto == null) {
            return ProgressionData.empty();
        }
        Map<String, GymDefinition> gyms = new LinkedHashMap<>();
        Map<String, Badge> badgesById = new LinkedHashMap<>();
        if (dto.gyms != null) {
            for (GymDto gymDto : dto.gyms) {
                if (gymDto == null || gymDto.id == null || gymDto.id.isBlank()) {
                    throw new GameException("Gym seed data is missing an ID.");
                }
                if (gyms.containsKey(gymDto.id)) {
                    throw new GameException("Duplicate Gym ID in seed data: " + gymDto.id);
                }
                if (gymDto.badge == null || gymDto.badge.id == null || gymDto.badge.id.isBlank()) {
                    throw new GameException("Gym '" + gymDto.id + "' is missing a Badge reward.");
                }
                if (badgesById.containsKey(gymDto.badge.id)) {
                    throw new GameException("Duplicate Badge ID in seed data: " + gymDto.badge.id);
                }
                if (gymDto.areaId == null || !areas.containsKey(gymDto.areaId)) {
                    throw new GameException("Gym '" + gymDto.id + "' references unknown area: " + gymDto.areaId);
                }
                if (gymDto.leader == null) {
                    throw new GameException("Gym '" + gymDto.id + "' is missing a leader.");
                }
                List<MemberSpec> team = parseTeam(gymDto.leader.team, registry, "Gym '" + gymDto.id + "'");
                Badge badge = new Badge(
                        gymDto.badge.id,
                        gymDto.badge.name,
                        gymDto.badge.description,
                        gymDto.badge.statBoost
                );
                badgesById.put(badge.getId(), badge);
                GymDefinition gym = new GymDefinition(
                        gymDto.id,
                        gymDto.name,
                        gymDto.regionId,
                        gymDto.areaId,
                        gymDto.requiredLevel,
                        gymDto.requiredBadges,
                        gymDto.leader.id,
                        gymDto.leader.name,
                        gymDto.leader.title,
                        team,
                        badge,
                        gymDto.unlockAreaIds
                );
                validateUnlockAreas(gym.getId(), gym.getUnlockAreaIds(), areas);
                gyms.put(gym.getId(), gym);
            }
        }

        Map<String, BossDefinition> bosses = new LinkedHashMap<>();
        if (dto.bosses != null) {
            for (BossDto bossDto : dto.bosses) {
                if (bossDto == null || bossDto.id == null || bossDto.id.isBlank()) {
                    throw new GameException("Boss seed data is missing an ID.");
                }
                if (bosses.containsKey(bossDto.id)) {
                    throw new GameException("Duplicate Boss ID in seed data: " + bossDto.id);
                }
                if (bossDto.areaId == null || !areas.containsKey(bossDto.areaId)) {
                    throw new GameException("Boss '" + bossDto.id + "' references unknown area: " + bossDto.areaId);
                }
                List<MemberSpec> team = parseTeam(bossDto.team, registry, "Boss '" + bossDto.id + "'");
                BossDefinition boss = new BossDefinition(
                        bossDto.id,
                        bossDto.name,
                        bossDto.title,
                        bossDto.regionId,
                        bossDto.areaId,
                        bossDto.requiredBadges,
                        team,
                        bossDto.unlockAreaIds,
                        bossDto.unlockRegionIds,
                        bossDto.storyStepReward,
                        bossDto.finalBoss
                );
                validateUnlockAreas(boss.getId(), boss.getUnlockAreaIds(), areas);
                bosses.put(boss.getId(), boss);
            }
        }

        Map<String, RegionDefinition> regions = new LinkedHashMap<>();
        if (dto.regions != null) {
            for (RegionDto regionDto : dto.regions) {
                if (regionDto == null || regionDto.id == null || regionDto.id.isBlank()) {
                    throw new GameException("Region seed data is missing an ID.");
                }
                if (regions.containsKey(regionDto.id)) {
                    throw new GameException("Duplicate Region ID in seed data: " + regionDto.id);
                }
                if (regionDto.gymIds != null) {
                    for (String gymId : regionDto.gymIds) {
                        if (!gyms.containsKey(gymId)) {
                            throw new GameException("Region '" + regionDto.id + "' references unknown Gym: " + gymId);
                        }
                    }
                }
                if (regionDto.bossId != null && !bosses.containsKey(regionDto.bossId)) {
                    throw new GameException("Region '" + regionDto.id + "' references unknown Boss: " + regionDto.bossId);
                }
                if (regionDto.areaIds != null) {
                    for (String areaId : regionDto.areaIds) {
                        if (!areas.containsKey(areaId)) {
                            throw new GameException("Region '" + regionDto.id + "' references unknown area: " + areaId);
                        }
                    }
                }
                RegionDefinition region = new RegionDefinition(
                        regionDto.id,
                        regionDto.name,
                        regionDto.description,
                        regionDto.gymIds,
                        regionDto.bossId,
                        regionDto.areaIds,
                        regionDto.unlockedByDefault
                );
                regions.put(region.getId(), region);
            }
        }

        for (GymDefinition gym : gyms.values()) {
            if (!regions.containsKey(gym.getRegionId())) {
                throw new GameException("Gym '" + gym.getId() + "' references unknown region: " + gym.getRegionId());
            }
            for (String badgeId : gym.getRequiredBadges()) {
                if (!badgesById.containsKey(badgeId)) {
                    throw new GameException("Gym '" + gym.getId() + "' requires unknown Badge: " + badgeId);
                }
            }
        }
        for (BossDefinition boss : bosses.values()) {
            if (!regions.containsKey(boss.getRegionId())) {
                throw new GameException("Boss '" + boss.getId() + "' references unknown region: " + boss.getRegionId());
            }
            for (String badgeId : boss.getRequiredBadges()) {
                if (!badgesById.containsKey(badgeId)) {
                    throw new GameException("Boss '" + boss.getId() + "' requires unknown Badge: " + badgeId);
                }
            }
            for (String regionId : boss.getUnlockRegionIds()) {
                if (!regions.containsKey(regionId)) {
                    throw new GameException("Boss '" + boss.getId() + "' unlocks unknown region: " + regionId);
                }
            }
        }
        for (RegionDefinition region : regions.values()) {
            for (String gymId : region.getGymIds()) {
                GymDefinition gym = gyms.get(gymId);
                if (!region.getId().equals(gym.getRegionId())) {
                    throw new GameException("Region '" + region.getId() + "' lists Gym '" + gymId
                            + "' that belongs to region '" + gym.getRegionId() + "'.");
                }
            }
            BossDefinition boss = bosses.get(region.getBossId());
            if (boss == null) {
                throw new GameException("Region '" + region.getId() + "' has no configured Boss.");
            }
            if (!region.getId().equals(boss.getRegionId())) {
                throw new GameException("Region '" + region.getId() + "' lists Boss '" + boss.getId()
                        + "' that belongs to region '" + boss.getRegionId() + "'.");
            }
        }

        return new ProgressionData(gyms, bosses, regions);
    }

    private static List<MemberSpec> parseTeam(List<MemberDto> team, SpeciesRegistry registry, String owner) {
        if (team == null || team.isEmpty()) {
            throw new GameException(owner + " must define at least one team member.");
        }
        List<MemberSpec> members = new ArrayList<>();
        for (MemberDto member : team) {
            if (member == null || member.speciesId == null || registry.findById(member.speciesId).isEmpty()) {
                throw new GameException(owner + " references unknown species: "
                        + (member == null ? "null" : member.speciesId));
            }
            members.add(new MemberSpec(member.speciesId, member.level));
        }
        return List.copyOf(members);
    }

    private static void validateUnlockAreas(String ownerId, List<String> unlockAreaIds, Map<String, AreaDefinition> areas) {
        for (String areaId : unlockAreaIds) {
            if (!areas.containsKey(areaId)) {
                throw new GameException("'" + ownerId + "' unlocks unknown area: " + areaId);
            }
        }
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

    @Override
    public Optional<GymDefinition> findGymById(String gymId) {
        if (gymId == null || gymId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(gymsById.get(gymId));
    }

    @Override
    public List<GymDefinition> getAllGyms() {
        return List.copyOf(gymsById.values());
    }

    @Override
    public Optional<BossDefinition> findBossById(String bossId) {
        if (bossId == null || bossId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(bossesById.get(bossId));
    }

    @Override
    public List<BossDefinition> getAllBosses() {
        return List.copyOf(bossesById.values());
    }

    @Override
    public Optional<RegionDefinition> findRegionById(String regionId) {
        if (regionId == null || regionId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(regionsById.get(regionId));
    }

    @Override
    public List<RegionDefinition> getAllRegions() {
        return List.copyOf(regionsById.values());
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

    private record ProgressionData(
            Map<String, GymDefinition> gymsById,
            Map<String, BossDefinition> bossesById,
            Map<String, RegionDefinition> regionsById
    ) {
        private static ProgressionData empty() {
            return new ProgressionData(Map.of(), Map.of(), Map.of());
        }
    }

    private static final class ProgressionFileDto {
        List<RegionDto> regions;
        List<GymDto> gyms;
        List<BossDto> bosses;
    }

    private static final class RegionDto {
        String id;
        String name;
        String description;
        List<String> gymIds;
        String bossId;
        List<String> areaIds;
        boolean unlockedByDefault;
    }

    private static final class GymDto {
        String id;
        String name;
        String regionId;
        String areaId;
        int requiredLevel;
        List<String> requiredBadges;
        LeaderDto leader;
        BadgeDto badge;
        List<String> unlockAreaIds;
    }

    private static final class LeaderDto {
        String id;
        String name;
        String title;
        List<MemberDto> team;
    }

    private static final class BossDto {
        String id;
        String name;
        String title;
        String regionId;
        String areaId;
        List<String> requiredBadges;
        List<MemberDto> team;
        List<String> unlockAreaIds;
        List<String> unlockRegionIds;
        int storyStepReward;
        boolean finalBoss;
    }

    private static final class MemberDto {
        String speciesId;
        int level;
    }

    private static final class BadgeDto {
        String id;
        String name;
        String description;
        String statBoost;
    }
}
