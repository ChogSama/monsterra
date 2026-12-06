package com.monsterra.monster;

import com.monsterra.domain.model.monster.Stats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class StatsTest {

    @Test
    void testStatsCreationAndGetters() {
        Stats stats = new Stats(100, 50, 40, 70, 5, 150);

        assertEquals(100, stats.getMaxHp());
        assertEquals(50, stats.getAttack());
        assertEquals(40, stats.getDefense());
        assertEquals(70, stats.getSpeed());
        assertEquals(5, stats.getCritRate());
        assertEquals(150, stats.getCritDamage());
    }

    @Test
    void testNegativeStatsRejection() {
        assertThrows(IllegalArgumentException.class, () -> new Stats(-10, 50, 40, 70, 5, 150));
        assertThrows(IllegalArgumentException.class, () -> new Stats(100, -5, 40, 70, 5, 150));
        assertThrows(IllegalArgumentException.class, () -> new Stats(100, 50, -1, 70, 5, 150));
        assertThrows(IllegalArgumentException.class, () -> new Stats(100, 50, 40, 70, -1, 150));
    }

    @Test
    void testStatsAddition() {
        Stats base = new Stats(100, 50, 40, 50, 5, 150);
        Stats bonus = new Stats(10, 5, 4, 5, 2, 20);

        Stats combined = base.add(bonus);

        assertEquals(110, combined.getMaxHp());
        assertEquals(55, combined.getAttack());
        assertEquals(44, combined.getDefense());
        assertEquals(55, combined.getSpeed());
        assertEquals(7, combined.getCritRate());
        assertEquals(170, combined.getCritDamage());
    }

    @Test
    void testStatsEquality() {
        Stats s1 = new Stats(100, 50, 40, 70, 5, 150);
        Stats s2 = new Stats(100, 50, 40, 70, 5, 150);
        Stats s3 = new Stats(120, 50, 40, 70, 5, 150);

        assertEquals(s1, s2);
        assertEquals(s1.hashCode(), s2.hashCode());
        assertNotEquals(s1, s3);
    }
}
