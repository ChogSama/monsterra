package com.monsterra.application.usecase;

import com.monsterra.domain.mechanic.progression.AscensionResult;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.mechanic.progression.ProgressionService;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.monster.Tier;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.WorldProgress;

import java.util.List;
import java.util.Objects;

public final class ProgressionUseCase {
    public static final String UNIVERSAL_SHARD_ITEM_ID = "universal_shard";
    public static final String SPECIES_SHARD_ITEM_PREFIX = "species_shard_";

    private final ProgressionService progressionService;

    public ProgressionUseCase(ProgressionService progressionService) {
        this.progressionService = Objects.requireNonNull(progressionService, "Progression service cannot be null.");
    }

    public List<LevelUpResult> awardExperience(Monster monster, int experience) {
        progressionService.grantExperience(monster, experience);
        return progressionService.processLevelUp(monster);
    }

    public int deductExperience(Monster monster, int experience) {
        return progressionService.deductExperience(monster, experience);
    }

    public boolean equipSpeciesSkill(Monster monster, String skillId) {
        return monster != null && monster.equipSpeciesSkill(skillId);
    }

    public int expToNextLevel(int currentLevel) {
        return progressionService.expToNextLevel(currentLevel);
    }

    public int expToNextLevel(int currentLevel, Tier tier) {
        return progressionService.expToNextLevel(currentLevel, tier);
    }

    public int estimateLevelAfterExperience(Monster monster, int experience) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (experience < 0) {
            throw new IllegalArgumentException("Experience cannot be negative.");
        }

        int level = monster.getLevel();
        long remainingExperience = (long) monster.getExperience() + experience;
        while (level < monster.getLevelCap()) {
            int requiredExperience = progressionService.expToNextLevel(level, monster.getSpecies().getTier());
            if (remainingExperience < requiredExperience) {
                break;
            }
            remainingExperience -= requiredExperience;
            level++;
        }
        return level;
    }

    public int experienceCandiesToLevelCap(Monster monster, int experiencePerCandy) {
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (experiencePerCandy <= 0) {
            throw new IllegalArgumentException("Experience per candy must be positive.");
        }

        long experienceNeeded = 0;
        long remainingExperience = monster.getExperience();
        for (int level = monster.getLevel(); level < monster.getLevelCap(); level++) {
            int requiredExperience = progressionService.expToNextLevel(level, monster.getSpecies().getTier());
            if (remainingExperience >= requiredExperience) {
                remainingExperience -= requiredExperience;
            } else {
                experienceNeeded += requiredExperience - remainingExperience;
                remainingExperience = 0;
            }
        }
        return (int) ((experienceNeeded + experiencePerCandy - 1) / experiencePerCandy);
    }

    public com.monsterra.domain.model.monster.Stats statsForLevel(
            com.monsterra.domain.model.monster.Species species,
            int level
    ) {
        return progressionService.statsForLevel(species, level);
    }

    public boolean canAscend(Monster monster, Trainer trainer, WorldProgress worldProgress) {
        AscensionRequirement requirement = nextAscensionRequirement(monster);
        if (requirement == null || trainer == null || worldProgress == null
                || monster.getLevel() < requirement.requiredLevel()
                || worldProgress.getStoryStep() < requirement.requiredChapter()) {
            return false;
        }

        String stoneId = typeStoneItemId(monster.getTypes().getFirst());
        String speciesShardId = speciesShardItemId(monster);
        int availableShards = trainer.getInventory().getItemCount(speciesShardId)
                + trainer.getInventory().getItemCount(UNIVERSAL_SHARD_ITEM_ID);
        return trainer.getInventory().getItemCount(stoneId) >= requirement.typeStoneCount()
                && availableShards >= requirement.shardCount()
                && trainer.getMoney() >= requirement.goldCost();
    }

    public AscensionResult ascend(Monster monster, Trainer trainer, WorldProgress worldProgress) {
        if (monster == null || trainer == null || worldProgress == null) {
            return AscensionResult.failure("Monster, Trainer, and world progress are required for Ascension.");
        }

        AscensionRequirement requirement = nextAscensionRequirement(monster);
        if (requirement == null) {
            return AscensionResult.failure("The Monster is already at its final Ascension Phase.");
        }

        if (monster.getLevel() < requirement.requiredLevel()) {
            return AscensionResult.failure("Reach Level " + requirement.requiredLevel() + " before Ascension.");
        }
        if (worldProgress.getStoryStep() < requirement.requiredChapter()) {
            return AscensionResult.failure("Complete Chapter " + requirement.requiredChapter()
                    + " before Ascension.");
        }

        var inventory = trainer.getInventory();
        String stoneId = typeStoneItemId(monster.getTypes().getFirst());
        if (inventory.getItemCount(stoneId) < requirement.typeStoneCount()) {
            return AscensionResult.failure("Not enough " + monster.getTypes().getFirst() + " Type Stones.");
        }
        String speciesShardId = speciesShardItemId(monster);
        int speciesShards = inventory.getItemCount(speciesShardId);
        int universalShards = inventory.getItemCount(UNIVERSAL_SHARD_ITEM_ID);
        if (speciesShards + universalShards < requirement.shardCount()) {
            return AscensionResult.failure("Not enough Species Shards or Universal Shards.");
        }
        if (trainer.getMoney() < requirement.goldCost()) {
            return AscensionResult.failure("Not enough Gold for Ascension.");
        }

        inventory.removeItem(stoneId, requirement.typeStoneCount());
        int speciesShardsUsed = Math.min(speciesShards, requirement.shardCount());
        int universalShardsUsed = requirement.shardCount() - speciesShardsUsed;
        if (speciesShardsUsed > 0) {
            inventory.removeItem(speciesShardId, speciesShardsUsed);
        }
        if (universalShardsUsed > 0) {
            inventory.removeItem(UNIVERSAL_SHARD_ITEM_ID, universalShardsUsed);
        }
        trainer.spendMoney(requirement.goldCost());

        int previousPhase = monster.getAscensionPhase();
        progressionService.applyAscension(monster);
        return AscensionResult.success(monster, previousPhase, monster.getAscensionPhase());
    }

    public AscensionRequirement nextAscensionRequirement(Monster monster) {
        if (monster == null || monster.getAscensionPhase() >= 4) {
            return null;
        }
        return switch (monster.getAscensionPhase()) {
            case 0 -> new AscensionRequirement(20, 1, 5, 0, 1_000);
            case 1 -> new AscensionRequirement(40, 2, 15, 5, 5_000);
            case 2 -> new AscensionRequirement(60, 3, 30, 15, 15_000);
            case 3 -> new AscensionRequirement(80, 4, 50, 25, 30_000);
            default -> null;
        };
    }

    private static String typeStoneItemId(Type type) {
        return type.name().toLowerCase(java.util.Locale.ROOT) + "_stone";
    }

    private static String speciesShardItemId(Monster monster) {
        return SPECIES_SHARD_ITEM_PREFIX + monster.getSpecies().getId();
    }

    public record AscensionRequirement(
            int requiredLevel,
            int requiredChapter,
            int typeStoneCount,
            int shardCount,
            int goldCost
    ) {
    }
}