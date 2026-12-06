package com.monsterra.domain.model.world;

import java.util.List;
import java.util.Objects;

/**
 * Static definition of a regional or final Boss encounter.
 *
 * <p>Boss access is gated by Badges, which in turn require clearing the region's Gyms.
 * A Boss victory unlocks the listed areas and regions; the final Boss also marks the main
 * story as complete.</p>
 */
public final class BossDefinition {

    private final String id;
    private final String name;
    private final String title;
    private final String regionId;
    private final String areaId;
    private final List<String> requiredBadges;
    private final List<MemberSpec> team;
    private final List<String> unlockAreaIds;
    private final List<String> unlockRegionIds;
    private final int storyStepReward;
    private final boolean finalBoss;

    public BossDefinition(
            String id,
            String name,
            String title,
            String regionId,
            String areaId,
            List<String> requiredBadges,
            List<MemberSpec> team,
            List<String> unlockAreaIds,
            List<String> unlockRegionIds,
            int storyStepReward,
            boolean finalBoss
    ) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Boss ID cannot be null or blank.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Boss name cannot be null or blank.");
        }
        if (regionId == null || regionId.isBlank()) {
            throw new IllegalArgumentException("Boss regionId cannot be null or blank.");
        }
        if (areaId == null || areaId.isBlank()) {
            throw new IllegalArgumentException("Boss areaId cannot be null or blank.");
        }
        if (team == null || team.isEmpty()) {
            throw new IllegalArgumentException("Boss must have at least one Monster in their team.");
        }
        this.id = id;
        this.name = name;
        this.title = title != null ? title : "";
        this.regionId = regionId;
        this.areaId = areaId;
        this.requiredBadges = requiredBadges != null ? List.copyOf(requiredBadges) : List.of();
        this.team = List.copyOf(team);
        this.unlockAreaIds = unlockAreaIds != null ? List.copyOf(unlockAreaIds) : List.of();
        this.unlockRegionIds = unlockRegionIds != null ? List.copyOf(unlockRegionIds) : List.of();
        this.storyStepReward = Math.max(0, storyStepReward);
        this.finalBoss = finalBoss;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getTitle() {
        return title;
    }

    public String getRegionId() {
        return regionId;
    }

    public String getAreaId() {
        return areaId;
    }

    public List<String> getRequiredBadges() {
        return requiredBadges;
    }

    public List<MemberSpec> getTeam() {
        return team;
    }

    public List<String> getUnlockAreaIds() {
        return unlockAreaIds;
    }

    public List<String> getUnlockRegionIds() {
        return unlockRegionIds;
    }

    public int getStoryStepReward() {
        return storyStepReward;
    }

    public boolean isFinalBoss() {
        return finalBoss;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BossDefinition that = (BossDefinition) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "BossDefinition{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", finalBoss=" + finalBoss +
                '}';
    }
}
