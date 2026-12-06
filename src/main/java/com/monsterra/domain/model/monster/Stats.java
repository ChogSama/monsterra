package com.monsterra.domain.model.monster;

import java.util.Objects;

/**
 * Value object representing combat statistics of a Monster.
 */
public class Stats {
    private final int maxHp;
    private final int attack;
    private final int defense;
    private final int speed;
    private final double critRate;
    private final double critDamage;

    public Stats(int maxHp, int attack, int defense, int speed, double critRate, double critDamage) {
        if (maxHp < 0 || attack < 0 || defense < 0 || speed < 0 || critRate < 0 || critDamage < 0) {
            throw new IllegalArgumentException("Stat values cannot be negative.");
        }
        this.maxHp = maxHp;
        this.attack = attack;
        this.defense = defense;
        this.speed = speed;
        this.critRate = critRate;
        this.critDamage = critDamage;
    }

    public Stats(int maxHp, int attack, int defense, int speed) {
        this(maxHp, attack, defense, speed, 5.0, 150.0);
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getAttack() {
        return attack;
    }

    public int getDefense() {
        return defense;
    }

    public double getCritRate() {
        return critRate;
    }

    public double getCritDamage() {
        return critDamage;
    }

    public int getSpeed() {
        return speed;
    }

    public Stats add(Stats other) {
        if (other == null) {
            return this;
        }
        return new Stats(
                this.maxHp + other.maxHp,
                this.attack + other.attack,
                this.defense + other.defense,
                this.speed + other.speed,
                this.critRate + other.critRate,
                this.critDamage + other.critDamage
        );
    }

    /**
     * Returns a new Stats instance with every value multiplied by the given factor and rounded down.
     *
     * @param factor the positive scaling factor
     * @return the scaled Stats
     */
    public Stats scale(double factor) {
        if (!Double.isFinite(factor) || factor <= 0) {
            throw new IllegalArgumentException("Stat scale factor must be a positive finite number.");
        }
        return new Stats(
                scaleValue(maxHp, factor),
                scaleValue(attack, factor),
                scaleValue(defense, factor),
                scaleValue(speed, factor),
                critRate,
                critDamage
        );
    }

    private static int scaleValue(int value, double factor) {
        return (int) Math.floor(value * factor);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Stats stats = (Stats) o;
        return maxHp == stats.maxHp &&
                attack == stats.attack &&
                defense == stats.defense &&
                speed == stats.speed &&
                Double.compare(critRate, stats.critRate) == 0 &&
                Double.compare(critDamage, stats.critDamage) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(maxHp, attack, defense, speed, critRate, critDamage);
    }

    @Override
    public String toString() {
        return "Stats{" +
                "maxHp=" + maxHp +
                ", attack=" + attack +
                ", defense=" + defense +
                ", speed=" + speed +
                ", critRate=" + critRate +
                ", critDamage=" + critDamage +
                '}';
    }
}
