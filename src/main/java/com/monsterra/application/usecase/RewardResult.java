package com.monsterra.application.usecase;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.mechanic.progression.LevelUpResult;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Result of applying post-battle inventory and currency rewards.
 */
public class RewardResult {

    private final String battleId;
    private final boolean rewarded;
    private final boolean alreadyProcessed;
    private final int experienceAwarded;
    private final int experienceCandiesAwarded;
    private final int moneyAwarded;
    private final List<Monster> recipients;
    private final Map<String, List<LevelUpResult>> levelUpsByMonsterId;
    private final Map<Type, Integer> typeStonesAwarded;
    private final String message;

    public RewardResult(String battleId,
                        boolean rewarded,
                        boolean alreadyProcessed,
                        int experienceAwarded,
                        int moneyAwarded,
                        List<Monster> recipients,
                        Map<String, List<LevelUpResult>> levelUpsByMonsterId,
                        String message) {
        this(battleId, rewarded, alreadyProcessed, experienceAwarded, 0, moneyAwarded, recipients,
                levelUpsByMonsterId, Map.of(), message);
    }

    public RewardResult(String battleId,
                        boolean rewarded,
                        boolean alreadyProcessed,
                        int experienceAwarded,
                        int experienceCandiesAwarded,
                        int moneyAwarded,
                        List<Monster> recipients,
                        Map<String, List<LevelUpResult>> levelUpsByMonsterId,
                        Map<Type, Integer> typeStonesAwarded,
                        String message) {
        this.battleId = battleId;
        this.rewarded = rewarded;
        this.alreadyProcessed = alreadyProcessed;
        this.experienceAwarded = Math.max(0, experienceAwarded);
        this.experienceCandiesAwarded = Math.max(0, experienceCandiesAwarded);
        this.moneyAwarded = Math.max(0, moneyAwarded);
        this.recipients = recipients != null ? List.copyOf(recipients) : List.of();
        this.levelUpsByMonsterId = levelUpsByMonsterId != null ? Map.copyOf(levelUpsByMonsterId) : Map.of();
        this.typeStonesAwarded = typeStonesAwarded != null ? Map.copyOf(typeStonesAwarded) : Map.of();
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

    public int getExperienceYield() {
        return experienceAwarded;
    }

    public int getExperienceCandiesAwarded() {
        return experienceCandiesAwarded;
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

    public Map<Type, Integer> getTypeStonesAwarded() {
        return typeStonesAwarded;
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
                && experienceCandiesAwarded == that.experienceCandiesAwarded
                && moneyAwarded == that.moneyAwarded
                && Objects.equals(battleId, that.battleId)
                && Objects.equals(recipients, that.recipients)
                && Objects.equals(levelUpsByMonsterId, that.levelUpsByMonsterId)
                && Objects.equals(typeStonesAwarded, that.typeStonesAwarded)
                && Objects.equals(message, that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(battleId, rewarded, alreadyProcessed, experienceAwarded, experienceCandiesAwarded,
                moneyAwarded, recipients, levelUpsByMonsterId, typeStonesAwarded, message);
    }

    @Override
    public String toString() {
        return "RewardResult{" +
                "battleId='" + battleId + '\'' +
                ", rewarded=" + rewarded +
                ", alreadyProcessed=" + alreadyProcessed +
                ", exp=" + experienceAwarded +
                ", expCandies=" + experienceCandiesAwarded +
                ", money=" + moneyAwarded +
                ", recipients=" + recipients.size() +
                ", levelUps=" + levelUpsByMonsterId.size() +
                ", message='" + message + '\'' +
                '}';
    }
}
