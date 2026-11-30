package com.monsterra.battle;

import com.monsterra.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.model.battle.Battle;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.Stats;
import com.monsterra.model.monster.StatusEffect;
import com.monsterra.model.monster.Type;
import com.monsterra.model.player.Team;
import com.monsterra.model.player.Trainer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultTurnOrderResolverTest {

    private Battle createBattle(int playerSpeed, int enemySpeed, Skill playerSkill, Skill enemySkill) {
        Species pSpecies = new Species("p_sp", "PlayerMon", new Stats(100, 50, 50, playerSpeed), List.of(Type.FIRE));
        Species eSpecies = new Species("e_sp", "EnemyMon", new Stats(100, 50, 50, enemySpeed), List.of(Type.WATER));

        Monster pMon = new Monster("p-1", pSpecies, "P1", 10, 0, pSpecies.getBaseStats(), List.of(playerSkill));
        Monster eMon = new Monster("e-1", eSpecies, "E1", 10, 0, eSpecies.getBaseStats(), List.of(enemySkill));

        Trainer player = new Trainer("t-p", "Ash", new Team(List.of(pMon)), null, null, 0, null);
        return Battle.createWildBattle("b-1", player, eMon);
    }

    @Test
    void testSwitchTakesPrecedenceOverSkill() {
        Skill fastSkill = new Skill("quick", "Quick", Type.AIR, 40, 100, 20, 1, "");
        Battle battle = createBattle(30, 100, fastSkill, fastSkill);

        DefaultTurnOrderResolver resolver = new DefaultTurnOrderResolver(new Random(1));
        BattleAction switchAction = BattleAction.createSwitchAction("p-1", "p-2");
        BattleAction enemySkill = BattleAction.createSkillAction("e-1", "p-1", "quick");

        assertTrue(resolver.isPlayerFirst(battle, switchAction, enemySkill));
    }

    @Test
    void testHigherSkillPriorityGoesBeforeHigherSpeed() {
        Skill prioritySkill = new Skill("quick_strike", "Quick Strike", Type.AIR, 40, 100, 20, 1, "");
        Skill normalSkill = new Skill("slash", "Slash", Type.FIRE, 70, 100, 15, 0, "");
        Battle battle = createBattle(20, 120, prioritySkill, normalSkill);

        DefaultTurnOrderResolver resolver = new DefaultTurnOrderResolver(new Random(1));
        BattleAction pAction = BattleAction.createSkillAction("p-1", "e-1", "quick_strike");
        BattleAction eAction = BattleAction.createSkillAction("e-1", "p-1", "slash");

        assertTrue(resolver.isPlayerFirst(battle, pAction, eAction));
    }

    @Test
    void testParalysisHalvesEffectiveSpeed() {
        Skill normalSkill = new Skill("hit", "Hit", Type.FIRE, 40, 100, 20, 0, "");
        Battle battle = createBattle(80, 60, normalSkill, normalSkill);

        DefaultTurnOrderResolver resolver = new DefaultTurnOrderResolver(new Random(1));
        BattleAction pAction = BattleAction.createSkillAction("p-1", "e-1", "hit");
        BattleAction eAction = BattleAction.createSkillAction("e-1", "p-1", "hit");

        assertTrue(resolver.isPlayerFirst(battle, pAction, eAction));

        // After paralysis, player speed drops from 80 to 40 (< 60)
        battle.getPlayerActiveMonster().setStatusEffect(StatusEffect.PARALYSIS);
        assertFalse(resolver.isPlayerFirst(battle, pAction, eAction));
    }
}
