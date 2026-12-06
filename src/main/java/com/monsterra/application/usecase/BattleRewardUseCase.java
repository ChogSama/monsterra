package com.monsterra.application.usecase;

import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.mechanic.reward.BattleRewardRules;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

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
 * <p>The Battle Engine owns combat resolution; this use case coordinates the rules that follow a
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
public class BattleRewardUseCase {

    private final ProgressionUseCase progressionUseCase;
    private final Set<String> processedBattleIds = new HashSet<>();

    public BattleRewardUseCase(ProgressionUseCase progressionUseCase) {
        this.progressionUseCase = Objects.requireNonNull(progressionUseCase, "Progression use case cannot be null.");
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
        int totalExperience = calculateTotalExperience(battle, result);
        int money = BattleRewardRules.calculateMoney(battle.getType(), resolveEnemyLevel(battle));

        Map<String, List<LevelUpResult>> levelUps = new LinkedHashMap<>();
        int awardedExperience = 0;
        if (!recipients.isEmpty() && totalExperience > 0) {
            int share = totalExperience / recipients.size();
            int remainder = totalExperience % recipients.size();
            for (int index = 0; index < recipients.size(); index++) {
                Monster monster = recipients.get(index);
                int monsterExperience = share + (index == 0 ? remainder : 0);
                awardedExperience += monsterExperience;

                List<LevelUpResult> appliedLevelUps = progressionUseCase.awardExperience(monster, monsterExperience);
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

    private static int calculateTotalExperience(Battle battle, BattleResult result) {
        if (battle.getEnemyTrainer() != null) {
            Set<String> defeatedIds = new LinkedHashSet<>();
            for (BattleEvent event : result.getEvents()) {
                if (BattleEvent.TYPE_MONSTER_DEFEATED.equals(event.getEventType())
                        && event.getTargetMonsterId() != null) {
                    defeatedIds.add(event.getTargetMonsterId());
                }
            }
            int summedExp = 0;
            for (Monster enemy : battle.getEnemyTrainer().getTeam().getMembers()) {
                if (enemy.isFainted() || defeatedIds.contains(enemy.getId())) {
                    summedExp += BattleRewardRules.calculateExperience(battle.getType(), enemy.getLevel());
                }
            }
            if (summedExp > 0) {
                return summedExp;
            }
        }
        return BattleRewardRules.calculateExperience(battle.getType(), resolveEnemyLevel(battle));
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
