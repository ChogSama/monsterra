package com.monsterra.application.usecase;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.mechanic.progression.LevelUpResult;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Result of applying post-battle rewards to a Trainer and their Monsters.
 */
public class RewardResult {

    private final String battleId;
    private final boolean rewarded;
    private final boolean alreadyProcessed;
    private final int experienceAwarded;
    private final int moneyAwarded;
    private final List<Monster> recipients;
    private final Map<String, List<LevelUpResult>> levelUpsByMonsterId;
    private final String message;

    public RewardResult(String battleId,
                        boolean rewarded,
                        boolean alreadyProcessed,
                        int experienceAwarded,
                        int moneyAwarded,
                        List<Monster> recipients,
                        Map<String, List<LevelUpResult>> levelUpsByMonsterId,
                        String message) {
        this.battleId = battleId;
        this.rewarded = rewarded;
        this.alreadyProcessed = alreadyProcessed;
        this.experienceAwarded = Math.max(0, experienceAwarded);
        this.moneyAwarded = Math.max(0, moneyAwarded);
        this.recipients = recipients != null ? List.copyOf(recipients) : List.of();
        this.levelUpsByMonsterId = levelUpsByMonsterId != null ? Map.copyOf(levelUpsByMonsterId) : Map.of();
        this.message = message != null ? message : "";
    }

    public static RewardResult notRewarded(String battleId, String message) {
        return new RewardResult(battleId, false, false, 0, 0, List.of(), Map.of(), message);
    }

    public static RewardResult alreadyProcessed(String battleId) {
        return new RewardResult(
                battleId,
                false,
                true,
                0,
                0,
                List.of(),
                Map.of(),
                "Rewards for battle " + battleId + " have already been processed.");
    }

    public String getBattleId() {
        return battleId;
    }

    public boolean isRewarded() {
        return rewarded;
    }

    public boolean isAlreadyProcessed() {
        return alreadyProcessed;
    }

    public int getExperienceAwarded() {
        return experienceAwarded;
    }

    public int getMoneyAwarded() {
        return moneyAwarded;
    }

    public List<Monster> getRecipients() {
        return recipients;
    }

    public Map<String, List<LevelUpResult>> getLevelUpsByMonsterId() {
        return levelUpsByMonsterId;
    }

    /**
     * @param monsterId the Monster identifier
     * @return the level ups applied to that Monster, or an empty list
     */
    public List<LevelUpResult> getLevelUps(String monsterId) {
        return levelUpsByMonsterId.getOrDefault(monsterId, List.of());
    }

    public String getMessage() {
        return message;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RewardResult that = (RewardResult) o;
        return rewarded == that.rewarded
                && alreadyProcessed == that.alreadyProcessed
                && experienceAwarded == that.experienceAwarded
                && moneyAwarded == that.moneyAwarded
                && Objects.equals(battleId, that.battleId)
                && Objects.equals(recipients, that.recipients)
                && Objects.equals(levelUpsByMonsterId, that.levelUpsByMonsterId)
                && Objects.equals(message, that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(battleId, rewarded, alreadyProcessed, experienceAwarded, moneyAwarded,
                recipients, levelUpsByMonsterId, message);
    }

    @Override
    public String toString() {
        return "RewardResult{" +
                "battleId='" + battleId + '\'' +
                ", rewarded=" + rewarded +
                ", alreadyProcessed=" + alreadyProcessed +
                ", exp=" + experienceAwarded +
                ", money=" + moneyAwarded +
                ", recipients=" + recipients.size() +
                ", levelUps=" + levelUpsByMonsterId.size() +
                ", message='" + message + '\'' +
                '}';
    }
}
