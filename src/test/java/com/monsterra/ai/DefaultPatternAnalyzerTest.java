package com.monsterra.ai;

import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultPatternAnalyzerTest {

    private final DefaultPatternAnalyzer analyzer = new DefaultPatternAnalyzer();

    @Test
    void emptyHistoryReturnsNeutralPattern() {
        PlayerPattern pattern = analyzer.analyze(List.of());
        assertNull(pattern.getPreferredSkillId());
        assertNull(pattern.getPreferredType());
        assertEquals(0.0, pattern.getSwitchFrequency());
        assertEquals(0.5, pattern.getAggressionScore());
    }

    @Test
    void analyzesSkillTendenciesAndSwitchFrequency() {
        List<BattleEvent> history = List.of(
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p1", "e1", "Flametail used Flame Burst!"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p1", "e1", "Flametail used Flame Burst!"),
                new BattleEvent(BattleEvent.TYPE_MONSTER_SWITCHED, "p1", "p2", "Hero switched to Aquaguardian!"),
                new BattleEvent(BattleEvent.TYPE_ITEM_USED, "p2", "p2", "Hero used Potion!")
        );

        PlayerPattern pattern = analyzer.analyze(history);
        assertEquals("Flame Burst", pattern.getPreferredSkillId());
        assertEquals(Type.FIRE, pattern.getPreferredType());
        assertEquals(0.25, pattern.getSwitchFrequency(), 0.001);
        assertEquals(0.50, pattern.getAggressionScore(), 0.001);
    }
}
