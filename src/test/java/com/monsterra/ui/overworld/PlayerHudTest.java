package com.monsterra.ui.overworld;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerHudTest {

    @Test
    void formatsGoldWithVietnameseThousandsSeparators() {
        assertEquals("1.234.567", PlayerHud.formatGold(1_234_567));
        assertEquals("0", PlayerHud.formatGold(0));
    }
}