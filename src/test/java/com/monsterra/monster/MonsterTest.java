package com.monsterra.monster;

import com.monsterra.domain.model.monster.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MonsterTest {

    private Species flametailSpecies;
    private Skill emberSkill;
    private Skill flameBurstSkill;

    @BeforeEach
    void setUp() {
        emberSkill = new Skill("ember", "Ember", Type.FIRE, 40, 100, "Ember attack");
        flameBurstSkill = new Skill("flame_burst", "Flame Burst", Type.FIRE, 70, 95, "Burst of flame");

        Stats baseStats = new Stats(80, 50, 45, 60, 5, 150);
        flametailSpecies = new Species(
                "flametail",
                "Flametail",
                baseStats,
                List.of(Type.FIRE),
                List.of(emberSkill),
                "A fire-breathing fox creature."
        );
    }

    @Test
    void testMonsterInitialization() {
        Monster monster = new Monster("m-01", flametailSpecies, 5);

        assertEquals("m-01", monster.getId());
        assertEquals("Flametail", monster.getNickname());
        assertEquals(flametailSpecies, monster.getSpecies());
        assertEquals(5, monster.getLevel());
        assertEquals(80, monster.getCurrentHp());
        assertEquals(80, monster.getMaxHp());
        assertFalse(monster.isFainted());
        assertTrue(monster.canFight());
        assertEquals(StatusEffect.NONE, monster.getStatusEffect());
        assertEquals(1, monster.getSkills().size());
        assertEquals(emberSkill, monster.getSkills().getFirst());
    }

    @Test
    void testDamageAndFaint() {
        Monster monster = new Monster("m-01", flametailSpecies, 5);

        int damage = monster.takeDamage(30);
        assertEquals(30, damage);
        assertEquals(50, monster.getCurrentHp());
        assertTrue(monster.canFight());

        monster.takeDamage(100); // Exceeds remaining 50
        assertEquals(0, monster.getCurrentHp());
        assertTrue(monster.isFainted());
        assertFalse(monster.canFight());
    }

    @Test
    void testHealingAndFullRestore() {
        Monster monster = new Monster("m-01", flametailSpecies, 5);
        monster.takeDamage(50);
        assertEquals(30, monster.getCurrentHp());

        int healed = monster.heal(25);
        assertEquals(25, healed);
        assertEquals(55, monster.getCurrentHp());

        monster.setStatusEffect(StatusEffect.BURN);
        monster.fullRestore();

        assertEquals(80, monster.getCurrentHp());
        assertEquals(StatusEffect.NONE, monster.getStatusEffect());
    }

    @Test
    void testSkillManagementAndMaxLimit() {
        Monster monster = new Monster("m-01", flametailSpecies, 5);

        assertTrue(monster.learnSkill(flameBurstSkill));
        assertEquals(2, monster.getSkills().size());

        // Cannot learn duplicate
        assertFalse(monster.learnSkill(flameBurstSkill));

        Skill s3 = new Skill("s3", "Skill 3", Type.FIRE, 20, 100, "");
        Skill s4 = new Skill("s4", "Skill 4", Type.FIRE, 30, 100, "");
        Skill s5 = new Skill("s5", "Skill 5", Type.FIRE, 40, 100, "");

        assertTrue(monster.learnSkill(s3));
        assertFalse(monster.learnSkill(s4));
        assertEquals(Monster.MAX_SKILLS, monster.getSkills().size());

        // Should reject 5th skill
        assertFalse(monster.learnSkill(s5));

        // Forget skill and replace
        assertTrue(monster.forgetSkill("s3"));
        assertEquals(2, monster.getSkills().size());
        assertTrue(monster.learnSkill(s5));
    }

    @Test
    void startsAtAscensionPhaseZeroWithLevelCapTwenty() {
        Monster monster = new Monster("m-01", flametailSpecies, 5);

        assertEquals(0, monster.getAscensionPhase());
        assertEquals(20, monster.getLevelCap());
    }

    @Test
    void speciesSkillUnlocksAtAscensionAndCanBeEquippedOnlyFromItsSpeciesPool() {
        Skill basic = new Skill("basic", "Basic Attack", Type.FIRE, 120, 100, "",
                SkillSlot.BASIC_ATTACK, SkillCategory.ATTACK, 0);
        Skill signature = new Skill("signature", "Signature", Type.FIRE, 130, 95, "",
                SkillSlot.SIGNATURE_SKILL, SkillCategory.ATTACK, 2);
        Skill speciesSkill = new Skill("species_skill", "Species Skill", Type.NORMAL, 100, 95, "",
                SkillSlot.SPECIES_SKILL, SkillCategory.ATTACK, 2);
        Species species = new Species("slot_species", "Slot Species", new Stats(100, 80, 60, 60),
                List.of(Type.FIRE), List.of(basic, signature, speciesSkill), "");
        Monster monster = new Monster("slot-monster", species, "Slot Monster", 1, 0,
                species.getBaseStats(), species.getLearnableSkills());

        assertEquals(2, monster.getSkills().size());
        assertFalse(monster.equipSpeciesSkill("species_skill"));

        monster.setAscensionPhase(1);
        assertTrue(monster.getSkills().stream().anyMatch(skill -> skill.getSlot() == SkillSlot.SPECIES_SKILL));
        assertTrue(monster.equipSpeciesSkill("species_skill"));
        assertEquals("species_skill", monster.getSkills().getLast().getId());
        assertFalse(monster.equipSpeciesSkill("not_in_species_pool"));
    }
}
