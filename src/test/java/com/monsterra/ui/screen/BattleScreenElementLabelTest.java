package com.monsterra.ui.screen;

import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Regression guard for {@link BattleScreen#elementLabelFor(List)}.
 *
 * <p>A duplicated {@code case} label in the element label switch broke
 * {@code mvnw compile} with "duplicate case label". These tests pin the
 * expected label for every {@link Type} constant so any future edit that
 * duplicates or drops a branch fails fast instead of breaking the build.</p>
 */
class BattleScreenElementLabelTest {

    private static final Map<Type, String> EXPECTED_LABELS = new EnumMap<>(Type.class);

    static {
        EXPECTED_LABELS.put(Type.NORMAL, "HỆ THƯỜNG");
        EXPECTED_LABELS.put(Type.FIRE, "HỆ LỬA");
        EXPECTED_LABELS.put(Type.WATER, "HỆ NƯỚC");
        EXPECTED_LABELS.put(Type.GRASS, "HỆ CỎ");
        EXPECTED_LABELS.put(Type.ELECTRIC, "HỆ ĐIỆN");
        EXPECTED_LABELS.put(Type.EARTH, "HỆ ĐẤT");
        EXPECTED_LABELS.put(Type.AIR, "HỆ GIÓ");
        EXPECTED_LABELS.put(Type.LIGHT, "HỆ ÁNH SÁNG");
        EXPECTED_LABELS.put(Type.DARK, "HỆ BÓNG TỐI");
    }

    @Test
    void everyTypeHasItsOwnExpectedLabel() {
        // Fails if the enum grows without the label map being updated.
        assertEquals(Type.values().length, EXPECTED_LABELS.size());

        for (Type type : Type.values()) {
            String expected = EXPECTED_LABELS.get(type);
            assertNotNull(expected, "Missing expected label for " + type);
            assertEquals(expected, BattleScreen.elementLabelFor(List.of(type)),
                    "Unexpected label for " + type);
        }
    }

    @Test
    void labelsAreDistinctPerType() {
        long distinct = java.util.Arrays.stream(Type.values())
                .map(type -> BattleScreen.elementLabelFor(List.of(type)))
                .distinct()
                .count();
        assertEquals(Type.values().length, distinct,
                "Each elemental type must map to a distinct Vietnamese label");
    }

    @Test
    void fallsBackToNeutralLabelForMissingType() {
        // A typeless combatant shows the short neutral label, not a full element pill.
        assertEquals("THƯỜNG", BattleScreen.elementLabelFor((List<Type>) null));
        assertEquals("THƯỜNG", BattleScreen.elementLabelFor(List.of()));
    }

    @Test
    void usesFirstTypeForDualTypedMonsters() {
        assertEquals("HỆ LỬA", BattleScreen.elementLabelFor(List.of(Type.FIRE, Type.AIR)));
        assertFalse(BattleScreen.elementLabelFor(List.of(Type.ELECTRIC)).isBlank());
    }
}
