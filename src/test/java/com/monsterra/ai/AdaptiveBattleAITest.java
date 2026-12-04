package com.monsterra.ai;

import com.monsterra.exception.BattleException;
import com.monsterra.model.battle.ActionType;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.Stats;
import com.monsterra.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveBattleAITest {

    private Monster createFireMonster(String id) {
        Skill tackle = new Skill("sk_tackle", "Tackle", Type.EARTH, 40, 100, 35, "Basic tackle");
        Skill flameBurst = new Skill("sk_flame", "Flame Burst", Type.FIRE, 70, 95, 15, "Fire blast");
        Species species = new Species("sp_fire", "Flametail", new Stats(100, 65, 50, 60), List.of(Type.FIRE));
        return new Monster(id, species, "Flametail", 5, 0, species.getBaseStats(), List.of(tackle, flameBurst));
    }

    private Monster createGrassMonster(String id) {
        Skill leafCut = new Skill("sk_leaf", "Leaf Cut", Type.GRASS, 45, 100, 25, "Leaf slash");
        Species species = new Species("sp_grass", "Leafling", new Stats(110, 50, 55, 45), List.of(Type.GRASS));
        return new Monster(id, species, "Leafling", 5, 0, species.getBaseStats(), List.of(leafCut));
    }

    @Test
    void normalModePrefersSuperEffectiveSkill() {
        Monster playerGrass = createGrassMonster("p1");
        Monster enemyFire = createFireMonster("e1");

        BattleAction tackle = BattleAction.createSkillAction("e1", "p1", "sk_tackle");
        BattleAction flameBurst = BattleAction.createSkillAction("e1", "p1", "sk_flame");
        BattleSnapshot snapshot = new BattleSnapshot(
                playerGrass,
                enemyFire,
                List.of(tackle, flameBurst),
                1,
                List.of(),
                Difficulty.NORMAL
        );

        AdaptiveBattleAI ai = new AdaptiveBattleAI(Difficulty.NORMAL);
        BattleAction chosen = ai.chooseAction(snapshot);

        assertEquals(flameBurst, chosen);
    }

    @Test
    void easyModeSelectsFromLegalActionsDeterministicallyWithSeed() {
        Monster playerGrass = createGrassMonster("p1");
        Monster enemyFire = createFireMonster("e1");

        BattleAction tackle = BattleAction.createSkillAction("e1", "p1", "sk_tackle");
        BattleAction flameBurst = BattleAction.createSkillAction("e1", "p1", "sk_flame");
        List<BattleAction> legal = List.of(tackle, flameBurst);

        BattleSnapshot snapshot = new BattleSnapshot(playerGrass, enemyFire, legal, 1, List.of(), Difficulty.EASY);
        AdaptiveBattleAI ai = new AdaptiveBattleAI(Difficulty.EASY, new Random(42L));

        BattleAction chosen = ai.chooseAction(snapshot);
        assertTrue(legal.contains(chosen));
    }

    @Test
    void bossModePrefersHealingWhenHpIsCriticallyLow() {
        Monster playerGrass = createGrassMonster("p1");
        Monster enemyFire = createFireMonster("e1");
        enemyFire.setCurrentHp(15); // 15% HP

        BattleAction tackle = BattleAction.createSkillAction("e1", "p1", "sk_tackle");
        BattleAction heal = BattleAction.createItemAction("e1", "e1", "potion");
        BattleSnapshot snapshot = new BattleSnapshot(
                playerGrass,
                enemyFire,
                List.of(tackle, heal),
                3,
                List.of(new BattleEvent(BattleEvent.TYPE_SKILL_USED, "p1", "e1", "Leafling used Leaf Cut!")),
                Difficulty.BOSS
        );

        AdaptiveBattleAI ai = new AdaptiveBattleAI(Difficulty.BOSS);
        BattleAction chosen = ai.chooseAction(snapshot);

        assertEquals(heal, chosen);
    }

    @Test
    void throwsBattleExceptionWhenLegalActionsAreEmpty() {
        Monster playerGrass = createGrassMonster("p1");
        Monster enemyFire = createFireMonster("e1");
        BattleSnapshot snapshot = new BattleSnapshot(playerGrass, enemyFire, List.of(), 1);

        AdaptiveBattleAI ai = new AdaptiveBattleAI();
        BattleException ex = assertThrows(BattleException.class, () -> ai.chooseAction(snapshot));
        assertTrue(ex.getMessage().contains("AI_NO_LEGAL_ACTIONS"));
    }

    @Test
    void fallsBackSafelyWhenEvaluatorThrows() {
        Monster playerGrass = createGrassMonster("p1");
        Monster enemyFire = createFireMonster("e1");
        BattleAction switchAction = BattleAction.createSwitchAction("e1", "e2");
        BattleAction skillAction = BattleAction.createSkillAction("e1", "p1", "sk_tackle");

        ActionEvaluator failingEvaluator = new ActionEvaluator() {
            @Override
            public double score(BattleSnapshot snapshot, BattleAction action, PlayerPattern pattern, boolean hardMode) {
                throw new IllegalStateException("Simulated evaluator error");
            }
        };

        AdaptiveBattleAI ai = new AdaptiveBattleAI(
                Difficulty.HARD,
                new DefaultPatternAnalyzer(),
                failingEvaluator,
                new Random(1L)
        );
        BattleSnapshot snapshot = new BattleSnapshot(
                playerGrass,
                enemyFire,
                List.of(switchAction, skillAction),
                1,
                List.of(),
                Difficulty.HARD
        );

        BattleAction chosen = ai.chooseAction(snapshot);
        assertEquals(ActionType.SKILL, chosen.getType());
        assertEquals(skillAction, chosen);
    }
}
