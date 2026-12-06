package com.monsterra.monster;

import com.monsterra.domain.model.monster.SkillEffect;
import com.monsterra.domain.model.monster.SkillEffectCategory;
import com.monsterra.domain.model.monster.SkillEffectModifier;
import com.monsterra.domain.model.monster.SkillEffectTarget;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkillEffectTest {

    @Test
    void statEffectsSupportEveryDocumentedBattleStat() {
        for (String stat : new String[]{"ATK", "DEF", "SPD", "CR", "CD", "MAX_HP"}) {
            assertDoesNotThrow(() -> new SkillEffect(
                    SkillEffectCategory.STAT_BUFF, SkillEffectModifier.valueOf(stat),
                    SkillEffectTarget.SELF, 100, 20, -1
            ));
            assertDoesNotThrow(() -> new SkillEffect(
                    SkillEffectCategory.STAT_DEBUFF, SkillEffectModifier.valueOf(stat),
                    SkillEffectTarget.ENEMY, 100, 20, 2
            ));
        }
    }

    @Test
    void statusConditionsCanBeInstantButCannotBePermanent() {
        assertDoesNotThrow(() -> new SkillEffect(
                SkillEffectCategory.STATUS_CONDITION,
                SkillEffectModifier.BURN,
                SkillEffectTarget.ENEMY,
                100,
                0,
                0
        ));
        assertThrows(IllegalArgumentException.class, () -> new SkillEffect(
                SkillEffectCategory.STATUS_CONDITION,
                SkillEffectModifier.BURN,
                SkillEffectTarget.ENEMY,
                100,
                0,
                -1
        ));
    }

    @Test
    void shieldAndDamageVariantsMatchTheEffectCatalog() {
        assertDoesNotThrow(() -> new SkillEffect(
                SkillEffectCategory.valueOf("SHIELD"),
                SkillEffectModifier.valueOf("SHIELD"),
                SkillEffectTarget.SELF,
                100,
                25,
                2
        ));
        assertDoesNotThrow(() -> new SkillEffect(
                SkillEffectCategory.DAMAGE,
                SkillEffectModifier.valueOf("MAX_HP_DAMAGE"),
                SkillEffectTarget.ENEMY,
                100,
                10,
                0
        ));
        assertDoesNotThrow(() -> new SkillEffect(
                SkillEffectCategory.DAMAGE,
                SkillEffectModifier.HP,
                SkillEffectTarget.ENEMY,
                100,
                25,
                0,
                "Reflect Damage"
        ));
    }

    @Test
    void cleanseAndDispelSupportDocumentedAggregateSelectors() {
        for (String selector : new String[]{
                "NEGATIVE_STATUS_CONDITIONS", "STAT_DEBUFFS", "ALL_NEGATIVE_EFFECTS",
                "ATK_BUFF", "DEF_BUFF", "SPD_BUFF", "STAT_BUFFS", "ALL_STAT_BUFFS",
                "POSITIVE_STATUS_CONDITIONS", "ALL_POSITIVE_EFFECTS"
        }) {
            assertDoesNotThrow(() -> SkillEffectModifier.valueOf(selector));
        }
    }
}