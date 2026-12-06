package com.monsterra.util;

import com.monsterra.domain.mechanic.battle.calculator.TypeEffectivenessMatrix;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TypeEffectivenessMatrixTest {

    @Test
    void testSingleTypeEffectiveness() {
        // Fire advantages and disadvantages
        assertEquals(2.0, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, Type.GRASS));
        assertEquals(0.5, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, Type.WATER));
        assertEquals(0.5, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, Type.FIRE));

        // Water
        assertEquals(2.0, TypeEffectivenessMatrix.getMultiplier(Type.WATER, Type.FIRE));
        assertEquals(0.5, TypeEffectivenessMatrix.getMultiplier(Type.WATER, Type.GRASS));

        // Normal, Light and Dark
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(Type.NORMAL, Type.FIRE));
        assertEquals(2.0, TypeEffectivenessMatrix.getMultiplier(Type.LIGHT, Type.DARK));
        assertEquals(2.0, TypeEffectivenessMatrix.getMultiplier(Type.DARK, Type.LIGHT));

        // Neutral
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(Type.NORMAL, Type.FIRE));
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, Type.NORMAL));
    }

    @Test
    void typeListApiUsesTheSingleConfiguredType() {
        assertEquals(2.0, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, java.util.List.of(Type.GRASS)));
    }

    @Test
    void testNullSafety() {
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(null, Type.FIRE));
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, (Type) null));
        assertEquals(1.0, TypeEffectivenessMatrix.getMultiplier(Type.FIRE, (java.util.List<Type>) null));
    }
}
