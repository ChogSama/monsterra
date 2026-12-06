package com.monsterra.domain.state;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Tracks player exploration progress across regions, areas, Gyms, and major boss milestones.
 */
public class WorldProgress {
    private String currentAreaId;
    private final Set<String> unlockedAreas;
    private final Set<String> defeatedGyms;
    private final Set<String> defeatedBosses;
    private final Set<String> unlockedRegions;
    private int storyStep;
    private boolean gameCompleted;

    public WorldProgress(String initialAreaId) {
        this(initialAreaId, null, null, null, null, 0, false);
    }

    public WorldProgress(String currentAreaId, Set<String> unlockedAreas, Set<String> defeatedBosses, int storyStep) {
        this(currentAreaId, unlockedAreas, defeatedBosses, null, null, storyStep, false);
    }

    public WorldProgress(
            String currentAreaId,
            Set<String> unlockedAreas,
            Set<String> defeatedBosses,
            Set<String> defeatedGyms,
            Set<String> unlockedRegions,
            int storyStep,
            boolean gameCompleted
    ) {
        this.currentAreaId = currentAreaId != null ? currentAreaId : "area_starter";
        this.unlockedAreas = unlockedAreas != null ? new HashSet<>(unlockedAreas) : new HashSet<>();
        this.unlockedAreas.add(this.currentAreaId);
        this.defeatedGyms = defeatedGyms != null ? new HashSet<>(defeatedGyms) : new HashSet<>();
        this.defeatedBosses = defeatedBosses != null ? new HashSet<>(defeatedBosses) : new HashSet<>();
        this.unlockedRegions = unlockedRegions != null ? new HashSet<>(unlockedRegions) : new HashSet<>();
        this.storyStep = Math.max(0, storyStep);
        this.gameCompleted = gameCompleted;
    }

    public String getCurrentAreaId() {
        return currentAreaId;
    }

    public void setCurrentAreaId(String currentAreaId) {
        if (currentAreaId != null && !currentAreaId.isBlank()) {
            this.currentAreaId = currentAreaId;
            this.unlockedAreas.add(currentAreaId);
        }
    }

    public Set<String> getUnlockedAreas() {
        return Collections.unmodifiableSet(unlockedAreas);
    }

    public boolean unlockArea(String areaId) {
        if (areaId != null && !areaId.isBlank()) {
            return unlockedAreas.add(areaId);
        }
        return false;
    }

    public boolean isAreaUnlocked(String areaId) {
        return areaId != null && unlockedAreas.contains(areaId);
    }

    public Set<String> getDefeatedGyms() {
        return Collections.unmodifiableSet(defeatedGyms);
    }

    public boolean recordGymDefeated(String gymId) {
        if (gymId != null && !gymId.isBlank()) {
            return defeatedGyms.add(gymId);
        }
        return false;
    }

    public boolean isGymDefeated(String gymId) {
        return gymId != null && defeatedGyms.contains(gymId);
    }

    public Set<String> getDefeatedBosses() {
        return Collections.unmodifiableSet(defeatedBosses);
    }

    public boolean recordBossDefeated(String bossId) {
        if (bossId != null && !bossId.isBlank()) {
            return defeatedBosses.add(bossId);
        }
        return false;
    }

    public boolean isBossDefeated(String bossId) {
        return bossId != null && defeatedBosses.contains(bossId);
    }

    public Set<String> getUnlockedRegions() {
        return Collections.unmodifiableSet(unlockedRegions);
    }

    public boolean unlockRegion(String regionId) {
        if (regionId != null && !regionId.isBlank()) {
            return unlockedRegions.add(regionId);
        }
        return false;
    }

    public boolean isRegionUnlocked(String regionId) {
        return regionId != null && unlockedRegions.contains(regionId);
    }

    public int getStoryStep() {
        return storyStep;
    }

    public void advanceStory() {
        this.storyStep++;
    }

    public void setStoryStep(int storyStep) {
        this.storyStep = Math.max(0, storyStep);
    }

    public boolean isGameCompleted() {
        return gameCompleted;
    }

    public void setGameCompleted(boolean gameCompleted) {
        this.gameCompleted = gameCompleted;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WorldProgress that = (WorldProgress) o;
        return storyStep == that.storyStep &&
                gameCompleted == that.gameCompleted &&
                Objects.equals(currentAreaId, that.currentAreaId) &&
                Objects.equals(unlockedAreas, that.unlockedAreas) &&
                Objects.equals(defeatedGyms, that.defeatedGyms) &&
                Objects.equals(defeatedBosses, that.defeatedBosses) &&
                Objects.equals(unlockedRegions, that.unlockedRegions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(currentAreaId, unlockedAreas, defeatedGyms, defeatedBosses,
                unlockedRegions, storyStep, gameCompleted);
    }

    @Override
    public String toString() {
        return "WorldProgress{" +
                "currentAreaId='" + currentAreaId + '\'' +
                ", unlockedAreas=" + unlockedAreas.size() +
                ", defeatedGyms=" + defeatedGyms.size() +
                ", defeatedBosses=" + defeatedBosses.size() +
                ", unlockedRegions=" + unlockedRegions.size() +
                ", storyStep=" + storyStep +
                ", gameCompleted=" + gameCompleted +
                '}';
    }
}
