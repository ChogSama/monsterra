package com.monsterra.battle;

import com.monsterra.domain.mechanic.battle.engine.DefaultBattleActionValidator;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultBattleActionValidatorTest {

    private DefaultBattleActionValidator validator;
    private Skill fireSkill;
    private Skill cooldownSkill;
    private Monster playerMon1;
    private Monster playerMon2;
    private Monster wildMon;
    private Monster enemyMon;
    private Trainer player;
    private Trainer gymLeader;

    @BeforeEach
    void setUp() {
        InMemoryItemResolver itemResolver = new InMemoryItemResolver();
        itemResolver.register(new Item("gym_key", "Gym Key", ItemType.KEY_ITEM, 0));
        itemResolver.register(new Item("pokeball", "Pokeball", ItemType.POKEBALL, 0));
        itemResolver.register(new Item("potion", "Potion", ItemType.POTION, 20));

        validator = new DefaultBattleActionValidator(new BattleRulePolicy(), itemResolver);

        fireSkill = new Skill("ember", "Ember", Type.FIRE, 40, 100, "");
        cooldownSkill = new Skill("burst", "Burst", Type.FIRE, 80, 100, "",
                com.monsterra.domain.model.monster.SkillSlot.SIGNATURE_SKILL,
                com.monsterra.domain.model.monster.SkillCategory.ATTACK, 2);
        cooldownSkill.setCooldown(1);

        Species spFire = new Species("sp_fire", "Flametail", new Stats(100, 60, 50, 60), List.of(Type.FIRE));
        Species spWater = new Species("sp_water", "Aquafin", new Stats(100, 50, 60, 50), List.of(Type.WATER));

        playerMon1 = new Monster("p-1", spFire, "P1", 10, 0, spFire.getBaseStats(), List.of(fireSkill, cooldownSkill));
        playerMon2 = new Monster("p-2", spWater, "P2", 10, 0, spWater.getBaseStats(), List.of(
                new Skill("splash_hit", "Water Jet", Type.WATER, 40, 100, "")
        ));
        wildMon = new Monster("w-1", spWater, "Wild", 8, 0, spWater.getBaseStats(), List.of(
                new Skill("tackle", "Aqua Bite", Type.WATER, 35, 100, "")
        ));
        enemyMon = new Monster("e-1", spWater, "GymMon", 12, 0, spWater.getBaseStats(), List.of(
                new Skill("tackle", "Aqua Bite", Type.WATER, 35, 100, "")
        ));

        Inventory inv = new Inventory();
        inv.addItem("potion", 2);
        inv.addItem("pokeball", 3);
        inv.addItem("gym_key", 1);

        player = new Trainer("tr-p", "Player", new Team(List.of(playerMon1, playerMon2)), null, inv, 100, null);
        gymLeader = new Trainer("tr-g", "Leader", new Team(List.of(enemyMon)), null, new Inventory(), 500, null);
    }

    @Test
    void testWildVsGymEscapeAndCapturePolicy() {
        Battle wildBattle = Battle.createWildBattle("b-wild", player, wildMon);
        Battle gymBattle = Battle.createTrainerBattle("b-gym", BattleType.GYM, player, gymLeader);

        BattleAction escape = BattleAction.createEscapeAction("p-1");
        BattleAction capture = BattleAction.createCatchAction("p-1", "w-1", "pokeball");
        BattleAction captureGym = BattleAction.createCatchAction("p-1", "e-1", "pokeball");

        assertTrue(validator.isValid(wildBattle, escape));
        assertTrue(validator.isValid(wildBattle, capture));

        assertFalse(validator.isValid(gymBattle, escape));
        assertFalse(validator.isValid(gymBattle, captureGym));
    }

    @Test
    void testBossEscapeIsNotAllowed() {
        Battle bossBattle = Battle.createTrainerBattle("b-boss", BattleType.BOSS, player, gymLeader);
        BattleAction escape = BattleAction.createEscapeAction("p-1");

        assertFalse(validator.isValid(bossBattle, escape));

        DefaultBattleActionValidator permissiveValidator = new DefaultBattleActionValidator(
                new BattleRulePolicy(true, true),
                new InMemoryItemResolver()
        );
        assertFalse(permissiveValidator.isValid(bossBattle, escape));
    }

    @Test
    void testSkillCooldownAndSwitchValidation() {
        Battle wildBattle = Battle.createWildBattle("b-wild", player, wildMon);

        assertTrue(validator.isValid(wildBattle, BattleAction.createSkillAction("p-1", "w-1", "ember")));
        assertFalse(validator.isValid(wildBattle, BattleAction.createSkillAction("p-1", "w-1", "burst")));
        assertFalse(validator.isValid(wildBattle, BattleAction.createSwitchAction("p-1", "p-1")));
        assertTrue(validator.isValid(wildBattle, BattleAction.createSwitchAction("p-1", "p-2")));

        // IT-16: Cannot switch to fainted monster
        wildBattle.getPlayerBattleTeam().findMonsterById(playerMon2.getId()).orElseThrow().takeDamage(1000);
        assertFalse(validator.isValid(wildBattle, BattleAction.createSwitchAction("p-1", "p-2")));
    }

    @Test
    void healingItemsCanBeUsedInBattleOnlyWhenTheyHelp() {
        Battle wildBattle = Battle.createWildBattle("b-wild", player, wildMon);
        BattleAction potion = BattleAction.createItemAction("p-1", "p-1", "potion");

        assertFalse(validator.isValid(wildBattle, potion), "full HP: nothing to heal");
        wildBattle.getPlayerActiveMonster().takeDamage(10);
        assertTrue(validator.isValid(wildBattle, potion));
        assertFalse(validator.isValid(wildBattle, BattleAction.createItemAction("p-1", "p-1", "gym_key")));
    }

    @Test
    void testForcedSwitchOnlyPermitsSwitchWhenActiveMonsterFainted() {
        Battle wildBattle = Battle.createWildBattle("b-wild", player, wildMon);
        wildBattle.getPlayerActiveMonster().takeDamage(1000);

        assertFalse(validator.isValid(wildBattle, BattleAction.createSkillAction("p-1", "w-1", "ember")));
        assertFalse(validator.isValid(wildBattle, BattleAction.createEscapeAction("p-1")));
        assertFalse(validator.isValid(wildBattle, BattleAction.createCatchAction("p-1", "w-1", "pokeball")));
        assertTrue(validator.isValid(wildBattle, BattleAction.createSwitchAction("p-1", "p-2")));
    }
}
