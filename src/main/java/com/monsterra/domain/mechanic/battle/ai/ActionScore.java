package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.BattleAction;

import java.util.Objects;

/**
 * Scored candidate {@link BattleAction} produced by {@link ActionEvaluator},
 * including optional diagnostic reasoning for logging and unit testing.
 */
public record ActionScore(BattleAction action, double score, String reason) implements Comparable<ActionScore> {

    public ActionScore {
        Objects.requireNonNull(action, "BattleAction cannot be null.");
        if (!Double.isFinite(score)) {
            throw new IllegalArgumentException("Score must be finite.");
        }
        reason = reason != null ? reason : "";
    }

    @Override
    public int compareTo(ActionScore other) {
        return Double.compare(other.score, this.score);
    }
}
