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
    void testTypeMultiplierChangesDamageWithoutStab() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(42),
                0.0
        );

        Monster fireAttacker = createMonster("flametail", List.of(Type.FIRE), 10, 60, 40);
        Monster grassDefender = createMonster("leafling", List.of(Type.GRASS), 10, 40, 50);
        Monster waterDefender = createMonster("aquafin", List.of(Type.WATER), 10, 40, 50);

        Skill fireSkill = new Skill("ember", "Ember", Type.FIRE, 50, 100, "Fire attack");

        DamageResult vsGrass = calculator.calculate(fireAttacker, grassDefender, fireSkill);
        DamageResult vsWater = calculator.calculate(fireAttacker, waterDefender, fireSkill);

        assertTrue(vsGrass.hit());
        assertFalse(vsGrass.stab());
        assertFalse(vsGrass.immune());
        assertEquals(2.0, vsGrass.typeMultiplier());
        assertEquals(0.5, vsWater.typeMultiplier());
        assertTrue(vsGrass.damage() > vsWater.damage());
    }

    @Test
    void testNeutralTargetTakesDamage() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(1),
                0.0
        );

        Monster attacker = createMonster("spark", List.of(Type.DARK), 10, 80, 40);
        Monster defender = createMonster("rocky", List.of(Type.NORMAL), 10, 40, 40);
        Skill strike = new Skill("strike", "Strike", Type.DARK, 90, 100, "Dark attack");

        DamageResult result = calculator.calculate(attacker, defender, strike);

        assertTrue(result.hit());
        assertFalse(result.immune());
        assertEquals(1.0, result.typeMultiplier());
        assertTrue(result.damage() > 0);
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
        Skill fireBlast = new Skill("blast", "Fire Blast", Type.FIRE, 110, 85, "Powerful fire");

        DamageResult result = calculator.calculate(attacker, defender, fireBlast);

        assertFalse(result.hit());
        assertEquals(0, result.damage());
    }

    @Test
    void directDamageUsesAttackMultiplierAndDefenseMultiplierWithoutVariance() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(1),
                0.0
        );
        Monster attacker = createMonster("attacker", List.of(Type.FIRE), 1, 100, 40);
        Monster defender = createMonster("defender", List.of(Type.NORMAL), 1, 40, 100);
        Skill skill = new Skill("strike", "Strike", Type.FIRE, 100, 100, "");

        DamageResult result = calculator.calculate(attacker, defender, skill);

        assertEquals(50, result.damage());
        assertFalse(result.stab());
    }

    @Test
    void testBurnReducesDamageAndMinimumDamageIsOne() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(
                (a, d, s) -> true,
                new Random(10),
                0.0
        );

        Monster attacker = createMonster("a", List.of(Type.LIGHT), 5, 10, 40);
        Species tankSpecies = new Species("tank_sp", "tank", new Stats(100, 40, 500, 50), List.of(Type.WATER));
        Monster tank = new Monster("tank", tankSpecies, 20);
        Skill weakSkill = new Skill("splash", "Splash", Type.FIRE, 10, 100, "Weak ember");

        DamageResult minResult = calculator.calculate(attacker, tank, weakSkill);
        assertTrue(minResult.hit());
        assertEquals(1, minResult.damage());

        Monster strongAttacker = createMonster("strong", List.of(Type.FIRE), 20, 120, 40);
        Monster target = createMonster("target", List.of(Type.NORMAL), 20, 40, 60);
        Skill flame = new Skill("flame", "Flame", Type.FIRE, 70, 100, "Flame hit");

        DamageResult normalHit = calculator.calculate(strongAttacker, target, flame);
        strongAttacker.setStatusEffect(StatusEffect.BURN);
        DamageResult burnedHit = calculator.calculate(strongAttacker, target, flame);

        assertEquals(normalHit.damage(), burnedHit.damage());
    }

    @Test
    void criticalUsesAttackerCritRateAndCritDamageStats() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(new Random(1));
        Species attackerSpecies = new Species(
                "critical_sp", "Critical", new Stats(100, 100, 40, 50, 100, 200), List.of(Type.NORMAL));
        Monster attacker = new Monster("critical", attackerSpecies, 1);
        Monster defender = createMonster("defender", List.of(Type.NORMAL), 1, 40, 0);
        Skill skill = new Skill("strike", "Strike", Type.NORMAL, 100, 100, "");

        DamageResult result = calculator.calculate(attacker, defender, skill);

        assertTrue(result.critical());
        assertEquals(200, result.damage());
    }

    @Test
    void battleCritRateAndCritDamageModifiersAffectDirectDamage() {
        StandardDamageCalculator calculator = new StandardDamageCalculator(new Random(1));
        Monster attacker = createMonster("attacker", List.of(Type.NORMAL), 1, 100, 40);
        Monster defender = createMonster("defender", List.of(Type.NORMAL), 1, 40, 0);
        Skill skill = new Skill("strike", "Strike", Type.NORMAL, 100, 100, "");

        DamageResult normal = calculator.calculate(attacker, defender, skill, 1.0, 1.0, 1.0, 1.0);
        DamageResult boosted = calculator.calculate(attacker, defender, skill, 1.0, 1.0, 20.0, 2.0);

        assertFalse(normal.critical());
        assertTrue(boosted.critical());
        assertTrue(boosted.damage() > normal.damage());
    }
}
