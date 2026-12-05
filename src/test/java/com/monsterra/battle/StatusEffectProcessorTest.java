package com.monsterra.battle;

import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class StatusEffectProcessorTest {

    private Monster createMonster(int maxHp, StatusEffect status) {
        Species species = new Species("sp", "TestMon", new Stats(maxHp, 50, 50, 50), List.of(Type.GRASS));
        Monster monster = new Monster("m-1", species, 10);
        monster.setStatusEffect(status);
        return monster;
    }

    @Test
    void testPoisonEndOfTurnDamageAndFaint() {
        StatusEffectProcessor processor = new StatusEffectProcessor(new Random(1));
        Monster monster = createMonster(80, StatusEffect.POISON);
        List<BattleEvent> events = new ArrayList<>();

        processor.applyEndOfTurnEffects(monster, events);

        assertEquals(70, monster.getCurrentHp()); // 80 / 8 = 10
        assertEquals(1, events.size());
        assertEquals(BattleEvent.TYPE_DAMAGE_DEALT, events.getFirst().getEventType());

        monster.setCurrentHp(5);
        events.clear();
        processor.applyEndOfTurnEffects(monster, events);

        assertTrue(monster.isFainted());
        assertEquals(2, events.size());
        assertEquals(BattleEvent.TYPE_MONSTER_DEFEATED, events.get(1).getEventType());
    }

    @Test
    void testSleepCanBlockOrWakeUpDeterministically() {
        Random wakeRandom = new Random() {
            @Override
            public double nextDouble() {
                return 0.1; // < 0.33 => wakes up
            }
        };
        StatusEffectProcessor wakeProcessor = new StatusEffectProcessor(wakeRandom);
        Monster sleeping = createMonster(100, StatusEffect.SLEEP);
        List<BattleEvent> events = new ArrayList<>();

        assertTrue(wakeProcessor.canActThisTurn(sleeping, events));
        assertEquals(StatusEffect.NONE, sleeping.getStatusEffect());
        assertEquals(1, events.size());
        assertEquals(BattleEvent.TYPE_STATUS_REMOVED, events.getFirst().getEventType());

        Random stayAsleepRandom = new Random() {
            @Override
            public double nextDouble() {
                return 0.9; // >= 0.33 => stays asleep
            }
        };
        StatusEffectProcessor blockProcessor = new StatusEffectProcessor(stayAsleepRandom);
        Monster stillSleeping = createMonster(100, StatusEffect.SLEEP);
        events.clear();

        assertFalse(blockProcessor.canActThisTurn(stillSleeping, events));
        assertEquals(StatusEffect.SLEEP, stillSleeping.getStatusEffect());
    }

    @Test
    void testTryApplyStatusDoesNotOverwriteExistingStatus() {
        StatusEffectProcessor processor = new StatusEffectProcessor(new Random(1));
        Monster monster = createMonster(100, StatusEffect.NONE);
        List<BattleEvent> events = new ArrayList<>();

        assertTrue(processor.tryApplyStatus(monster, StatusEffect.BURN, events));
        assertEquals(StatusEffect.BURN, monster.getStatusEffect());
        assertEquals(BattleEvent.TYPE_STATUS_APPLIED, events.getFirst().getEventType());

        assertFalse(processor.tryApplyStatus(monster, StatusEffect.POISON, events));
        assertEquals(StatusEffect.BURN, monster.getStatusEffect());
    }
}
