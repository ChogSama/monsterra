package com.monsterra.domain.model.world;

import java.util.List;
import java.util.Objects;

/**
 * Static definition of a world region: its Gyms, regional Boss, and explorable areas.
 *
 * <p>A region is the unit of story progression. Clearing every Gym in the region unlocks
 * its Boss; defeating that Boss unlocks the next region.</p>
 */
public final class RegionDefinition {

    private final String id;
    private final String name;
    private final String description;
    private final List<String> gymIds;
    private final String bossId;
    private final List<String> areaIds;
    private final boolean unlockedByDefault;

    public RegionDefinition(
            String id,
            String name,
            String description,
            List<String> gymIds,
            String bossId,
            List<String> areaIds,
            boolean unlockedByDefault
    ) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Region ID cannot be null or blank.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Region name cannot be null or blank.");
        }
        if (gymIds == null || gymIds.isEmpty()) {
            throw new IllegalArgumentException("Region must contain at least one Gym.");
        }
        if (bossId == null || bossId.isBlank()) {
            throw new IllegalArgumentException("Region must reference a Boss.");
        }
        this.id = id;
        this.name = name;
        this.description = description != null ? description : "";
        this.gymIds = List.copyOf(gymIds);
        this.bossId = bossId;
        this.areaIds = areaIds != null ? List.copyOf(areaIds) : List.of();
        this.unlockedByDefault = unlockedByDefault;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getGymIds() {
        return gymIds;
    }

    public String getBossId() {
        return bossId;
    }

    public List<String> getAreaIds() {
        return areaIds;
    }

    public boolean isUnlockedByDefault() {
        return unlockedByDefault;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RegionDefinition that = (RegionDefinition) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "RegionDefinition{" +
                "id='" + id + '\'' +
                ", gyms=" + gymIds.size() +
                ", bossId='" + bossId + '\'' +
                '}';
    }
}
