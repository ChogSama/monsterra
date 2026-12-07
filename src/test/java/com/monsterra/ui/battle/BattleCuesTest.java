package com.monsterra.ui.battle;

import com.monsterra.domain.model.battle.BattleEvent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleCuesTest {
    @Test
    void damageTurnBecomesLungeHitHpAndVietnameseMessages() {
        List<BattleEvent> events = List.of(
                new BattleEvent(BattleEvent.TYPE_SKILL_USED, "a", "b", "Ember used Basic Attack!"),
                new BattleEvent(BattleEvent.TYPE_DAMAGE_DEALT, "a", "b",
                        "Foe took 30 damage (Critical hit!) It's super effective!"));
        var cues = BattleCues.build(events, Map.of("a", 100, "b", 100), Map.of("a", 100, "b", 100), false);
        assertEquals(new BattleCues.Cue.Say("Ember dùng Basic Attack!"), cues.get(0));
        assertEquals(new BattleCues.Cue.Lunge("a"), cues.get(1));
        assertEquals(new BattleCues.Cue.Hit("b"), cues.get(2));
        assertEquals(new BattleCues.Cue.Hp("b", 70), cues.get(3));
        var say = (BattleCues.Cue.Say) cues.get(4);
        assertTrue(say.text().contains("mất 30 HP") && say.text().contains("chí mạng"));
    }

    @Test
    void failedCaptureThrowsBallThenSaysItBrokeFree() {
        List<BattleEvent> events = List.of(
                new BattleEvent(BattleEvent.TYPE_ITEM_USED, "a", "w", "Tester threw Ball!"));
        var cues = BattleCues.build(events, Map.of("w", 50), Map.of("w", 50), false);
        assertEquals(new BattleCues.Cue.BallThrow(false), cues.get(1));
        assertEquals(3, cues.size());
    }

    @Test
    void healingNeverGoesAboveMaxHp() {
        List<BattleEvent> events = List.of(
                new BattleEvent(BattleEvent.TYPE_HEAL, "a", "a", "Ember restored 40 HP."));
        var cues = BattleCues.build(events, Map.of("a", 90), Map.of("a", 100), false);
        assertEquals(new BattleCues.Cue.Hp("a", 100), cues.get(0));
    }
}
