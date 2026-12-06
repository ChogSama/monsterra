package com.monsterra.service;

import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.application.usecase.RewardResult;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.reward.BattleRewardRules;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleState;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Tier;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.item.Inventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleRewardServiceTest {

    private Species species;
    private Trainer player;
    private Monster active;
    private Monster benched;
    private BattleRewardUseCase rewardService;

    @BeforeEach
    void setUp() {
        species = new Species("sp-1", "Testmon", new Stats(100, 50, 40, 60), List.of(Type.FIRE));
        player = new Trainer("p-1", "Ash");
        active = new Monster("m-1", species, 5);
        benched = new Monster("m-2", species, 5);
        player.getTeam().addMonster(active);
        player.getTeam().addMonster(benched);
        rewardService = new BattleRewardUseCase(new ProgressionUseCase(
                new DefaultProgressionService()));
    }

    @Test
    void wildVictoryAwardsCandyWithoutApplyingExperienceToMonsters() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-1", player, wild);
        battle.getWildMonster().setCurrentHp(0);
        BattleResult result = win(List.of(skillEvent(active, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertTrue(reward.isRewarded());
        assertFalse(reward.isAlreadyProcessed());
        assertEquals(120, reward.getExperienceAwarded());
        assertEquals(1, reward.getExperienceCandiesAwarded());
        assertEquals(1, player.getInventory().getItemCount(BattleRewardUseCase.EXP_CANDY_ITEM_ID));
        assertEquals(0, reward.getMoneyAwarded());
        assertEquals(0, active.getExperience());
        assertEquals(0, benched.getExperience());
        assertTrue(reward.getRecipients().isEmpty());
        assertEquals(0, player.getMoney());
    }

    @Test
    void wildVictoryAwardsTypeStoneOnlyAfterUnlock() {
        Monster wild = new Monster("w-stone", species, 5);
        Battle battle = Battle.createWildBattle("b-stone", player, wild);
        battle.getWildMonster().setCurrentHp(0);

        RewardResult lockedReward = rewardService.processBattleRewards(battle, win(List.of(skillEvent(active, wild))));

        assertEquals(0, player.getInventory().getItemCount("fire_stone"));
        assertTrue(lockedReward.getTypeStonesAwarded().isEmpty());

        Monster unlockedWild = new Monster("w-stone-unlocked", species, 5);
        Battle unlockedBattle = Battle.createWildBattle("b-stone-unlocked", player, unlockedWild);
        unlockedBattle.getWildMonster().setCurrentHp(0);
        RewardResult unlockedReward = rewardService.processBattleRewards(
                unlockedBattle,
                win(List.of(skillEvent(active, unlockedWild))),
                true);

        assertEquals(1, player.getInventory().getItemCount("fire_stone"));
        assertEquals(1, unlockedReward.getTypeStonesAwarded().get(Type.FIRE));
    }

    @Test
    void npcEscapePenaltyUsesCeilingAndIsIdempotent() {
        player.setMoney(101);
        Battle battle = Battle.createTrainerBattle("b-escape-penalty", BattleType.TRAINER, player,
                new Trainer("npc", "NPC"));
        BattleResult escaped = new BattleResult(BattleState.FINISHED, BattleOutcome.ESCAPED, List.of());

        rewardService.applyOutcomePenalties(battle, escaped);
        rewardService.applyOutcomePenalties(battle, escaped);

        assertEquals(95, player.getMoney());
    }

    @Test
    void gymDefeatDeductsPhaseExperienceAndRespectsAscensionLevelFloor() {
        active.setExperience(100);
        benched.setExperience(100);
        Monster ascended = new Monster("m-a1", species, "Ascended", 20, 100,
                species.getBaseStats(), List.of(), 1);
        Team team = new Team(List.of(active, benched, ascended));
        Trainer gymPlayer = new Trainer("gym-player", "Ash", team, List.of(active, benched, ascended),
                new Inventory(), 101, List.of());
        Battle battle = Battle.createTrainerBattle("b-gym-penalty", BattleType.GYM, gymPlayer,
                new Trainer("gym", "Leader"));
        BattleResult defeat = new BattleResult(BattleState.FINISHED, BattleOutcome.PLAYER_LOSE, List.of());

        rewardService.applyOutcomePenalties(battle, defeat);

        assertEquals(80, gymPlayer.getMoney());
        assertEquals(1, active.getLevel());
        assertEquals(0, active.getExperience());
        assertEquals(1, benched.getLevel());
        assertEquals(20, ascended.getLevel());
        assertEquals(1, ascended.getAscensionPhase());
        assertEquals(0, ascended.getExperience());
    }

    @Test
    void captureEventDoesNotGrantVictoryRewardsEvenWithLegacyVictoryOutcome() {
        Monster wild = new Monster("w-captured", species, 5);
        Battle battle = Battle.createWildBattle("b-captured", player, wild);
        BattleResult capture = win(List.of(
                new BattleEvent(BattleEvent.TYPE_MONSTER_CAPTURED, active.getId(), wild.getId(), "Captured")));

        RewardResult reward = rewardService.processBattleRewards(battle, capture);

        assertFalse(reward.isRewarded());
        assertEquals(0, player.getInventory().getItemCount("exp_candy"));
        assertEquals(0, active.getExperience());
    }

    @Test
    void trainerVictoryRewardsOnlyEachDefeatedEnemy() {
        Trainer enemy = new Trainer("e-1", "Gary");
        Species eliteSpecies = new Species(
                "elite-sp", "Elite", species.getBaseStats(), List.of(Type.FIRE), List.of(), "", Tier.ELITE);
        Monster defeated = new Monster("e-m-1", eliteSpecies, 10);
        enemy.getTeam().addMonster(defeated);
        enemy.getTeam().addMonster(new Monster("e-m-2", species, 20));
        Battle battle = Battle.createTrainerBattle("b-2", BattleType.TRAINER, player, enemy);
        battle.getEnemyBattleTeam().findMonsterById(defeated.getId()).orElseThrow().setCurrentHp(0);
        BattleResult result = win(List.of(skillEvent(active, defeated)));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertEquals(174, reward.getExperienceAwarded());
        assertEquals(1, reward.getExperienceCandiesAwarded());
        assertEquals(0, active.getExperience());
        assertEquals(0, benched.getExperience());
        assertEquals(174, reward.getMoneyAwarded());
        assertEquals(174, player.getMoney());
        assertTrue(reward.getRecipients().isEmpty());
    }

    @Test
    void minimumOneCandyIsAwardedForYieldBelowOneThousand() {
        Monster wild = new Monster("w-small-yield", species, 1);
        Battle battle = Battle.createWildBattle("b-small-yield", player, wild);
        battle.getWildMonster().setCurrentHp(0);

        RewardResult reward = rewardService.processBattleRewards(battle, win(List.of(skillEvent(active, wild))));

        assertEquals(100, reward.getExperienceAwarded());
        assertEquals(1, reward.getExperienceCandiesAwarded());
        assertEquals(1, player.getInventory().getItemCount(BattleRewardUseCase.EXP_CANDY_ITEM_ID));
        assertEquals(5, active.getLevel());
        assertEquals(0, active.getExperience());
    }

    @Test
    void rewardsAreIdempotentPerBattleId() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-5", player, wild);
        battle.getWildMonster().setCurrentHp(0);
        BattleResult result = win(List.of(skillEvent(active, wild)));

        RewardResult first = rewardService.processBattleRewards(battle, result);
        RewardResult second = rewardService.processBattleRewards(battle, result);

        assertTrue(first.isRewarded());
        assertTrue(second.isAlreadyProcessed());
        assertFalse(second.isRewarded());
        assertEquals(1, player.getInventory().getItemCount(BattleRewardUseCase.EXP_CANDY_ITEM_ID));
        assertEquals(0, active.getExperience());
        assertTrue(rewardService.isBattleProcessed("b-5"));
    }

    @Test
    void defeatGrantsNoRewardsAndDoesNotConsumeTheBattle() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-6", player, wild);
        BattleResult defeat = new BattleResult(BattleState.FINISHED, BattleOutcome.PLAYER_LOSE,
                List.of(skillEvent(active, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, defeat);

        assertFalse(reward.isRewarded());
        assertEquals(0, active.getExperience());
        assertEquals(0, player.getMoney());
        assertFalse(rewardService.isBattleProcessed("b-6"));
    }

    @Test
    void ongoingBattleGrantsNoRewards() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-7", player, wild);
        BattleResult ongoing = new BattleResult(BattleState.PLAYER_TURN, BattleOutcome.ONGOING,
                List.of(skillEvent(active, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, ongoing);

        assertFalse(reward.isRewarded());
        assertEquals(0, active.getExperience());
    }

    @Test
    void yieldAndGoldUseTierAndLevelMultipliers() {
        assertEquals(120, BattleRewardRules.calculateExperienceYield(Tier.COMMON, 5));
        assertEquals(144, BattleRewardRules.calculateExperienceYield(Tier.ELITE, 5));
        assertEquals(217, BattleRewardRules.calculateExperienceYield(Tier.EPIC, 10));

        assertEquals(0, BattleRewardRules.calculateMoney(BattleType.WILD, Tier.COMMON, 5));
        assertEquals(120, BattleRewardRules.calculateMoney(BattleType.TRAINER, Tier.COMMON, 5));
        assertEquals(174, BattleRewardRules.calculateMoney(BattleType.GYM, Tier.ELITE, 10));
        assertEquals(1, BattleRewardRules.calculateExperienceCandies(999));
        assertEquals(2, BattleRewardRules.calculateExperienceCandies(2_000));
    }

    @Test
    void captureAndEscapeGrantNoVictoryRewards() {
        Monster wild = new Monster("w-1", species, 8);
        Battle battle = Battle.createWildBattle("b-8", player, wild);

        RewardResult captured = rewardService.processBattleRewards(
                battle,
                new BattleResult(BattleState.FINISHED, BattleOutcome.CAPTURED, List.of(skillEvent(active, wild)))
        );
        RewardResult escaped = rewardService.processBattleRewards(
                battle,
                new BattleResult(BattleState.FINISHED, BattleOutcome.ESCAPED, List.of(skillEvent(active, wild)))
        );

        assertFalse(captured.isRewarded());
        assertFalse(escaped.isRewarded());
        assertEquals(0, active.getExperience());
        assertEquals(0, player.getMoney());
    }

    @Test
    void trainerVictorySumsExperienceAcrossDefeatedEnemies() {
        Trainer enemy = new Trainer("e-multi", "Ace");
        Monster e1 = new Monster("e-m-1", species, 4);
        Monster e2 = new Monster("e-m-2", species, 6);
        enemy.getTeam().addMonster(e1);
        enemy.getTeam().addMonster(e2);
        Battle battle = Battle.createTrainerBattle("b-9", BattleType.TRAINER, player, enemy);
        battle.getEnemyBattleTeam().findMonsterById(e1.getId()).orElseThrow().setCurrentHp(0);
        battle.getEnemyBattleTeam().findMonsterById(e2.getId()).orElseThrow().setCurrentHp(0);

        RewardResult reward = rewardService.processBattleRewards(battle, win(List.of(skillEvent(active, e1))));

        // Lv.4 COMMON (114) + Lv.6 COMMON (125) = 239 EXP Yield -> 1 EXP Candy, 239 Gold
        assertEquals(239, reward.getExperienceAwarded());
        assertEquals(1, reward.getExperienceCandiesAwarded());
        assertEquals(239, reward.getMoneyAwarded());
        assertEquals(0, active.getExperience());
    }

    private static BattleResult win(List<BattleEvent> events) {
        return new BattleResult(BattleState.FINISHED, BattleOutcome.PLAYER_WIN, events);
    }

    private static BattleEvent skillEvent(Monster source, Monster target) {
        return new BattleEvent(BattleEvent.TYPE_SKILL_USED, source.getId(), target.getId(), "Attack");
    }
}
