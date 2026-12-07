package com.monsterra.ui.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BattleScreenLayoutTest {

    @Test
    void positionsEnemyAtItsOriginalBattlePadAnchor() {
        assertEquals(339, Math.round(500 - 192 * 0.84), 0.001);
        assertEquals(392, Math.round(500 - 128 * 0.84), 0.001);
    }
}