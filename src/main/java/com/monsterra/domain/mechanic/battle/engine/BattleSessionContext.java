package com.monsterra.domain.mechanic.battle.engine;

import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Transient per-battle runtime context kept inside {@link DefaultBattleEngine}
 * so temporary combat state (stat boosts, escape attempts, event log, terminal outcome)
 * does not leak into persistent models (SAVE-006).
 */
class BattleSessionContext {
    private BattleOutcome outcome = BattleOutcome.ONGOING;
    private boolean terminal = false;
    private int escapeAttempts = 0;
    private final List<BattleEvent> events = new ArrayList<>();
    private final Map<String, StatBoosts> temporaryBoosts = new HashMap<>();

    BattleOutcome getOutcome() {
        return outcome;
    }

    void setOutcome(BattleOutcome outcome) {
        if (outcome != null) {
            this.outcome = outcome;
        }
    }

    boolean isTerminal() {
        return terminal;
    }

    void markTerminal() {
        this.terminal = true;
    }

    int incrementEscapeAttempts() {
        escapeAttempts++;
        return escapeAttempts;
    }

    void addEvents(List<BattleEvent> turnEvents) {
        if (turnEvents != null && !turnEvents.isEmpty()) {
            events.addAll(turnEvents);
        }
    }

    List<BattleEvent> getAllEvents() {
        return Collections.unmodifiableList(events);
    }

    StatBoosts getBoosts(String monsterId) {
        if (monsterId == null) {
            return StatBoosts.NEUTRAL;
        }
        return temporaryBoosts.getOrDefault(monsterId, StatBoosts.NEUTRAL);
    }

    void boostAttack(String monsterId) {
        if (monsterId != null) {
            temporaryBoosts.computeIfAbsent(monsterId, k -> new StatBoosts()).boostAttack();
        }
    }

    void boostDefense(String monsterId) {
        if (monsterId != null) {
            temporaryBoosts.computeIfAbsent(monsterId, k -> new StatBoosts()).boostDefense();
        }
    }

    void boostSpeed(String monsterId) {
        if (monsterId != null) {
            temporaryBoosts.computeIfAbsent(monsterId, k -> new StatBoosts()).boostSpeed();
        }
    }

    void clearBoosts(String monsterId) {
        if (monsterId != null) {
            temporaryBoosts.remove(monsterId);
        }
    }

    static class StatBoosts {
        static final StatBoosts NEUTRAL = new StatBoosts();
        private static final double STEP = 0.5;
        private static final double MAX_MULTIPLIER = 4.0;

        private double attackMultiplier = 1.0;
        private double defenseMultiplier = 1.0;
        private double speedMultiplier = 1.0;

        double getAttackMultiplier() {
            return attackMultiplier;
        }

        double getDefenseMultiplier() {
            return defenseMultiplier;
        }

        double getSpeedMultiplier() {
            return speedMultiplier;
        }

        void boostAttack() {
            attackMultiplier = Math.min(MAX_MULTIPLIER, attackMultiplier + STEP);
        }

        void boostDefense() {
            defenseMultiplier = Math.min(MAX_MULTIPLIER, defenseMultiplier + STEP);
        }

        void boostSpeed() {
            speedMultiplier = Math.min(MAX_MULTIPLIER, speedMultiplier + STEP);
        }
    }
}
