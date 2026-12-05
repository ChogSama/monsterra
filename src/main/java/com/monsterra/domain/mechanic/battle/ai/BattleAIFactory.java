package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleType;

import java.util.Objects;
import java.util.Random;

/**
 * Factory for constructing {@link BattleAI} instances matching MONSTERRA's encounter tiers:
 * Wild Monster (Quái), NPC Trainer (NPC), and Gym Leader / Boss (Gym).
 */
public final class BattleAIFactory {

    private BattleAIFactory() {
    }

    /**
     * Returns an adaptive AI that inspects {@link BattleSnapshot#getBattleType()} at decision time
     * to switch seamlessly between Wild (EASY), NPC (NORMAL), Gym (HARD), and Boss (BOSS) profiles.
     */
    public static AdaptiveBattleAI adaptive() {
        return new AdaptiveBattleAI();
    }

    /**
     * Creates an AI pinned to a specific {@link Difficulty}.
     */
    public static AdaptiveBattleAI forDifficulty(Difficulty difficulty) {
        return new AdaptiveBattleAI(Objects.requireNonNull(difficulty, "Difficulty cannot be null."));
    }

    /**
     * Creates a seeded AI pinned to a specific {@link Difficulty} for deterministic testing.
     */
    public static AdaptiveBattleAI forDifficulty(Difficulty difficulty, Random random) {
        return new AdaptiveBattleAI(
                Objects.requireNonNull(difficulty, "Difficulty cannot be null."),
                Objects.requireNonNull(random, "Random cannot be null.")
        );
    }

    /**
     * Creates an AI configured for the given {@link BattleType} tier:
     * <ul>
     *   <li>{@link BattleType#WILD} (Quái hoang dã) -&gt; {@link Difficulty#EASY}</li>
     *   <li>{@link BattleType#TRAINER} (NPC Trainer) -&gt; {@link Difficulty#NORMAL}</li>
     *   <li>{@link BattleType#GYM} (Gym Leader) -&gt; {@link Difficulty#HARD}</li>
     *   <li>{@link BattleType#BOSS} (Boss) -&gt; {@link Difficulty#BOSS}</li>
     * </ul>
     */
    public static AdaptiveBattleAI forBattleType(BattleType battleType) {
        return new AdaptiveBattleAI(AdaptiveBattleAI.mapBattleTypeToDifficulty(battleType));
    }

    /**
     * Creates an AI configured for the encounter type of {@code battle}.
     */
    public static AdaptiveBattleAI forBattle(Battle battle) {
        BattleType type = battle != null ? battle.getType() : BattleType.TRAINER;
        return forBattleType(type);
    }
}
