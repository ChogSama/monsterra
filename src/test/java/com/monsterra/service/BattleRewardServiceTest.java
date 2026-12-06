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
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Trainer;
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
                new DefaultProgressionService(), SpeciesRegistry.empty()));
    }

    @Test
    void wildVictoryAwardsExpOnlyToParticipants() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-1", player, wild);
        BattleResult result = win(List.of(skillEvent(active, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertTrue(reward.isRewarded());
        assertFalse(reward.isAlreadyProcessed());
        assertEquals(50, reward.getExperienceAwarded());
        assertEquals(0, reward.getMoneyAwarded());
        assertEquals(50, active.getExperience());
        assertEquals(0, benched.getExperience());
        assertEquals(1, reward.getRecipients().size());
        assertEquals(0, player.getMoney());
    }

    @Test
    void trainerVictorySplitsExpAcrossParticipantsAndAwardsMoney() {
        Trainer enemy = new Trainer("e-1", "Gary");
        enemy.getTeam().addMonster(new Monster("e-m-1", species, 10));
        Battle battle = Battle.createTrainerBattle("b-2", BattleType.TRAINER, player, enemy);
        BattleResult result = win(List.of(skillEvent(active, enemy.getTeam().getActiveMonster()),
                skillEvent(benched, enemy.getTeam().getActiveMonster())));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertEquals(150, reward.getExperienceAwarded());
        assertEquals(75, active.getExperience());
        assertEquals(75, benched.getExperience());
        assertEquals(200, reward.getMoneyAwarded());
        assertEquals(200, player.getMoney());
        assertEquals(2, reward.getRecipients().size());
    }

    @Test
    void distributesIntegerRemainderToFirstParticipant() {
        Monster third = new Monster("m-3", species, 5);
        player.getTeam().addMonster(third);
        Monster wild = new Monster("w-1", species, 7);
        Battle battle = Battle.createWildBattle("b-3", player, wild);
        BattleResult result = win(List.of(
                skillEvent(active, wild),
                skillEvent(benched, wild),
                skillEvent(third, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertEquals(70, reward.getExperienceAwarded());
        assertEquals(24, active.getExperience());
        assertEquals(23, benched.getExperience());
        assertEquals(23, third.getExperience());
    }

    @Test
    void appliesLevelUpsAndReportsThem() {
        active.setLevel(1);
        Monster wild = new Monster("w-1", species, 20);
        Battle battle = Battle.createWildBattle("b-4", player, wild);
        BattleResult result = win(List.of(skillEvent(active, wild)));

        RewardResult reward = rewardService.processBattleRewards(battle, result);

        assertEquals(200, reward.getExperienceAwarded());
        assertEquals(2, active.getLevel());
        assertEquals(100, active.getExperience());
        assertEquals(1, reward.getLevelUps(active.getId()).size());
        assertTrue(reward.getLevelUps(benched.getId()).isEmpty());
    }

    @Test
    void rewardsAreIdempotentPerBattleId() {
        Monster wild = new Monster("w-1", species, 5);
        Battle battle = Battle.createWildBattle("b-5", player, wild);
        BattleResult result = win(List.of(skillEvent(active, wild)));

        RewardResult first = rewardService.processBattleRewards(battle, result);
        RewardResult second = rewardService.processBattleRewards(battle, result);

        assertTrue(first.isRewarded());
        assertTrue(second.isAlreadyProcessed());
        assertFalse(second.isRewarded());
        assertEquals(50, active.getExperience());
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
    void battleTypeMultipliersAreApplied() {
        assertEquals(50, BattleRewardRules.calculateExperience(BattleType.WILD, 5));
        assertEquals(75, BattleRewardRules.calculateExperience(BattleType.TRAINER, 5));
        assertEquals(100, BattleRewardRules.calculateExperience(BattleType.GYM, 5));
        assertEquals(150, BattleRewardRules.calculateExperience(BattleType.BOSS, 5));

        assertEquals(0, BattleRewardRules.calculateMoney(BattleType.WILD, 5));
        assertEquals(100, BattleRewardRules.calculateMoney(BattleType.TRAINER, 5));
        assertEquals(250, BattleRewardRules.calculateMoney(BattleType.GYM, 5));
        assertEquals(500, BattleRewardRules.calculateMoney(BattleType.BOSS, 5));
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
        e1.takeDamage(999);
        e2.takeDamage(999);
        enemy.getTeam().addMonster(e1);
        enemy.getTeam().addMonster(e2);
        Battle battle = Battle.createTrainerBattle("b-9", BattleType.TRAINER, player, enemy);

        RewardResult reward = rewardService.processBattleRewards(battle, win(List.of(skillEvent(active, e1))));

        // (4 * 10 * 1.5) + (6 * 10 * 1.5) = 60 + 90 = 150
        assertEquals(150, reward.getExperienceAwarded());
        assertEquals(150, active.getExperience());
    }

    private static BattleResult win(List<BattleEvent> events) {
        return new BattleResult(BattleState.FINISHED, BattleOutcome.PLAYER_WIN, events);
    }

    private static BattleEvent skillEvent(Monster source, Monster target) {
        return new BattleEvent(BattleEvent.TYPE_SKILL_USED, source.getId(), target.getId(), "Attack");
    }
}
