package com.monsterra.battle;

import com.monsterra.domain.mechanic.battle.calculator.DamageResult;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class StandardDamageCalculatorTest {

    private Monster createMonster(String id, List<Type> types, int level, int attack, int defense) {
        Species species = new Species(
                id + "_sp",
                id,
                new Stats(100, attack, defense, 50),
                types
        );
        return new Monster(id, species, level);
    }

    @Test
    void testSuperEffectiveAndStabIncreaseDamage() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(42),
                0.0
        );

        Monster fireAttacker = createMonster("flametail", List.of(Type.FIRE), 10, 60, 40);
        Monster grassDefender = createMonster("leafling", List.of(Type.GRASS), 10, 40, 50);
        Monster waterDefender = createMonster("aquafin", List.of(Type.WATER), 10, 40, 50);

        Skill fireSkill = new Skill("ember", "Ember", Type.FIRE, 50, 100, 20, "Fire attack");

        DamageResult vsGrass = calculator.calculate(fireAttacker, grassDefender, fireSkill);
        DamageResult vsWater = calculator.calculate(fireAttacker, waterDefender, fireSkill);

        assertTrue(vsGrass.hit());
        assertTrue(vsGrass.stab());
        assertFalse(vsGrass.immune());
        assertEquals(2.0, vsGrass.typeMultiplier());
        assertEquals(0.5, vsWater.typeMultiplier());
        assertTrue(vsGrass.damage() > vsWater.damage());
    }

    @Test
    void testImmuneTargetDealsZeroDamage() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(1),
                0.0
        );

        Monster electricAttacker = createMonster("spark", List.of(Type.ELECTRIC), 10, 80, 40);
        Monster earthDefender = createMonster("rocky", List.of(Type.EARTH), 10, 40, 40);
        Skill thunder = new Skill("shock", "Shock", Type.ELECTRIC, 90, 100, 10, "Electric attack");

        DamageResult result = calculator.calculate(electricAttacker, earthDefender, thunder);

        assertTrue(result.hit());
        assertTrue(result.immune());
        assertEquals(0.0, result.typeMultiplier());
        assertEquals(0, result.damage());
    }

    @Test
    void testMissedAttackDealsZeroDamage() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> false,
                new Random(1),
                0.0
        );

        Monster attacker = createMonster("a", List.of(Type.FIRE), 10, 80, 40);
        Monster defender = createMonster("d", List.of(Type.GRASS), 10, 40, 40);
        Skill fireBlast = new Skill("blast", "Fire Blast", Type.FIRE, 110, 85, 5, "Powerful fire");

        DamageResult result = calculator.calculate(attacker, defender, fireBlast);

        assertFalse(result.hit());
        assertEquals(0, result.damage());
    }

    @Test
    void testBurnReducesDamageAndMinimumDamageIsOne() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(10),
                0.0
        );

        Monster attacker = createMonster("a", List.of(Type.LIGHT), 5, 10, 40);
        Species tankSpecies = new Species("tank_sp", "tank", new Stats(100, 40, 500, 50), List.of(Type.WATER, Type.FIRE));
        Monster tank = new Monster("tank", tankSpecies, 20);
        Skill weakSkill = new Skill("splash", "Splash", Type.FIRE, 10, 100, 30, "Weak ember");

        DamageResult minResult = calculator.calculate(attacker, tank, weakSkill);
        assertTrue(minResult.hit());
        assertEquals(1, minResult.damage());

        Monster strongAttacker = createMonster("strong", List.of(Type.FIRE), 20, 120, 40);
        Monster target = createMonster("target", List.of(Type.AIR), 20, 40, 60);
        Skill flame = new Skill("flame", "Flame", Type.FIRE, 70, 100, 15, "Flame hit");

        DamageResult normalHit = calculator.calculate(strongAttacker, target, flame);
        strongAttacker.setStatusEffect(StatusEffect.BURN);
        DamageResult burnedHit = calculator.calculate(strongAttacker, target, flame);

        assertTrue(burnedHit.damage() < normalHit.damage());
    }
}
