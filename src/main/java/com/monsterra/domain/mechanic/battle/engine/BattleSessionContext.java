package com.monsterra.domain.mechanic.battle.engine;

import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.monster.Monster;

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
    private final Map<String, List<TimedStatModifier>> timedModifiers = new HashMap<>();
    private final Map<String, List<TimedShield>> shields = new HashMap<>();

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
        return new StatBoosts(
                getStatMultiplier(monsterId, "ATK"),
                getStatMultiplier(monsterId, "DEF"),
                getStatMultiplier(monsterId, "SPD")
        );
    }

    double getStatMultiplier(String monsterId, String stat) {
        if (monsterId == null || stat == null) {
            return 1.0;
        }
        StatBoosts boosts = temporaryBoosts.getOrDefault(monsterId, StatBoosts.NEUTRAL);
        double multiplier = switch (stat) {
            case "ATK" -> boosts.getAttackMultiplier();
            case "DEF" -> boosts.getDefenseMultiplier();
            case "SPD" -> boosts.getSpeedMultiplier();
            default -> 1.0;
        };
        for (TimedStatModifier modifier : timedModifiers.getOrDefault(monsterId, List.of())) {
            if (modifier.stat().equals(stat)) {
                multiplier += modifier.amount();
            }
        }
        return Math.clamp(multiplier, 0.1, 4.0);
    }

    int getEffectiveMaxHp(Monster monster) {
        if (monster == null) {
            return 1;
        }
        return Math.max(1, (int) Math.floor(
                monster.getMaxHp() * getStatMultiplier(monster.getId(), "MAX_HP")
        ));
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
            timedModifiers.remove(monsterId);
            shields.remove(monsterId);
        }
    }

    void addTimedModifier(Monster monster, String stat, double amount, int duration) {
        if (monster == null || stat == null || duration == 0) {
            return;
        }
        int previousMaxHp = getEffectiveMaxHp(monster);
        String monsterId = monster.getId();
        timedModifiers.computeIfAbsent(monsterId, ignored -> new ArrayList<>())
                .add(new TimedStatModifier(stat, amount, duration));
        adjustCurrentHpForMaxChange(monster, previousMaxHp, getEffectiveMaxHp(monster));
    }

    void decrementTimedModifiers(Monster monster) {
        if (monster == null) {
            return;
        }
        String monsterId = monster.getId();
        int previousMaxHp = getEffectiveMaxHp(monster);
        List<TimedStatModifier> modifiers = timedModifiers.get(monsterId);
        if (modifiers != null) {
            List<TimedStatModifier> reduced = modifiers.stream()
                    .map(TimedStatModifier::decrement)
                    .filter(modifier -> modifier.duration() != 0)
                    .toList();
            if (reduced.isEmpty()) {
                timedModifiers.remove(monsterId);
            } else {
                timedModifiers.put(monsterId, new ArrayList<>(reduced));
            }
        }
        decrementShields(monsterId);
        adjustCurrentHpForMaxChange(monster, previousMaxHp, getEffectiveMaxHp(monster));
    }

    void clearTimedModifiers(Monster monster, boolean positive) {
        clearTimedModifiers(monster, null, positive);
    }

    void clearTimedModifiers(Monster monster, String stat, boolean positive) {
        if (monster == null) {
            return;
        }
        int previousMaxHp = getEffectiveMaxHp(monster);
        String monsterId = monster.getId();
        List<TimedStatModifier> modifiers = timedModifiers.get(monsterId);
        if (modifiers != null) {
            modifiers.removeIf(modifier -> (stat == null || modifier.stat().equals(stat))
                    && (positive ? modifier.amount() > 0.0 : modifier.amount() < 0.0));
            if (modifiers.isEmpty()) {
                timedModifiers.remove(monsterId);
            }
        }
        if (positive) {
            StatBoosts boosts = temporaryBoosts.get(monsterId);
            if (boosts != null) {
                boosts.clear(stat);
                if (boosts.isNeutral()) {
                    temporaryBoosts.remove(monsterId);
                }
            }
        }
        adjustCurrentHpForMaxChange(monster, previousMaxHp, getEffectiveMaxHp(monster));
    }

    void addShield(String monsterId, int amount, int duration) {
        if (monsterId == null || amount <= 0 || duration <= 0) {
            return;
        }
        shields.computeIfAbsent(monsterId, ignored -> new ArrayList<>())
                .add(new TimedShield(amount, duration));
    }

    int absorbShield(String monsterId, int damage) {
        if (monsterId == null || damage <= 0) {
            return 0;
        }
        List<TimedShield> activeShields = shields.get(monsterId);
        if (activeShields == null) {
            return 0;
        }
        int remainingDamage = damage;
        for (int i = 0; i < activeShields.size() && remainingDamage > 0; i++) {
            TimedShield shield = activeShields.get(i);
            int absorbed = Math.min(shield.amount(), remainingDamage);
            remainingDamage -= absorbed;
            activeShields.set(i, new TimedShield(shield.amount() - absorbed, shield.duration()));
        }
        activeShields.removeIf(shield -> shield.amount() <= 0);
        if (activeShields.isEmpty()) {
            shields.remove(monsterId);
        }
        return damage - remainingDamage;
    }

    void clearShields(String monsterId) {
        if (monsterId != null) {
            shields.remove(monsterId);
        }
    }

    void clearAllEffects(Monster monster) {
        if (monster == null) {
            return;
        }
        clearBoosts(monster.getId());
        monster.setCurrentHp(monster.getCurrentHp(), monster.getMaxHp());
    }

    private void decrementShields(String monsterId) {
        List<TimedShield> activeShields = shields.get(monsterId);
        if (activeShields == null) {
            return;
        }
        List<TimedShield> reduced = activeShields.stream()
                .map(TimedShield::decrement)
                .filter(shield -> shield.duration() != 0 && shield.amount() > 0)
                .toList();
        if (reduced.isEmpty()) {
            shields.remove(monsterId);
        } else {
            shields.put(monsterId, new ArrayList<>(reduced));
        }
    }

    private void adjustCurrentHpForMaxChange(Monster monster, int previousMaxHp, int effectiveMaxHp) {
        int currentHp = monster.getCurrentHp();
        if (effectiveMaxHp > previousMaxHp && currentHp > 0) {
            currentHp += effectiveMaxHp - previousMaxHp;
        }
        monster.setCurrentHp(currentHp, effectiveMaxHp);
    }

    private record TimedStatModifier(String stat, double amount, int duration) {
        private TimedStatModifier decrement() {
            return duration > 0 ? new TimedStatModifier(stat, amount, duration - 1) : this;
        }
    }

    private record TimedShield(int amount, int duration) {
        private TimedShield decrement() {
            return new TimedShield(amount, duration - 1);
        }
    }

    static class StatBoosts {
        static final StatBoosts NEUTRAL = new StatBoosts();
        private static final double STEP = 0.5;
        private static final double MAX_MULTIPLIER = 4.0;

        private double attackMultiplier = 1.0;
        private double defenseMultiplier = 1.0;
        private double speedMultiplier = 1.0;

        private StatBoosts() {
        }

        private StatBoosts(double attackMultiplier, double defenseMultiplier, double speedMultiplier) {
            this.attackMultiplier = Math.clamp(attackMultiplier, 0.1, MAX_MULTIPLIER);
            this.defenseMultiplier = Math.clamp(defenseMultiplier, 0.1, MAX_MULTIPLIER);
            this.speedMultiplier = Math.clamp(speedMultiplier, 0.1, MAX_MULTIPLIER);
        }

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

        void clear(String stat) {
            if (stat == null || stat.equals("ATK")) {
                attackMultiplier = 1.0;
            }
            if (stat == null || stat.equals("DEF")) {
                defenseMultiplier = 1.0;
            }
            if (stat == null || stat.equals("SPD")) {
                speedMultiplier = 1.0;
            }
        }

        boolean isNeutral() {
            return attackMultiplier == 1.0 && defenseMultiplier == 1.0 && speedMultiplier == 1.0;
        }
    }
}
