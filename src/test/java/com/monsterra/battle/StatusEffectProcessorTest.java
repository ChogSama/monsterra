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
    void sleepBlocksActionsUntilItsDurationExpires() {
        StatusEffectProcessor processor = new StatusEffectProcessor(new Random(1));
        Monster sleeping = createMonster(100, StatusEffect.SLEEP);
        List<BattleEvent> events = new ArrayList<>();
        sleeping.setStatusEffect(StatusEffect.NONE);
        sleeping.addStatusEffect(StatusEffect.SLEEP, 1);

        assertFalse(processor.canActThisTurn(sleeping, events));
        processor.applyEndOfTurnEffects(sleeping, events);
        assertEquals(StatusEffect.NONE, sleeping.getStatusEffect());
        assertTrue(events.isEmpty());
    }

    @Test
    void testDifferentStatusesCoexistAndDuplicateDoesNotStack() {
        StatusEffectProcessor processor = new StatusEffectProcessor(new Random(1));
        Monster monster = createMonster(100, StatusEffect.NONE);
        List<BattleEvent> events = new ArrayList<>();

        assertTrue(processor.tryApplyStatus(monster, StatusEffect.BURN, events));
        assertEquals(StatusEffect.BURN, monster.getStatusEffect());
        assertEquals(BattleEvent.TYPE_STATUS_APPLIED, events.getFirst().getEventType());

        assertTrue(processor.tryApplyStatus(monster, StatusEffect.POISON, events));
        assertTrue(monster.hasStatusEffect(StatusEffect.BURN));
        assertTrue(monster.hasStatusEffect(StatusEffect.POISON));
        assertFalse(processor.tryApplyStatus(monster, StatusEffect.POISON, events));
        assertEquals(StatusEffect.BURN, monster.getStatusEffect());
    }

    @Test
    void immunityBlocksNegativeStatusesButAllowsPositiveStatuses() {
        StatusEffectProcessor processor = new StatusEffectProcessor(new Random(1));
        Monster monster = createMonster(100, StatusEffect.IMMUNITY);
        List<BattleEvent> events = new ArrayList<>();

        assertFalse(processor.tryApplyStatus(monster, StatusEffect.BURN, 2, 0.0, events));
        assertTrue(processor.tryApplyStatus(monster, StatusEffect.REGENERATION, 2, 25.0, events));
        assertTrue(monster.hasStatusEffect(StatusEffect.IMMUNITY));
        assertTrue(monster.hasStatusEffect(StatusEffect.REGENERATION));
        assertFalse(monster.hasStatusEffect(StatusEffect.BURN));
    }
}
