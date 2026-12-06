package com.monsterra.monster;

import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Type;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SkillTest {

    @Test
    void testSkillCreationAndProperties() {
        Skill skill = new Skill("ember", "Ember", Type.FIRE, 40, 100, "A small flame attack.");

        assertEquals("ember", skill.getId());
        assertEquals("Ember", skill.getName());
        assertEquals(Type.FIRE, skill.getType());
        assertEquals(40, skill.getPower());
        assertEquals(100, skill.getAccuracy());
        assertEquals(0, skill.getCooldown());
        assertTrue(skill.isUsable());
    }

    @Test
    void testBattleAvailabilityUsesCooldown() {
        Skill skill = new Skill("tackle", "Tackle", Type.NORMAL, 35, 95, "Standard physical tackle.");
        assertTrue(skill.isUsable());

        Skill signature = new Skill("signature", "Signature", Type.NORMAL, 100, 95, "",
                com.monsterra.domain.model.monster.SkillSlot.SIGNATURE_SKILL,
                com.monsterra.domain.model.monster.SkillCategory.ATTACK, 2);
        signature.initializeBattleCooldown();
        assertFalse(signature.isUsable());
        signature.reduceCooldown();
        assertFalse(signature.isUsable());
        signature.reduceCooldown();
        assertTrue(signature.isUsable());
    }

    @Test
    void testValidation() {
        assertThrows(IllegalArgumentException.class, () -> new Skill("", "Name", Type.FIRE, 10, 100, ""));
        assertThrows(IllegalArgumentException.class, () -> new Skill("id", "", Type.FIRE, 10, 100, ""));
        assertThrows(IllegalArgumentException.class, () -> new Skill("id", "Name", null, 10, 100, ""));
        assertThrows(IllegalArgumentException.class, () -> new Skill("id", "Name", Type.FIRE, 10, 150, ""));
        assertThrows(IllegalArgumentException.class, () -> new Skill("id", "Name", Type.FIRE, 10, 100, "",
                com.monsterra.domain.model.monster.SkillSlot.SIGNATURE_SKILL,
                com.monsterra.domain.model.monster.SkillCategory.ATTACK, -1));
    }
}
