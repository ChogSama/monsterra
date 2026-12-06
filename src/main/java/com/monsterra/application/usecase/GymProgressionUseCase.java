package com.monsterra.application.usecase;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.gym.Badge;
import com.monsterra.domain.model.gym.Gym;
import com.monsterra.domain.model.gym.GymLeader;
import com.monsterra.domain.model.gym.GymProgress;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.domain.model.world.BossDefinition;
import com.monsterra.domain.model.world.GymDefinition;
import com.monsterra.domain.model.world.MemberSpec;
import com.monsterra.domain.model.world.RegionDefinition;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Owns Gym, Boss, and Region progression rules.
 *
 * <p>This use case answers three questions independently of the UI:</p>
 * <ul>
 *     <li>Can the player challenge a Gym/Boss right now, and if not, why?</li>
 *     <li>What curated enemy team should the challenge use?</li>
 *     <li>What Badges, areas, regions, and story steps does a victory grant?</li>
 * </ul>
 *
 * <p>Completion is idempotent: re-applying a victory for an already cleared challenge never
 * grants the same Badge or unlock twice.</p>
 */
public final class GymProgressionUseCase {

    private final GameCatalog catalog;
    private final MonsterFactory monsterFactory;

    public GymProgressionUseCase(GameCatalog catalog, MonsterFactory monsterFactory) {
        this.catalog = Objects.requireNonNull(catalog, "GameCatalog cannot be null.");
        this.monsterFactory = Objects.requireNonNull(monsterFactory, "MonsterFactory cannot be null.");
    }

    public record GymStatus(
            GymDefinition gym,
            boolean eligible,
            String reason,
            GymProgress progress
    ) {
        public boolean defeated() {
            return progress.isDefeated();
        }

        public boolean badgeObtained() {
            return progress.isBadgeObtained();
        }
    }

    public record BossStatus(
            BossDefinition boss,
            boolean eligible,
            String reason,
            boolean defeated
    ) {
    }

    public record RegionStatus(
            RegionDefinition region,
            boolean unlocked,
            boolean completed,
            int gymsCleared,
            int gymCount,
            boolean bossDefeated
    ) {
    }

    public record ProgressionOutcome(
            String challengeId,
            String badgeId,
            String badgeName,
            String regionId,
            List<String> unlockedAreas,
            List<String> unlockedRegions,
            boolean gameCompleted,
            boolean newlyCompleted,
            String message
    ) {
    }

    public List<GymStatus> getGymStatuses(GameState state) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        return catalog.getAllGyms().stream()
                .map(gym -> evaluateGym(state, gym))
                .toList();
    }

    public GymStatus getGymStatus(GameState state, String gymId) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        GymDefinition gym = catalog.findGymById(gymId)
                .orElseThrow(() -> new GameException("Unknown Gym: " + gymId));
        return evaluateGym(state, gym);
    }

    public List<BossStatus> getBossStatuses(GameState state) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        return catalog.getAllBosses().stream()
                .map(boss -> evaluateBoss(state, boss))
                .toList();
    }

    public BossStatus getBossStatus(GameState state, String bossId) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        BossDefinition boss = catalog.findBossById(bossId)
                .orElseThrow(() -> new GameException("Unknown Boss: " + bossId));
        return evaluateBoss(state, boss);
    }

    public List<RegionStatus> getRegionStatuses(GameState state) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        WorldProgress progress = state.getWorldProgress();
        List<RegionStatus> statuses = new ArrayList<>();
        for (RegionDefinition region : catalog.getAllRegions()) {
            int cleared = (int) region.getGymIds().stream()
                    .filter(progress::isGymDefeated)
                    .count();
            boolean bossDefeated = progress.isBossDefeated(region.getBossId());
            statuses.add(new RegionStatus(
                    region,
                    progress.isRegionUnlocked(region.getId()),
                    cleared >= region.getGymIds().size() && bossDefeated,
                    cleared,
                    region.getGymIds().size(),
                    bossDefeated
            ));
        }
        return List.copyOf(statuses);
    }

    /**
     * Builds the concrete {@link Gym} domain object, including its runtime Leader team.
     */
    public Gym buildGym(GymDefinition definition) {
        Objects.requireNonNull(definition, "Gym definition cannot be null.");
        Team team = buildTeam(definition.getTeam());
        GymLeader leader = new GymLeader(
                definition.getLeaderId(),
                definition.getLeaderName(),
                definition.getLeaderTitle(),
                team,
                definition.getBadge()
        );
        return new Gym(
                definition.getId(),
                definition.getName(),
                leader,
                definition.getBadge(),
                definition.getRequiredLevel()
        );
    }

    public Trainer createGymEnemy(GymDefinition definition) {
        Gym gym = buildGym(definition);
        Team team = gym.getLeader().getTeam();
        return new Trainer(
                gym.getLeader().getId(),
                gym.getLeader().getName(),
                team,
                new ArrayList<>(team.getMembers()),
                new Inventory(),
                0,
                List.of()
        );
    }

    public Trainer createBossEnemy(BossDefinition definition) {
        Objects.requireNonNull(definition, "Boss definition cannot be null.");
        Team team = buildTeam(definition.getTeam());
        String suffix = definition.getId().startsWith("boss_")
                ? definition.getId().substring("boss_".length())
                : definition.getId();
        return new Trainer(
                "boss-" + suffix,
                definition.getName(),
                team,
                new ArrayList<>(team.getMembers()),
                new Inventory(),
                0,
                List.of()
        );
    }

    /**
     * Applies Gym victory consequences exactly once.
     */
    public ProgressionOutcome completeGym(GameState state, String gymId) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        GymDefinition gym = catalog.findGymById(gymId)
                .orElseThrow(() -> new GameException("Unknown Gym: " + gymId));
        WorldProgress world = state.getWorldProgress();
        if (world.isGymDefeated(gym.getId())) {
            return alreadyCompleted(gym.getId(), gym.getBadge().getId(), gym.getBadge().getName(), gym.getRegionId());
        }

        state.getTrainer().addBadge(gym.getBadge().getId());
        world.recordGymDefeated(gym.getId());
        List<String> unlockedAreas = unlockAreas(world, gym.getUnlockAreaIds());
        world.advanceStory();

        String message = "Nhận " + gym.getBadge().getName() + "!";
        if (!unlockedAreas.isEmpty()) {
            message += " Mở khóa: " + areaNames(unlockedAreas) + ".";
        }
        return new ProgressionOutcome(
                gym.getId(),
                gym.getBadge().getId(),
                gym.getBadge().getName(),
                gym.getRegionId(),
                unlockedAreas,
                List.of(),
                world.isGameCompleted(),
                true,
                message
        );
    }

    /**
     * Applies Boss victory consequences exactly once, including region unlock and story completion.
     */
    public ProgressionOutcome completeBoss(GameState state, String bossId) {
        Objects.requireNonNull(state, "GameState cannot be null.");
        BossDefinition boss = catalog.findBossById(bossId)
                .orElseThrow(() -> new GameException("Unknown Boss: " + bossId));
        WorldProgress world = state.getWorldProgress();
        if (world.isBossDefeated(boss.getId())) {
            return alreadyCompleted(boss.getId(), null, boss.getName(), boss.getRegionId());
        }

        world.recordBossDefeated(boss.getId());
        List<String> unlockedAreas = unlockAreas(world, boss.getUnlockAreaIds());
        List<String> unlockedRegions = new ArrayList<>();
        for (String regionId : boss.getUnlockRegionIds()) {
            if (world.unlockRegion(regionId)) {
                unlockedRegions.add(regionId);
            }
        }
        for (int step = 0; step < boss.getStoryStepReward(); step++) {
            world.advanceStory();
        }
        if (boss.isFinalBoss()) {
            world.setGameCompleted(true);
        }

        StringBuilder message = new StringBuilder("Đánh bại ").append(boss.getName()).append('!');
        if (!unlockedAreas.isEmpty()) {
            message.append(" Mở khóa: ").append(areaNames(unlockedAreas)).append('.');
        }
        if (!unlockedRegions.isEmpty()) {
            message.append(" Mở khóa vùng: ").append(regionNames(unlockedRegions)).append('.');
        }
        if (boss.isFinalBoss()) {
            message.append(" Hoàn thành cốt truyện chính!");
        }
        return new ProgressionOutcome(
                boss.getId(),
                null,
                boss.getName(),
                boss.getRegionId(),
                unlockedAreas,
                List.copyOf(unlockedRegions),
                world.isGameCompleted(),
                true,
                message.toString()
        );
    }

    private GymStatus evaluateGym(GameState state, GymDefinition gym) {
        GymProgress progress = new GymProgress(gym.getId());
        progress.setDefeated(state.getWorldProgress().isGymDefeated(gym.getId()));
        progress.setBadgeObtained(state.getTrainer().hasBadge(gym.getBadge().getId()));
        String reason = gymBlockReason(state, gym);
        return new GymStatus(gym, reason == null, reason, progress);
    }

    private BossStatus evaluateBoss(GameState state, BossDefinition boss) {
        String reason = bossBlockReason(state, boss);
        return new BossStatus(boss, reason == null, reason,
                state.getWorldProgress().isBossDefeated(boss.getId()));
    }

    private String gymBlockReason(GameState state, GymDefinition gym) {
        WorldProgress world = state.getWorldProgress();
        if (world.isGymDefeated(gym.getId())) {
            return "Gym '" + gym.getName() + "' đã được chinh phục.";
        }
        if (!world.isRegionUnlocked(gym.getRegionId())) {
            return "Vùng chứa Gym này chưa được mở khóa.";
        }
        if (!world.isAreaUnlocked(gym.getAreaId())) {
            return "Khu vực của Gym này chưa được mở khóa.";
        }
        int highestLevel = highestOwnedLevel(state.getTrainer());
        if (highestLevel < gym.getRequiredLevel()) {
            return "Cần một quái thú đạt Lv." + gym.getRequiredLevel()
                    + " (cao nhất hiện tại: Lv." + highestLevel + ").";
        }
        for (String badgeId : gym.getRequiredBadges()) {
            if (!state.getTrainer().hasBadge(badgeId)) {
                return "Cần " + badgeName(badgeId) + " trước khi thử thách Gym này.";
            }
        }
        return null;
    }

    private String bossBlockReason(GameState state, BossDefinition boss) {
        WorldProgress world = state.getWorldProgress();
        if (world.isBossDefeated(boss.getId())) {
            return "Boss '" + boss.getName() + "' đã bị đánh bại.";
        }
        if (!world.isRegionUnlocked(boss.getRegionId())) {
            return "Vùng chứa Boss này chưa được mở khóa.";
        }
        if (!world.isAreaUnlocked(boss.getAreaId())) {
            return "Khu vực của Boss này chưa được mở khóa.";
        }
        Optional<RegionDefinition> region = catalog.findRegionById(boss.getRegionId());
        if (region.isPresent()) {
            for (String gymId : region.get().getGymIds()) {
                if (!world.isGymDefeated(gymId)) {
                    return "Hãy chinh phục toàn bộ Gym của " + region.get().getName() + " trước.";
                }
            }
        }
        for (String badgeId : boss.getRequiredBadges()) {
            if (!state.getTrainer().hasBadge(badgeId)) {
                return "Cần " + badgeName(badgeId) + " trước khi thử thách Boss này.";
            }
        }
        return null;
    }

    private Team buildTeam(List<MemberSpec> members) {
        Team team = new Team();
        for (MemberSpec member : members) {
            Species species = catalog.getSpeciesRegistry().findById(member.speciesId())
                    .orElseThrow(() -> new GameException("Unknown challenge species: " + member.speciesId()));
            team.addMonster(monsterFactory.createMonster(species, member.level()));
        }
        return team;
    }

    private static int highestOwnedLevel(Trainer trainer) {
        int highest = trainer.getTeam().getMembers().stream()
                .mapToInt(Monster::getLevel)
                .max()
                .orElse(0);
        if (highest == 0) {
            highest = trainer.getCollection().stream()
                    .mapToInt(Monster::getLevel)
                    .max()
                    .orElse(0);
        }
        return highest;
    }

    private List<String> unlockAreas(WorldProgress world, List<String> areaIds) {
        List<String> unlocked = new ArrayList<>();
        for (String areaId : areaIds) {
            if (world.unlockArea(areaId)) {
                unlocked.add(areaId);
            }
        }
        return List.copyOf(unlocked);
    }

    private String areaNames(List<String> areaIds) {
        return areaIds.stream()
                .map(id -> catalog.findAreaById(id).map(AreaDefinition::getName).orElse(id))
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private String regionNames(List<String> regionIds) {
        return regionIds.stream()
                .map(id -> catalog.findRegionById(id).map(RegionDefinition::getName).orElse(id))
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private String badgeName(String badgeId) {
        return catalog.getAllGyms().stream()
                .map(GymDefinition::getBadge)
                .filter(badge -> badge.getId().equals(badgeId))
                .map(Badge::getName)
                .findFirst()
                .orElse(badgeId);
    }

    private static ProgressionOutcome alreadyCompleted(
            String challengeId,
            String badgeId,
            String badgeName,
            String regionId
    ) {
        return new ProgressionOutcome(
                challengeId,
                badgeId,
                badgeName,
                regionId,
                List.of(),
                List.of(),
                false,
                false,
                "Thử thách này đã được hoàn thành trước đó."
        );
    }
}
