package com.monsterra.progression;

import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ProgressionTest {

    @Test
    void testLevelUpResult() {
        Stats prevStats = new Stats(80, 40, 35, 50);
        Stats newStats = new Stats(88, 44, 38, 55);

        LevelUpResult result = new LevelUpResult(5, 6, prevStats, newStats);

        assertEquals(5, result.getPreviousLevel());
        assertEquals(6, result.getNewLevel());
        assertEquals(prevStats, result.getPreviousStats());
        assertEquals(newStats, result.getNewStats());
    }

}
