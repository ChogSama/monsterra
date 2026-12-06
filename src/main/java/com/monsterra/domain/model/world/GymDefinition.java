package com.monsterra.domain.model.world;

import com.monsterra.domain.model.gym.Badge;

import java.util.List;
import java.util.Objects;

/**
 * Static definition of a Gym challenge: where it is, who leads it, and what it rewards.
 *
 * <p>Access is gated by the player's region progress, required level, and previously earned
 * Badges. Winning the challenge grants the configured {@link Badge} and unlocks any listed
 * areas.</p>
 */
public final class GymDefinition {

    private final String id;
    private final String name;
    private final String regionId;
    private final String areaId;
    private final int requiredLevel;
    private final List<String> requiredBadges;
    private final String leaderId;
    private final String leaderName;
    private final String leaderTitle;
    private final List<MemberSpec> team;
    private final Badge badge;
    private final List<String> unlockAreaIds;

    public GymDefinition(
            String id,
            String name,
            String regionId,
            String areaId,
            int requiredLevel,
            List<String> requiredBadges,
            String leaderId,
            String leaderName,
            String leaderTitle,
            List<MemberSpec> team,
            Badge badge,
            List<String> unlockAreaIds
    ) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Gym ID cannot be null or blank.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Gym name cannot be null or blank.");
        }
        if (regionId == null || regionId.isBlank()) {
            throw new IllegalArgumentException("Gym regionId cannot be null or blank.");
        }
        if (areaId == null || areaId.isBlank()) {
            throw new IllegalArgumentException("Gym areaId cannot be null or blank.");
        }
        if (leaderId == null || leaderId.isBlank() || leaderName == null || leaderName.isBlank()) {
            throw new IllegalArgumentException("Gym must define a leader ID and name.");
        }
        if (team == null || team.isEmpty()) {
            throw new IllegalArgumentException("Gym Leader must have at least one Monster in their team.");
        }
        if (badge == null) {
            throw new IllegalArgumentException("Gym must define a Badge reward.");
        }
        this.id = id;
        this.name = name;
        this.regionId = regionId;
        this.areaId = areaId;
        this.requiredLevel = Math.max(1, requiredLevel);
        this.requiredBadges = requiredBadges != null ? List.copyOf(requiredBadges) : List.of();
        this.leaderId = leaderId;
        this.leaderName = leaderName;
        this.leaderTitle = leaderTitle != null ? leaderTitle : "";
        this.team = List.copyOf(team);
        this.badge = badge;
        this.unlockAreaIds = unlockAreaIds != null ? List.copyOf(unlockAreaIds) : List.of();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getRegionId() {
        return regionId;
    }

    public String getAreaId() {
        return areaId;
    }

    public int getRequiredLevel() {
        return requiredLevel;
    }

    public List<String> getRequiredBadges() {
        return requiredBadges;
    }

    public String getLeaderId() {
        return leaderId;
    }

    public String getLeaderName() {
        return leaderName;
    }

    public String getLeaderTitle() {
        return leaderTitle;
    }

    public List<MemberSpec> getTeam() {
        return team;
    }

    public Badge getBadge() {
        return badge;
    }

    public List<String> getUnlockAreaIds() {
        return unlockAreaIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GymDefinition that = (GymDefinition) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "GymDefinition{" +
                "id='" + id + '\'' +
                ", leader='" + leaderName + '\'' +
                ", badge='" + badge.getId() + '\'' +
                '}';
    }
}
