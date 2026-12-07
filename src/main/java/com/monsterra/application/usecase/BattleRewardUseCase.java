package com.monsterra.application.usecase;

import com.monsterra.domain.mechanic.reward.BattleRewardRules;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Trainer;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Applies post-battle rewards to the player's inventory and money.
 *
 * <p>The Battle Engine owns combat resolution; this use case coordinates the rules that follow a
 * victory. Processing is idempotent per Battle identifier so a retried completion request cannot
 * grant the same reward twice.</p>
 *
 * <p>EXP Yield and Gold are calculated per defeated enemy. EXP Yield is converted into EXP Candy;
 * it is not applied directly to owned Monsters.</p>
 */
public class BattleRewardUseCase {

    public static final String EXP_CANDY_ITEM_ID = "exp_candy";

    private final Random random;
    private final ProgressionUseCase progressionUseCase;
    private final Set<String> processedBattleIds = new HashSet<>();
    private final Set<String> processedPenaltyBattleIds = new HashSet<>();

    public BattleRewardUseCase(ProgressionUseCase progressionUseCase) {
        this(progressionUseCase, new Random());
    }

    public BattleRewardUseCase(ProgressionUseCase progressionUseCase, Random random) {
        this.progressionUseCase = Objects.requireNonNull(progressionUseCase, "Progression use case cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    public synchronized void applyOutcomePenalties(Battle battle, BattleResult result) {
        Objects.requireNonNull(battle, "Battle cannot be null.");
        Objects.requireNonNull(result, "Battle result cannot be null.");
        if (!result.isFinished() || !processedPenaltyBattleIds.add(battle.getId())) {
            return;
        }

        Trainer trainer = battle.getPlayerTrainer();
        double goldPenaltyRate = switch (result.getOutcome()) {
            case ESCAPED -> battle.getType() == BattleType.TRAINER ? 0.05 : 0.0;
            case PLAYER_LOSE -> switch (battle.getType()) {
                case TRAINER -> 0.10;
                case GYM -> 0.20;
                case BOSS -> 0.30;
                case WILD -> 0.0;
            };
            default -> 0.0;
        };
        if (goldPenaltyRate > 0.0) {
            int goldLoss = (int) Math.ceil(trainer.getMoney() * goldPenaltyRate);
            trainer.spendMoney(goldLoss);
        }

        if (result.getOutcome() == BattleOutcome.PLAYER_LOSE
                && (battle.getType() == BattleType.GYM || battle.getType() == BattleType.BOSS)) {
            double penaltyRate = battle.getType() == BattleType.GYM ? 0.1 : 0.2;
            for (Monster monster : trainer.getTeam().getMembers()) {
                int penaltyCandy = (int) Math.ceil(
                        penaltyRate * monster.getLevel() * monster.getSpecies().getTier().getMultiplier());
                // a lost gym/boss fight costs progress towards the next level, never the levels themselves
                progressionUseCase.deductExperience(monster, Math.min(penaltyCandy * 1_000, monster.getExperience()));
            }
        }
    }

    /**
     * Grants victory rewards exactly once for the given Battle.
     *
     * @param battle the completed Battle
     * @param result the terminal Battle result
     * @return a description of what was granted
     */
    public synchronized RewardResult processBattleRewards(Battle battle, BattleResult result) {
        return processBattleRewards(battle, result, false);
    }

    /**
     * Grants victory rewards exactly once, optionally enabling Wild Battle Type Stone drops.
     *
     * @param battle the completed Battle
     * @param result the terminal Battle result
     * @param typeStonesUnlocked whether Chapter 1 Type Stone rewards have been unlocked
     * @return a description of what was granted
     */
    public synchronized RewardResult processBattleRewards(
            Battle battle,
            BattleResult result,
            boolean typeStonesUnlocked
    ) {
        Objects.requireNonNull(battle, "Battle cannot be null.");
        Objects.requireNonNull(result, "Battle result cannot be null.");

        String battleId = battle.getId();
        if (processedBattleIds.contains(battleId)) {
            return RewardResult.alreadyProcessed(battleId);
        }
        boolean captured = result.getOutcome() == BattleOutcome.CAPTURED || result.getEvents().stream()
                .anyMatch(event -> BattleEvent.TYPE_MONSTER_CAPTURED.equals(event.getEventType()));
        if (captured || result.getOutcome() != BattleOutcome.PLAYER_WIN || !result.isFinished()) {
            return RewardResult.notRewarded(battleId, "No victory rewards are granted for outcome "
                    + result.getOutcome() + ".");
        }

        Trainer trainer = battle.getPlayerTrainer();
        List<Monster> defeatedEnemies = findDefeatedEnemies(battle, result);
        int experienceYield = defeatedEnemies.stream()
                .mapToInt(monster -> BattleRewardRules.calculateExperienceYield(
                        monster.getSpecies().getTier(), monster.getLevel()))
                .sum();
        int experienceCandies = BattleRewardRules.calculateExperienceCandies(experienceYield);
        int money = defeatedEnemies.stream()
                .mapToInt(monster -> BattleRewardRules.calculateMoney(
                        battle.getType(), monster.getSpecies().getTier(), monster.getLevel()))
                .sum();
        Map<Type, Integer> typeStones = battle.isWild() && typeStonesUnlocked
                ? calculateTypeStones(defeatedEnemies)
                : Map.of();

        if (experienceCandies > 0) {
            trainer.getInventory().addItem(EXP_CANDY_ITEM_ID, experienceCandies);
        }
        if (money > 0) {
            trainer.addMoney(money);
        }
        typeStones.forEach((type, quantity) -> trainer.getInventory().addItem(typeStoneItemId(type), quantity));

        processedBattleIds.add(battleId);

        String message = "Victory rewards granted: " + experienceCandies + " EXP Candy and " + money + " Gold.";
        if (!typeStones.isEmpty()) {
            message += " Type Stones: " + typeStones + ".";
        }

        return new RewardResult(
                battleId,
                true,
                false,
                experienceYield,
                experienceCandies,
                money,
                List.of(),
                Map.of(),
                typeStones,
                message);
    }

    /**
     * Checks whether rewards have already been applied for a Battle.
     *
     * @param battleId the Battle identifier
     * @return true when the Battle has already been rewarded
     */
    public synchronized boolean isBattleProcessed(String battleId) {
        return battleId != null && processedBattleIds.contains(battleId);
    }


    private static List<Monster> findDefeatedEnemies(Battle battle, BattleResult result) {
        Set<String> defeatedIds = new HashSet<>();
        if (result != null) {
            for (BattleEvent event : result.getEvents()) {
                if (BattleEvent.TYPE_MONSTER_DEFEATED.equals(event.getEventType())
                        && event.getTargetMonsterId() != null) {
                    defeatedIds.add(event.getTargetMonsterId());
                }
            }
        }
        if (battle.isWild()) {
            Monster wildMonster = battle.getWildMonster();
            return wildMonster != null && (wildMonster.isFainted() || defeatedIds.contains(wildMonster.getId()))
                    ? List.of(wildMonster)
                    : List.of();
        }
        if (battle.getEnemyTrainer() == null) {
            return List.of();
        }
        return battle.getEnemyBattleTeam().getMembers().stream()
                .filter(monster -> monster.isFainted() || defeatedIds.contains(monster.getId()))
                .toList();
    }

    private Map<Type, Integer> calculateTypeStones(List<Monster> defeatedEnemies) {
        Map<Type, Integer> rewards = new EnumMap<>(Type.class);
        for (Monster monster : defeatedEnemies) {
            Type primaryType = monster.getTypes().getFirst();
            int quantity = BattleRewardRules.calculateTypeStoneQuantity(monster.getSpecies().getTier(), random);
            rewards.merge(primaryType, quantity, Integer::sum);
        }
        return Map.copyOf(rewards);
    }

    private static String typeStoneItemId(Type type) {
        return type.name().toLowerCase(Locale.ROOT) + "_stone";
    }
}
