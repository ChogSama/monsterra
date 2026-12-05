package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultActionEvaluatorTest {

    @Test
    void prefersSuperEffectiveSkillAndPenalizesImmuneMovesWithoutMutatingState() {
        Skill spark = new Skill("spark", "Spark", Type.ELECTRIC, 80, 100, 15, "");
        Skill aquaJet = new Skill("aqua", "Aqua Jet", Type.WATER, 60, 100, 20, "");
        Skill ember = new Skill("ember", "Ember", Type.FIRE, 50, 100, 20, "");

        Species earthSp = new Species("sp_e", "Terra", new Stats(120, 70, 70, 50), List.of(Type.EARTH));
        Species electricSp = new Species("sp_el", "Volt", new Stats(110, 90, 70, 80), List.of(Type.ELECTRIC));

        Monster player = new Monster("p-1", earthSp, "Terra", 15, 0, earthSp.getBaseStats(), List.of());
        Monster enemy = new Monster("e-1", electricSp, "Volt", 15, 0, electricSp.getBaseStats(), List.of(spark, aquaJet, ember));

        List<BattleAction> legal = List.of(
                BattleAction.createSkillAction("e-1", "p-1", "spark"),
                BattleAction.createSkillAction("e-1", "p-1", "aqua"),
                BattleAction.createSkillAction("e-1", "p-1", "ember")
        );

        BattleSnapshot snapshot = new BattleSnapshot(player, enemy, legal, 1, BattleType.TRAINER, List.of(), List.of(enemy));
        DefaultActionEvaluator evaluator = new DefaultActionEvaluator();
        List<ActionScore> scored = evaluator.evaluate(snapshot, new PlayerPattern(null, null, 0.0, 0.0), AIStrategyProfile.forDifficulty(Difficulty.NORMAL));

        assertEquals(3, scored.size());
        assertEquals("aqua", scored.getFirst().action().getSkillId());
        assertEquals("spark", scored.getLast().action().getSkillId());
        assertTrue(scored.getLast().score() < 0.0);

        // Non-mutation verification
        assertEquals(120, player.getCurrentHp());
        assertEquals(15, spark.getPp());
        assertEquals(20, aquaJet.getPp());
    }

    @Test
    void prioritizesHealingPotionWhenCriticallyLowAndStatusCureWhenAsleep() {
        Skill tackle = new Skill("tackle", "Tackle", Type.AIR, 35, 100, 20, "");
        Species airSp = new Species("sp_air", "Zephyr", new Stats(100, 60, 60, 60), List.of(Type.AIR));

        Monster player = new Monster("p-1", airSp, "P1", 10, 0, airSp.getBaseStats(), List.of(tackle));
        Monster enemy = new Monster("e-1", airSp, "E1", 10, 0, airSp.getBaseStats(), List.of(tackle));
        enemy.setCurrentHp(20);
        enemy.setStatusEffect(StatusEffect.SLEEP);

        List<BattleAction> legal = List.of(
                BattleAction.createSkillAction("e-1", "p-1", "tackle"),
                BattleAction.createItemAction("e-1", "e-1", "potion_super"),
                BattleAction.createItemAction("e-1", "e-1", "status_cure")
        );

        BattleSnapshot snapshot = new BattleSnapshot(player, enemy, legal, 2, BattleType.GYM, List.of(), List.of(enemy));
        DefaultActionEvaluator evaluator = new DefaultActionEvaluator();
        List<ActionScore> scored = evaluator.evaluate(snapshot, new PlayerPattern(null, null, 0.0, 0.8), AIStrategyProfile.forDifficulty(Difficulty.HARD));

        assertEquals(ActionType.ITEM, scored.getFirst().action().getType());
        assertTrue(
                "status_cure".equals(scored.getFirst().action().getItemId())
                        || "potion_super".equals(scored.getFirst().action().getItemId())
        );
    }

    @Test
    void gymProfileScoresCounterSwitchHighlyWhenActiveMonsterIsDisadvantaged() {
        Skill vine = new Skill("vine", "Vine", Type.GRASS, 45, 100, 20, "");
        Skill flame = new Skill("flame", "Flame", Type.FIRE, 80, 100, 15, "");
        Skill hydro = new Skill("hydro", "Hydro", Type.WATER, 85, 100, 15, "");

        Species fireSp = new Species("sp_f", "Pyro", new Stats(120, 100, 70, 95), List.of(Type.FIRE));
        Species grassSp = new Species("sp_g", "Leafy", new Stats(100, 65, 65, 60), List.of(Type.GRASS));
        Species waterSp = new Species("sp_w", "Aqua", new Stats(130, 90, 85, 90), List.of(Type.WATER));

        Monster player = new Monster("p-1", fireSp, "Pyro", 20, 0, fireSp.getBaseStats(), List.of(flame));
        Monster activeGrass = new Monster("e-1", grassSp, "Leafy", 18, 0, grassSp.getBaseStats(), List.of(vine));
        activeGrass.setCurrentHp(30);
        Monster benchWater = new Monster("e-2", waterSp, "Aqua", 20, 0, waterSp.getBaseStats(), List.of(hydro));

        List<BattleAction> legal = List.of(
                BattleAction.createSkillAction("e-1", "p-1", "vine"),
                BattleAction.createSwitchAction("e-1", "e-2")
        );

        BattleSnapshot snapshot = new BattleSnapshot(
                player,
                activeGrass,
                legal,
                3,
                BattleType.GYM,
                List.of(),
                List.of(activeGrass, benchWater)
        );
        PlayerPattern fireSpamPattern = new PlayerPattern(Type.FIRE, "flame", 0.0, 1.0);

        DefaultActionEvaluator evaluator = new DefaultActionEvaluator();
        List<ActionScore> scored = evaluator.evaluate(snapshot, fireSpamPattern, AIStrategyProfile.forDifficulty(Difficulty.HARD));

        assertEquals(ActionType.SWITCH, scored.getFirst().action().getType());
        assertEquals("e-2", scored.getFirst().action().getTargetMonsterId());
    }
}
