package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultPatternAnalyzerTest {

    @Test
    void emptyAndNullHistoryReturnNeutralPatternWithoutFabricatingTendencies() {
        DefaultPatternAnalyzer analyzer = new DefaultPatternAnalyzer();

        PlayerPattern nullPattern = analyzer.analyze((List<BattleEvent>) null);
        PlayerPattern emptyPattern = analyzer.analyze(List.of());

        assertNull(nullPattern.getPreferredType());
        assertNull(nullPattern.getPreferredSkillId());
        assertEquals(0.0, nullPattern.getSwitchFrequency(), 1e-6);
        assertEquals(0.0, nullPattern.getAggressionScore(), 1e-6);
        assertEquals(nullPattern, emptyPattern);
    }

    @Test
    void snapshotAnalysisResolvesPreferredSkillTypeAndExcludesEnemyEvents() {
        Skill flameBurst = new Skill("flame_burst", "Flame Burst", Type.FIRE, 70, 100, 15, "");
        Skill tackle = new Skill("tackle", "Tackle", Type.EARTH, 40, 100, 30, "");
        Skill hydroPulse = new Skill("hydro_pulse", "Hydro Pulse", Type.WATER, 60, 100, 20, "");

        Species fireSp = new Species("sp_fire", "Pyro", new Stats(100, 90, 60, 80), List.of(Type.FIRE));
        Species waterSp = new Species("sp_water", "Aqua", new Stats(100, 80, 70, 70), List.of(Type.WATER));

        Monster player = new Monster("p-1", fireSp, "Pyro", 15, 0, fireSp.getBaseStats(), List.of(flameBurst, tackle));
        Monster enemy = new Monster("e-1", waterSp, "Aqua", 15, 0, waterSp.getBaseStats(), List.of(hydroPulse));

        List<BattleEvent> history = List.of(
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Flame Burst!"),
                new BattleEvent(BattleEvent.TYPE_DAMAGE_DEALT, "p-1", "e-1", "Aqua took 20 damage"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "e-1", "p-1", "Aqua used Hydro Pulse!"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Flame Burst!"),
                new BattleEvent(BattleEvent.TYPE_MONSTER_SWITCHED, "p-1", "p-2", "Hero switched to Leafy!")
        );

        BattleSnapshot snapshot = new BattleSnapshot(
                player,
                enemy,
                List.of(BattleAction.createSkillAction("e-1", "p-1", "hydro_pulse")),
                3,
                BattleType.GYM,
                history,
                List.of(enemy)
        );

        DefaultPatternAnalyzer analyzer = new DefaultPatternAnalyzer();
        PlayerPattern pattern = analyzer.analyze(snapshot);

        assertEquals(Type.FIRE, pattern.getPreferredType());
        assertEquals("flame_burst", pattern.getPreferredSkillId());
        assertEquals(1.0 / 3.0, pattern.getSwitchFrequency(), 1e-6);
        assertEquals(2.0 / 3.0, pattern.getAggressionScore(), 1e-6);
        assertEquals(3, analyzer.countObservedPlayerActions(snapshot));
    }

    @Test
    void respectsMaxHistoryWindowAndIgnoresForcedSentOutSwitches() {
        Skill ember = new Skill("ember", "Ember", Type.FIRE, 40, 100, 25, "");
        Skill vine = new Skill("vine", "Vine Whip", Type.GRASS, 45, 100, 25, "");
        DefaultPatternAnalyzer analyzer = new DefaultPatternAnalyzer(2, List.of(ember, vine));

        List<BattleEvent> history = List.of(
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Ember!"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-1", "e-1", "Pyro used Ember!"),
                new BattleEvent(BattleEvent.TYPE_MONSTER_SWITCHED, "p-1", "p-2", "Hero sent out Leafy!"),
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p-2", "e-1", "Leafy used Vine Whip!")
        );

        PlayerPattern pattern = analyzer.analyze(history);

        assertEquals(Type.GRASS, pattern.getPreferredType());
        assertEquals("vine", pattern.getPreferredSkillId());
        assertEquals(0.0, pattern.getSwitchFrequency(), 1e-6);
        assertEquals(1.0, pattern.getAggressionScore(), 1e-6);
    }
}
