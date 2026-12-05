package com.monsterra.domain.mechanic.battle.ai;

/**
 * Evaluates and scores legal {@link com.monsterra.domain.model.battle.BattleAction} candidates
 * against the observable {@link BattleSnapshot}, recognized {@link PlayerPattern},
 * and {@link AIStrategyProfile} without mutating combat state.
 */
public interface ActionEvaluator {

    /**
     * Scores all legal actions in the provided snapshot.
     *
     * @param snapshot read-only battle observation
     * @param pattern recognized player pattern (may be neutral/empty if history is insufficient)
     * @param profile active AI difficulty/tier profile
     * @return list of scored actions sorted descending by score
     */
    java.util.List<ActionScore> evaluate(BattleSnapshot snapshot, PlayerPattern pattern, AIStrategyProfile profile);
}
