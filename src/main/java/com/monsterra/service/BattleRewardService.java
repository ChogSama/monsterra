package com.monsterra.service;

import com.monsterra.model.battle.Battle;
import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.battle.BattleOutcome;
import com.monsterra.model.battle.BattleResult;
import com.monsterra.model.battle.BattleType;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.player.Team;
import com.monsterra.model.player.Trainer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Applies post-battle rewards (EXP, money, level ups) to the player.
 *
 * <p>The Battle Engine owns combat resolution; this service owns the business rules that follow a
 * victory. Processing is idempotent per Battle identifier so a retried completion request cannot
 * grant the same reward twice.</p>
 *
 * <p>Baseline reward rules:</p>
 * <ul>
 *     <li>Only a finished {@link BattleOutcome#PLAYER_WIN} grants victory rewards.</li>
 *     <li>Only Monsters that participated in the Battle receive an EXP share.</li>
 *     <li>EXP is split evenly; the integer remainder goes to the first participant.</li>
 *     <li>Money is granted for Trainer, Gym, and Boss battles, but not Wild battles.</li>
 * </ul>
 */
public class BattleRewardService {

    /** Base EXP granted per level of the defeated enemy before the Battle type multiplier. */
    public static final int BASE_EXP_PER_ENEMY_LEVEL = 10;

    /** Base money granted per level of the defeated enemy before the Battle type multiplier. */
    public static final int BASE_MONEY_PER_ENEMY_LEVEL = 20;

    private final ProgressionService progressionService;
    private final Set<String> processedBattleIds = new HashSet<>();

    public BattleRewardService(ProgressionService progressionService) {
        this.progressionService = Objects.requireNonNull(progressionService, "Progression service cannot be null.");
    }

    /**
     * Grants victory rewards exactly once for the given Battle.
     *
     * @param battle the completed Battle
     * @param result the terminal Battle result
     * @return a description of what was granted
     */
    public synchronized RewardResult processBattleRewards(Battle battle, BattleResult result) {
        Objects.requireNonNull(battle, "Battle cannot be null.");
        Objects.requireNonNull(result, "Battle result cannot be null.");

        String battleId = battle.getId();
        if (processedBattleIds.contains(battleId)) {
            return RewardResult.alreadyProcessed(battleId);
        }
        if (result.getOutcome() != BattleOutcome.PLAYER_WIN || !result.isFinished()) {
            return RewardResult.notRewarded(battleId, "No victory rewards are granted for outcome "
                    + result.getOutcome() + ".");
        }

        Trainer trainer = battle.getPlayerTrainer();
        List<Monster> recipients = findParticipants(battle, result);
        int enemyLevel = resolveEnemyLevel(battle);
        int totalExperience = calculateExperience(battle.getType(), enemyLevel);
        int money = calculateMoney(battle.getType(), enemyLevel);

        Map<String, List<LevelUpResult>> levelUps = new LinkedHashMap<>();
        int awardedExperience = 0;
        if (!recipients.isEmpty() && totalExperience > 0) {
            int share = totalExperience / recipients.size();
            int remainder = totalExperience % recipients.size();
            for (int index = 0; index < recipients.size(); index++) {
                Monster monster = recipients.get(index);
                int monsterExperience = share + (index == 0 ? remainder : 0);
                awardedExperience += monsterExperience;

                progressionService.grantExperience(monster, monsterExperience);
                List<LevelUpResult> appliedLevelUps = progressionService.processLevelUp(monster);
                if (!appliedLevelUps.isEmpty()) {
                    levelUps.put(monster.getId(), appliedLevelUps);
                }
            }
        }

        if (money > 0) {
            trainer.addMoney(money);
        }

        processedBattleIds.add(battleId);

        String message;
        if (recipients.isEmpty()) {
            message = "Victory rewards processed, but no participating Monster was eligible for EXP.";
        } else {
            message = "Victory rewards granted to " + recipients.size() + " Monster(s).";
        }

        return new RewardResult(
                battleId,
                true,
                false,
                awardedExperience,
                money,
                recipients,
                levelUps,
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

    /**
     * Calculates the total EXP reward for a victory.
     *
     * @param type the Battle type
     * @param enemyLevel the highest defeated enemy level
     * @return the EXP reward
     */
    public static int calculateExperience(BattleType type, int enemyLevel) {
        if (type == null || enemyLevel <= 0) {
            return 0;
        }
        double multiplier = switch (type) {
            case WILD -> 1.0;
            case TRAINER -> 1.5;
            case GYM -> 2.0;
            case BOSS -> 3.0;
        };
        return (int) Math.floor(enemyLevel * BASE_EXP_PER_ENEMY_LEVEL * multiplier);
    }

    /**
     * Calculates the money reward for a victory.
     *
     * @param type the Battle type
     * @param enemyLevel the highest defeated enemy level
     * @return the money reward
     */
    public static int calculateMoney(BattleType type, int enemyLevel) {
        if (type == null || enemyLevel <= 0) {
            return 0;
        }
        double multiplier = switch (type) {
            case WILD -> 0.0;
            case TRAINER -> 1.0;
            case GYM -> 2.5;
            case BOSS -> 5.0;
        };
        return (int) Math.floor(enemyLevel * BASE_MONEY_PER_ENEMY_LEVEL * multiplier);
    }

    private static List<Monster> findParticipants(Battle battle, BattleResult result) {
        Team team = battle.getPlayerTrainer().getTeam();
        Set<String> participantIds = new LinkedHashSet<>();

        Monster activeMonster = battle.getPlayerActiveMonster();
        if (activeMonster != null) {
            participantIds.add(activeMonster.getId());
        }
        for (BattleEvent event : result.getEvents()) {
            addIfTeamMember(team, event.getSourceMonsterId(), participantIds);
            addIfTeamMember(team, event.getTargetMonsterId(), participantIds);
        }

        if (participantIds.isEmpty()) {
            return team.getAliveMonsters();
        }

        List<Monster> participants = new ArrayList<>();
        for (Monster monster : team.getMembers()) {
            if (participantIds.contains(monster.getId())) {
                participants.add(monster);
            }
        }
        return participants;
    }

    private static void addIfTeamMember(Team team, String monsterId, Set<String> participantIds) {
        if (monsterId != null && team.containsMonsterId(monsterId)) {
            participantIds.add(monsterId);
        }
    }

    private static int resolveEnemyLevel(Battle battle) {
        if (battle.getEnemyTrainer() != null) {
            return battle.getEnemyTrainer().getTeam().getMembers().stream()
                    .mapToInt(Monster::getLevel)
                    .max()
                    .orElse(0);
        }
        return battle.getWildMonster() != null ? battle.getWildMonster().getLevel() : 0;
    }
}
