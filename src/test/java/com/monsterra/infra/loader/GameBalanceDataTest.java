package com.monsterra.infra.loader;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Tier;
import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.domain.model.world.BossDefinition;
import com.monsterra.domain.model.world.GymDefinition;
import com.monsterra.domain.model.world.MemberSpec;
import com.monsterra.domain.model.world.RegionDefinition;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the shipped content against the balance and integrity regressions found during
 * release stabilization (R01).
 *
 * <p>These are data contracts, not gameplay simulations: they encode the rules the seed data
 * must satisfy so a designer cannot silently re-introduce an inverted difficulty curve or an
 * encounter table where rare tiers dominate the pool.</p>
 */
class GameBalanceDataTest {

    /** Story order of the curated challenges; difficulty must never step backwards along it. */
    private static final List<String> CHALLENGE_ORDER = List.of(
            "gym_verdant",
            "gym_whisper",
            "boss_valley_warden",
            "gym_highland",
            "boss_skyfall_tyrant"
    );

    /** A single Elite entry may never be more common than this weight (COMMON staples use 10-12). */
    private static final int MAX_ELITE_ENTRY_WEIGHT = 4;

    private static GameCatalog catalog;
    private static Map<String, Species> speciesById;

    @BeforeAll
    static void loadCatalog() {
        catalog = JsonGameCatalog.loadDefault();
        speciesById = new LinkedHashMap<>();
        for (Species species : catalog.getSpeciesRegistry().getAll()) {
            speciesById.put(species.getId(), species);
        }
    }

    @Test
    @DisplayName("Encounter tables are deduplicated, resolve to known species, and keep Elites rare")
    void encounterTablesAreBalanced() {
        for (AreaDefinition area : catalog.getAllAreas()) {
            List<AreaDefinition.EncounterEntry> encounters = area.getEncounters();
            if (area.isSafeZone()) {
                assertTrue(encounters.isEmpty(),
                        () -> area.getId() + " is a safe zone but defines wild encounters");
                continue;
            }
            assertFalse(encounters.isEmpty(), () -> area.getId() + " has no encounters but is not a safe zone");

            Set<String> seen = new HashSet<>();
            int commonWeight = 0;
            int eliteWeight = 0;
            for (AreaDefinition.EncounterEntry entry : encounters) {
                assertTrue(entry.weight() > 0,
                        () -> area.getId() + " has a non-positive weight for " + entry.speciesId());
                assertTrue(seen.add(entry.speciesId()),
                        () -> area.getId() + " lists " + entry.speciesId() + " more than once");
                Species species = speciesById.get(entry.speciesId());
                assertNotNull(species, () -> area.getId() + " references unknown species " + entry.speciesId());

                if (species.getTier() == Tier.ELITE) {
                    assertTrue(entry.weight() <= MAX_ELITE_ENTRY_WEIGHT,
                            () -> area.getId() + " gives Elite " + entry.speciesId()
                                    + " weight " + entry.weight() + " (max " + MAX_ELITE_ENTRY_WEIGHT + ")");
                    eliteWeight += entry.weight();
                } else {
                    commonWeight += entry.weight();
                }
            }

            int totalWeight = commonWeight + eliteWeight;
            if (totalWeight == 0) {
                continue;
            }
            double eliteShare = (double) eliteWeight / totalWeight;
            double ceiling = area.getMaxLevel() <= 12 ? 0.30 : 0.50;
            assertTrue(eliteShare <= ceiling,
                    () -> area.getId() + " Elite share is " + Math.round(eliteShare * 100)
                            + "% (ceiling " + Math.round(ceiling * 100) + "%)");
        }
    }

    @Test
    @DisplayName("Every species is obtainable from a starter, the wild, or a curated team")
    void everySpeciesIsObtainable() {
        Set<String> obtainable = new HashSet<>();
        catalog.getStarterSpecies().forEach(species -> obtainable.add(species.getId()));
        for (AreaDefinition area : catalog.getAllAreas()) {
            area.getEncounters().forEach(entry -> obtainable.add(entry.speciesId()));
        }
        for (GymDefinition gym : catalog.getAllGyms()) {
            gym.getTeam().forEach(member -> obtainable.add(member.speciesId()));
        }
        for (BossDefinition boss : catalog.getAllBosses()) {
            boss.getTeam().forEach(member -> obtainable.add(member.speciesId()));
        }

        List<String> orphans = speciesById.keySet().stream()
                .filter(id -> !obtainable.contains(id))
                .toList();
        assertTrue(orphans.isEmpty(), () -> "Species that cannot be encountered or recruited: " + orphans);
    }

    @Test
    @DisplayName("Species base stats match the tier envelope from the design documents")
    void speciesStatsFollowTierEnvelope() {
        for (Species species : speciesById.values()) {
            int total = species.getBaseStats().getMaxHp()
                    + species.getBaseStats().getAttack()
                    + species.getBaseStats().getDefense()
                    + species.getBaseStats().getSpeed();
            int expected = switch (species.getTier()) {
                case COMMON -> 300;
                case ELITE -> 360;
                case EPIC -> 420;
                case LEGENDARY -> 480;
                case MYTHICAL -> 510;
            };
            assertEquals(expected, total, () -> species.getId() + " total base stats drifted from its tier");
            assertTrue(species.getBaseStats().getMaxHp() > 0, () -> species.getId() + " has no HP");
            assertFalse(species.getLearnableSkills().isEmpty(), () -> species.getId() + " has no skills");
            assertEquals(species.getLearnableSkills().size(),
                    species.getLearnableSkills().stream().map(skill -> skill.getId()).distinct().count(),
                    () -> species.getId() + " lists a skill more than once");
        }
    }

    @Test
    @DisplayName("Curated Gym and Boss teams ramp up in size and level along the story order")
    void challengeCurveRampsUp() {
        List<String> problems = new ArrayList<>();
        int previousSize = 0;
        int previousMinLevel = 0;
        int previousMaxLevel = 0;
        int index = 0;

        for (String challengeId : CHALLENGE_ORDER) {
            Challenge challenge = findChallenge(challengeId);
            assertNotNull(challenge, () -> "Missing challenge in seed data: " + challengeId);
            List<MemberSpec> team = challenge.team();

            if (team.size() < 3 || team.size() > 6) {
                problems.add(challengeId + " has " + team.size() + " Monsters (expected 3-6)");
            }
            if (team.size() < previousSize) {
                problems.add(challengeId + " shrinks the team from " + previousSize + " to " + team.size());
            }

            Set<String> uniqueSpecies = new HashSet<>();
            int minLevel = Integer.MAX_VALUE;
            int maxLevel = 0;
            for (int i = 0; i < team.size(); i++) {
                MemberSpec member = team.get(i);
                assertNotNull(speciesById.get(member.speciesId()),
                        () -> challengeId + " references unknown species " + member.speciesId());
                assertTrue(uniqueSpecies.add(member.speciesId()),
                        () -> challengeId + " uses " + member.speciesId() + " twice");
                minLevel = Math.min(minLevel, member.level());
                maxLevel = Math.max(maxLevel, member.level());
                if (i > 0 && member.level() < team.get(i - 1).level()) {
                    problems.add(challengeId + " levels go backwards at slot " + i);
                }
            }
            if (maxLevel - minLevel > 4) {
                problems.add(challengeId + " spreads " + (maxLevel - minLevel) + " levels inside one team");
            }
            if (index > 0) {
                if (minLevel < previousMinLevel) {
                    problems.add(challengeId + " starts lower (Lv." + minLevel + ") than the previous challenge (Lv."
                            + previousMinLevel + ")");
                }
                if (maxLevel < previousMaxLevel) {
                    problems.add(challengeId + " peaks lower (Lv." + maxLevel + ") than the previous challenge (Lv."
                            + previousMaxLevel + ")");
                }
            }
            previousSize = team.size();
            previousMinLevel = minLevel;
            previousMaxLevel = maxLevel;
            index++;
        }

        assertTrue(problems.isEmpty(), () -> "Challenge curve regressions: " + problems);
    }

    @Test
    @DisplayName("Gym level gates are reachable just before their leader's team")
    void gymLevelGatesMatchLeaderTeam() {
        for (GymDefinition gym : catalog.getAllGyms()) {
            int lowestMember = gym.getTeam().stream().mapToInt(MemberSpec::level).min().orElseThrow();
            int highestMember = gym.getTeam().stream().mapToInt(MemberSpec::level).max().orElseThrow();

            assertTrue(gym.getRequiredLevel() <= highestMember,
                    () -> gym.getId() + " requires Lv." + gym.getRequiredLevel()
                            + " but its leader tops out at Lv." + highestMember);
            assertTrue(gym.getRequiredLevel() >= lowestMember - 2,
                    () -> gym.getId() + " requires Lv." + gym.getRequiredLevel()
                            + " while its leader starts at Lv." + lowestMember + " (too steep)");
        }
    }

    @Test
    @DisplayName("Regions, areas, and badges form a closed reference graph")
    void worldContentReferencesResolve() {
        Set<String> badges = new HashSet<>();
        for (GymDefinition gym : catalog.getAllGyms()) {
            assertNotNull(catalog.findRegionById(gym.getRegionId()).orElse(null),
                    () -> gym.getId() + " points at unknown region " + gym.getRegionId());
            assertNotNull(catalog.findAreaById(gym.getAreaId()).orElse(null),
                    () -> gym.getId() + " points at unknown area " + gym.getAreaId());
            gym.getUnlockAreaIds().forEach(areaId -> assertNotNull(catalog.findAreaById(areaId).orElse(null),
                    () -> gym.getId() + " unlocks unknown area " + areaId));
            assertTrue(badges.add(gym.getBadge().getId()), () -> "Duplicate badge id " + gym.getBadge().getId());
        }

        for (BossDefinition boss : catalog.getAllBosses()) {
            assertNotNull(catalog.findRegionById(boss.getRegionId()).orElse(null),
                    () -> boss.getId() + " points at unknown region " + boss.getRegionId());
            assertNotNull(catalog.findAreaById(boss.getAreaId()).orElse(null),
                    () -> boss.getId() + " points at unknown area " + boss.getAreaId());
            boss.getUnlockAreaIds().forEach(areaId -> assertNotNull(catalog.findAreaById(areaId).orElse(null),
                    () -> boss.getId() + " unlocks unknown area " + areaId));
            boss.getUnlockRegionIds().forEach(regionId -> assertNotNull(catalog.findRegionById(regionId).orElse(null),
                    () -> boss.getId() + " unlocks unknown region " + regionId));
            boss.getRequiredBadges().forEach(badgeId -> assertTrue(badges.contains(badgeId),
                    () -> boss.getId() + " requires unknown badge " + badgeId));
        }

        Map<String, Integer> areaOwners = new LinkedHashMap<>();
        for (RegionDefinition region : catalog.getAllRegions()) {
            assertNotNull(catalog.findBossById(region.getBossId()).orElse(null),
                    () -> region.getId() + " points at unknown boss " + region.getBossId());
            region.getGymIds().forEach(gymId -> assertNotNull(catalog.findGymById(gymId).orElse(null),
                    () -> region.getId() + " lists unknown gym " + gymId));
            region.getAreaIds().forEach(areaId -> {
                assertNotNull(catalog.findAreaById(areaId).orElse(null),
                        () -> region.getId() + " lists unknown area " + areaId);
                areaOwners.merge(areaId, 1, Integer::sum);
            });
        }
        for (AreaDefinition area : catalog.getAllAreas()) {
            assertEquals(1, areaOwners.getOrDefault(area.getId(), 0),
                    () -> area.getId() + " must belong to exactly one region");
        }
    }

    @Test
    @DisplayName("Area level bands widen monotonically with their entry level")
    void areaLevelBandsFollowStoryOrder() {
        List<AreaDefinition> ordered = catalog.getAllAreas().stream()
                .sorted(java.util.Comparator.comparingInt(AreaDefinition::getMinLevel)
                        .thenComparingInt(AreaDefinition::getMaxLevel))
                .toList();
        int previousMin = 0;
        int previousMax = 0;
        for (AreaDefinition area : ordered) {
            assertTrue(area.getMaxLevel() >= area.getMinLevel(),
                    () -> area.getId() + " has an inverted level band");
            assertTrue(area.getMinLevel() >= previousMin,
                    () -> area.getId() + " starts below the previous area");
            assertTrue(area.getMaxLevel() >= previousMax,
                    () -> area.getId() + " caps below the previous area");
            previousMin = area.getMinLevel();
            previousMax = area.getMaxLevel();
        }
    }

    private static Challenge findChallenge(String challengeId) {
        return catalog.findGymById(challengeId)
                .map(gym -> new Challenge(gym.getId(), gym.getTeam()))
                .or(() -> catalog.findBossById(challengeId).map(boss -> new Challenge(boss.getId(), boss.getTeam())))
                .orElse(null);
    }

    private record Challenge(String id, List<MemberSpec> team) {
    }
}
