package com.monsterra.application.usecase;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.model.world.BossDefinition;
import com.monsterra.domain.model.world.GymDefinition;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;
import com.monsterra.infra.loader.JsonGameCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Gym, Badge, Boss, and Region progression rules (backlog X03/X04).
 */
class GymProgressionUseCaseTest {

    private GameCatalog catalog;
    private MonsterFactory monsterFactory;
    private GymProgressionUseCase useCase;

    @BeforeEach
    void setUp() {
        catalog = JsonGameCatalog.loadDefault();
        DefaultProgressionService progression = new DefaultProgressionService();
        monsterFactory = new MonsterFactory(progression);
        useCase = new GymProgressionUseCase(catalog, monsterFactory);
    }

    @Test
    void catalogExposesValidatedGymsBossesAndRegions() {
        assertEquals(3, catalog.getAllGyms().size());
        assertEquals(2, catalog.getAllBosses().size());
        assertEquals(2, catalog.getAllRegions().size());

        for (GymDefinition gym : catalog.getAllGyms()) {
            assertTrue(catalog.findRegionById(gym.getRegionId()).isPresent());
            assertTrue(catalog.findAreaById(gym.getAreaId()).isPresent());
            assertFalse(gym.getTeam().isEmpty());
            assertNotNull(gym.getBadge());
        }
        for (BossDefinition boss : catalog.getAllBosses()) {
            assertTrue(catalog.findRegionById(boss.getRegionId()).isPresent());
            assertTrue(catalog.findAreaById(boss.getAreaId()).isPresent());
            assertFalse(boss.getTeam().isEmpty());
        }
    }

    @Test
    void gymAccessRequiresLevelBadgesAndUnlockedRegion() {
        GameState state = newGame();

        assertTrue(useCase.getGymStatus(state, "gym_verdant").eligible());

        // Level 5 is below the Whisper Gym's Lv.7 gate, so the level reason comes first.
        state.getTrainer().getTeam().getActiveMonster().setLevel(10);

        GymProgressionUseCase.GymStatus whisper = useCase.getGymStatus(state, "gym_whisper");
        assertFalse(whisper.eligible());
        assertTrue(whisper.reason().contains("Verdant Badge"));

        GymProgressionUseCase.GymStatus highland = useCase.getGymStatus(state, "gym_highland");
        assertFalse(highland.eligible());

        state.getTrainer().addBadge("badge_verdant");
        state.getTrainer().addBadge("badge_whisper");
        state.getWorldProgress().unlockRegion("region_highland_reach");
        state.getWorldProgress().unlockArea("area_highland_pass");

        assertTrue(useCase.getGymStatus(state, "gym_highland").eligible());
    }

    @Test
    void gymVictoryAwardsBadgeRecordsProgressAndIsIdempotent() {
        GameState state = newGame();

        GymProgressionUseCase.ProgressionOutcome first = useCase.completeGym(state, "gym_verdant");
        assertTrue(first.newlyCompleted());
        assertTrue(state.getTrainer().hasBadge("badge_verdant"));
        assertTrue(state.getWorldProgress().isGymDefeated("gym_verdant"));
        assertEquals(1, state.getWorldProgress().getStoryStep());

        GymProgressionUseCase.ProgressionOutcome second = useCase.completeGym(state, "gym_verdant");
        assertFalse(second.newlyCompleted());
        assertEquals(1, state.getTrainer().getBadges().size());
        assertEquals(1, state.getWorldProgress().getStoryStep());
    }

    @Test
    void bossRequiresAllRegionBadgesThenUnlocksNextRegionAndAreas() {
        GameState state = newGame();

        GymProgressionUseCase.BossStatus locked = useCase.getBossStatus(state, "boss_valley_warden");
        assertFalse(locked.eligible());
        assertTrue(locked.reason().contains("Gym"));

        // Accessible before the Gyms are cleared, but victory still requires the badge set.
        useCase.completeGym(state, "gym_verdant");
        useCase.completeGym(state, "gym_whisper");

        GymProgressionUseCase.BossStatus unlocked = useCase.getBossStatus(state, "boss_valley_warden");
        assertTrue(unlocked.eligible(), unlocked.reason());

        GymProgressionUseCase.ProgressionOutcome outcome = useCase.completeBoss(state, "boss_valley_warden");
        assertTrue(outcome.newlyCompleted());
        assertTrue(state.getWorldProgress().isBossDefeated("boss_valley_warden"));
        assertTrue(state.getWorldProgress().isRegionUnlocked("region_highland_reach"));
        assertTrue(state.getWorldProgress().isAreaUnlocked("area_highland_pass"));
        assertTrue(state.getWorldProgress().isAreaUnlocked("area_highland_peak"));
        assertTrue(outcome.unlockedRegions().contains("region_highland_reach"));
        assertFalse(state.getWorldProgress().isGameCompleted());
    }

    @Test
    void finalBossCompletesGameAndUnlocksPostGameArea() {
        GameState state = newGame();
        useCase.completeGym(state, "gym_verdant");
        useCase.completeGym(state, "gym_whisper");
        useCase.completeBoss(state, "boss_valley_warden");

        state.getTrainer().addBadge("badge_highland");
        state.getWorldProgress().recordGymDefeated("gym_highland");
        state.getWorldProgress().unlockArea("area_highland_peak");

        assertTrue(useCase.getBossStatus(state, "boss_skyfall_tyrant").eligible());

        GymProgressionUseCase.ProgressionOutcome outcome = useCase.completeBoss(state, "boss_skyfall_tyrant");
        assertTrue(outcome.newlyCompleted());
        assertTrue(state.getWorldProgress().isGameCompleted());
        assertTrue(state.getWorldProgress().isAreaUnlocked("area_skyfall_summit"));
    }

    @Test
    void curatedEnemyTeamsAreBuiltFromCatalogBlueprints() {
        Trainer gymEnemy = useCase.createGymEnemy(catalog.findGymById("gym_verdant").orElseThrow());
        assertEquals("Fern", gymEnemy.getName());
        assertEquals(3, gymEnemy.getTeam().size());
        assertEquals("sp_hedgemoss", gymEnemy.getTeam().getMembers().get(0).getSpecies().getId());
        assertEquals(6, gymEnemy.getTeam().getMembers().get(0).getLevel());
        assertEquals(8, gymEnemy.getTeam().getMembers().get(2).getLevel());

        Trainer nyx = useCase.createGymEnemy(catalog.findGymById("gym_whisper").orElseThrow());
        assertEquals(4, nyx.getTeam().size());
        assertTrue(nyx.getTeam().getMembers().stream().allMatch(m -> m.getTypes().stream()
                .anyMatch(t -> t == com.monsterra.domain.model.monster.Type.DARK
                        || t == com.monsterra.domain.model.monster.Type.EARTH)));

        Trainer bossEnemy = useCase.createBossEnemy(catalog.findBossById("boss_valley_warden").orElseThrow());
        assertEquals("Valley Warden", bossEnemy.getName());
        assertEquals(4, bossEnemy.getTeam().size());
        assertEquals(10, bossEnemy.getTeam().getMembers().getFirst().getLevel());
        assertEquals(11, bossEnemy.getTeam().getMembers().getLast().getLevel());
    }

    private GameState newGame() {
        Trainer trainer = new Trainer("t-hero", "Hero");
        Species starterSpecies = catalog.getSpeciesRegistry().findById("sp_pyrodillo").orElseThrow();
        Monster starter = monsterFactory.createMonster(starterSpecies, 5);
        trainer.getTeam().addMonster(starter);
        trainer.addMonsterToCollection(starter);

        WorldProgress world = new WorldProgress("area_starter");
        world.unlockArea("area_verdant_trail");
        world.unlockArea("area_whispering_woods");
        world.unlockRegion("region_starter_valley");
        return new GameState(trainer, trainer.getInventory(), world, new GameSettings(), 0);
    }
}
