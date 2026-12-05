package com.monsterra.domain.model.world;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Static definition of an explorable world area and its wild encounter table.
 */
public class AreaDefinition {

    public record EncounterEntry(String speciesId, int weight) {
        public EncounterEntry {
            if (speciesId == null || speciesId.isBlank()) {
                throw new IllegalArgumentException("Encounter speciesId cannot be null or blank.");
            }
            if (weight <= 0) {
                throw new IllegalArgumentException("Encounter weight must be positive.");
            }
        }
    }

    private final String id;
    private final String name;
    private final String description;
    private final double encounterRate;
    private final boolean safeZone;
    private final int minLevel;
    private final int maxLevel;
    private final boolean unlockedByDefault;
    private final List<EncounterEntry> encounters;

    public AreaDefinition(
            String id,
            String name,
            String description,
            double encounterRate,
            boolean safeZone,
            int minLevel,
            int maxLevel,
            boolean unlockedByDefault,
            List<EncounterEntry> encounters
    ) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Area ID cannot be null or blank.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Area name cannot be null or blank.");
        }
        this.id = id;
        this.name = name;
        this.description = description != null ? description : "";
        this.encounterRate = Math.clamp(encounterRate, 0.0, 1.0);
        this.safeZone = safeZone;
        this.minLevel = Math.max(1, minLevel);
        this.maxLevel = Math.max(this.minLevel, maxLevel);
        this.unlockedByDefault = unlockedByDefault;
        this.encounters = encounters != null ? List.copyOf(encounters) : Collections.emptyList();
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

    public double getEncounterRate() {
        return encounterRate;
    }

    public boolean isSafeZone() {
        return safeZone;
    }

    public int getMinLevel() {
        return minLevel;
    }

    public int getMaxLevel() {
        return maxLevel;
    }

    public boolean isUnlockedByDefault() {
        return unlockedByDefault;
    }

    public List<EncounterEntry> getEncounters() {
        return encounters;
    }

    public boolean supportsWildEncounters() {
        return !safeZone && encounterRate > 0.0 && !encounters.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AreaDefinition that = (AreaDefinition) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name + " (" + id + ")";
    }
}
