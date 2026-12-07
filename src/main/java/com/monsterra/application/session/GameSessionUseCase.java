package com.monsterra.application.session;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.port.SavePort;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.CollectionService;
import com.monsterra.application.usecase.EncounterService;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.application.usecase.RewardResult;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.exception.PersistenceException;
import com.monsterra.domain.mechanic.battle.ai.BattleAI;
import com.monsterra.domain.mechanic.battle.ai.BattleAIFactory;
import com.monsterra.domain.mechanic.battle.ai.BattleSnapshot;
import com.monsterra.domain.mechanic.battle.ai.Difficulty;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.progression.AscensionResult;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.model.world.AreaDefinition;
import com.monsterra.domain.model.world.RegionDefinition;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Central application service orchestrating the MONSTERRA core gameplay loop:
 * New Game, Continue, Area Exploration, Wild Encounters, Battle Turns, Rewards, Ascension, and Save/Load.
 *
 * <p>Strictly independent of JavaFX and direct database details.</p>
 */
public class GameSessionUseCase {

    public static final int STARTING_MONEY = 500;
    public static final int STARTER_LEVEL = 5;
    private boolean starterPending;
    public static final String STARTER_AREA_ID = "area_starter";

    public record ExploreResult(boolean encounterTriggered, AreaDefinition area, Battle battle, String message) {
    }

    public record TurnOutcome(
            BattleResult battleResult,
            RewardResult rewardResult,
            List<Monster> ascensionEligibleMonsters,
            boolean captured,
            boolean recoveredFromDefeat,
            GymProgressionUseCase.ProgressionOutcome progressionOutcome,
            ApplicationState applicationState
    ) {
    }

    public record PartyMemberOption(
            String monsterId,
            String name,
            String speciesId,
            String primaryType,
            int level,
            int hp,
            int maxHp,
            StatusEffect statusEffect,
            boolean active,
            boolean fainted,
            boolean switchable
    ) {
    }

    public record BattleItemOption(
            String itemId,
            String displayName,
            ItemType itemType,
            int quantity,
            boolean targetsOpponent,
            String description
    ) {
    }

    private final GameCatalog catalog;
    private final ProgressionUseCase progressionUseCase;
    private final CollectionService collectionService;
    private final BattleRewardUseCase battleRewardUseCase;
    private final DefaultBattleEngine battleEngine;
    private final BattleAI battleAI;
    private final SavePort savePort;
    private final EncounterService encounterService;
    private final MonsterFactory monsterFactory;
    private final GymProgressionUseCase gymProgressionUseCase;

    private ApplicationState applicationState = ApplicationState.MAIN_MENU;
    private GameState currentGameState;
    private Battle activeBattle;
    private final List<BattleEvent> activeBattleHistory = new ArrayList<>();
    private Difficulty battleDifficultyOverride;
    private String activeSaveSlotId = "default";
    private String activeGymId;
    private String activeBossId;

    public GameSessionUseCase(
            GameCatalog catalog,
            ProgressionUseCase progressionUseCase,
            CollectionService collectionService,
            BattleRewardUseCase battleRewardUseCase,
            DefaultBattleEngine battleEngine,
            BattleAI battleAI,
            SavePort savePort,
            EncounterService encounterService,
            MonsterFactory monsterFactory,
            GymProgressionUseCase gymProgressionUseCase
    ) {
        this.catalog = Objects.requireNonNull(catalog, "GameCatalog cannot be null.");
        this.progressionUseCase = Objects.requireNonNull(progressionUseCase, "ProgressionUseCase cannot be null.");
        this.collectionService = Objects.requireNonNull(collectionService, "CollectionService cannot be null.");
        this.battleRewardUseCase = Objects.requireNonNull(battleRewardUseCase, "BattleRewardUseCase cannot be null.");
        this.battleEngine = Objects.requireNonNull(battleEngine, "BattleEngine cannot be null.");
        this.battleAI = Objects.requireNonNull(battleAI, "BattleAI cannot be null.");
        this.savePort = Objects.requireNonNull(savePort, "SavePort cannot be null.");
        this.encounterService = Objects.requireNonNull(encounterService, "EncounterService cannot be null.");
        this.monsterFactory = Objects.requireNonNull(monsterFactory, "MonsterFactory cannot be null.");
        this.gymProgressionUseCase = Objects.requireNonNull(gymProgressionUseCase, "GymProgressionUseCase cannot be null.");
    }

    public ApplicationState getApplicationState() {
        return applicationState;
    }

    public GameState getCurrentGameState() {
        return currentGameState;
    }

    public Battle getActiveBattle() {
        return activeBattle;
    }

    public GameCatalog getCatalog() {
        return catalog;
    }

    public Difficulty getBattleDifficulty() {
        return battleDifficultyOverride != null ? battleDifficultyOverride : Difficulty.NORMAL;
    }

    public void setBattleDifficulty(Difficulty battleDifficulty) {
        this.battleDifficultyOverride = battleDifficulty;
    }

    public String getActiveSaveSlotId() {
        return activeSaveSlotId;
    }

    public boolean hasSaveData() {
        return savePort.hasSaveData();
    }

    public Optional<SavePort.SaveSummary> getSaveSummary(String saveId) {
        return savePort.getSaveSummary(saveId);
    }

    public void deleteSaveSlot(String saveId) {
        savePort.deleteSave(saveId);
        if (Objects.equals(activeSaveSlotId, saveId)) {
            returnToMainMenu();
        }
    }

    /**
     * Starts a brand-new game session in the default slot.
     */
    public GameState startNewGame(String trainerName, String starterSpeciesId) {
        return startNewGame("default", trainerName, starterSpeciesId);
    }

    /**
     * Starts a brand-new game session with a validated Trainer name, Starter Species, and save slot ID.
     */
    public GameState startNewGame(String saveSlotId, String trainerName, String starterSpeciesId) {
        if (trainerName == null || trainerName.isBlank()) {
            throw new GameException("Trainer name cannot be empty.");
        }
        String trimmedName = trainerName.trim();
        if (trimmedName.length() > 24) {
            throw new GameException("Trainer name cannot exceed 24 characters.");
        }
        String resolvedSlotId = (saveSlotId == null || saveSlotId.isBlank()) ? "default" : saveSlotId.trim();

        Species starterSpecies = catalog.getStarterSpecies().stream()
                .filter(s -> s.getId().equals(starterSpeciesId))
                .findFirst()
                .orElseThrow(() -> new GameException("Invalid starter species: " + starterSpeciesId));

        Trainer trainer = new Trainer("trainer-" + UUID.randomUUID().toString().substring(0, 8), trimmedName);
        trainer.addMoney(STARTING_MONEY);

        Monster starter = monsterFactory.createMonster(starterSpecies, STARTER_LEVEL);
        collectionService.addCapturedMonster(trainer, starter);

        Inventory inventory = trainer.getInventory();
        inventory.addItem("potion", 5);
        inventory.addItem("pokeball", 5);
        inventory.addItem("status_cure", 2);

        WorldProgress worldProgress = new WorldProgress(STARTER_AREA_ID);
        for (AreaDefinition area : catalog.getAllAreas()) {
            if (area.isUnlockedByDefault()) {
                worldProgress.unlockArea(area.getId());
            }
        }
        for (RegionDefinition region : catalog.getAllRegions()) {
            if (region.isUnlockedByDefault()) {
                worldProgress.unlockRegion(region.getId());
            }
        }

        GameState newState = new GameState(
                trainer,
                inventory,
                worldProgress,
                new GameSettings(),
                System.currentTimeMillis()
        );

        savePort.saveGame(resolvedSlotId, newState);

        this.activeSaveSlotId = resolvedSlotId;
        this.currentGameState = newState;
        this.activeBattle = null;
        this.activeBattleHistory.clear();
        this.activeGymId = null;
        this.activeBossId = null;
        this.applicationState = ApplicationState.EXPLORATION;
        this.starterPending = true;
        return newState;
    }

    /** True from a brand-new game until the player picks their partner from the professor. */
    public boolean isStarterPending() {
        return starterPending;
    }

    /** The professor hands over the chosen partner, replacing the placeholder the game started with. */
    public Monster chooseStarter(String starterSpeciesId) {
        if (!starterPending || currentGameState == null) {
            throw new GameException("The starter has already been chosen.");
        }
        Species species = catalog.getStarterSpecies().stream()
                .filter(sp -> sp.getId().equals(starterSpeciesId))
                .findFirst()
                .orElseThrow(() -> new GameException("Invalid starter species: " + starterSpeciesId));
        Trainer trainer = currentGameState.getTrainer();
        for (Monster old : List.copyOf(trainer.getCollection())) {
            trainer.removeMonsterFromCollection(old);
        }
        Monster starter = monsterFactory.createMonster(species, STARTER_LEVEL);
        collectionService.addCapturedMonster(trainer, starter);
        starterPending = false;
        savePort.saveGame(activeSaveSlotId, currentGameState);
        return starter;
    }

    /**
     * Loads an existing saved game into the active session without corrupting the current session on failure.
     */
    public GameState continueGame(String saveId) {
        String resolvedSlotId = (saveId == null || saveId.isBlank()) ? "default" : saveId.trim();
        GameState loaded = savePort.loadGame(resolvedSlotId)
                .orElseThrow(() -> new PersistenceException(
                        "SAVE_NOT_FOUND: No save data found for slot '" + resolvedSlotId + "'."));
        this.activeSaveSlotId = resolvedSlotId;
        this.currentGameState = loaded;
        this.starterPending = false;
        this.activeBattle = null;
        this.activeBattleHistory.clear();
        this.activeGymId = null;
        this.activeBossId = null;
        this.applicationState = ApplicationState.EXPLORATION;
        return loaded;
    }

    /**
     * Moves the player to an unlocked area during exploration.
     */
    public AreaDefinition moveToArea(String areaId) {
        ensureExploring();
        AreaDefinition target = catalog.findAreaById(areaId)
                .orElseThrow(() -> new GameException("Unknown area: " + areaId));
        if (!currentGameState.getWorldProgress().isAreaUnlocked(areaId)) {
            throw new GameException("Area '" + target.getName() + "' is currently locked.");
        }
        currentGameState.getWorldProgress().setCurrentAreaId(areaId);
        return target;
    }

    public AreaDefinition getCurrentArea() {
        ensureSessionActive();
        String areaId = currentGameState.getWorldProgress().getCurrentAreaId();
        return catalog.findAreaById(areaId)
                .orElseThrow(() -> new GameException("Current area not found in catalog: " + areaId));
    }

    /**
     * Explores the current area and potentially triggers a wild Monster encounter.
     */
    public ExploreResult exploreCurrentArea() {
        ensureExploring();
        ensureTeamAbleToBattle();

        AreaDefinition area = getCurrentArea();
        if (!area.supportsWildEncounters()) {
            return new ExploreResult(false, area, null,
                    area.getName() + " is a peaceful safe zone. No wild monsters appeared.");
        }

        return encounterService.tryGenerateWildEncounter(area)
                .map(wild -> {
                    Battle battle = startWildBattle(wild);
                    return new ExploreResult(
                            true,
                            area,
                            battle,
                            "A wild " + wild.getNickname() + " (Lv. " + wild.getLevel() + ") appeared!"
                    );
                })
                .orElseGet(() -> new ExploreResult(
                        false,
                        area,
                        null,
                        "You explored " + area.getName() + ", but no wild monster appeared."
                ));
    }

    /**
     * Starts a Wild Battle spawned from the encounter table matching an overworld area identifier.
     */
    public Battle startWildBattleForOverworldArea(String overworldAreaId) {
        ensureExploring();
        ensureTeamAbleToBattle();

        String mappedAreaId = (overworldAreaId != null && overworldAreaId.toLowerCase().contains("cave"))
                ? "area_whispering_woods"
                : "area_verdant_trail";
        AreaDefinition area = catalog.findAreaById(mappedAreaId)
                .orElseThrow(() -> new GameException("Encounter area not configured: " + mappedAreaId));
        if (currentGameState.getWorldProgress().isAreaUnlocked(area.getId())) {
            currentGameState.getWorldProgress().setCurrentAreaId(area.getId());
        }
        Monster wild = encounterService.spawnWildMonster(area);
        return startWildBattle(wild);
    }

    /**
     * Starts a Wild Battle against the provided wild Monster.
     */
    public Battle startWildBattle(Monster wildMonster) {
        ensureExploring();
        ensureTeamAbleToBattle();
        Objects.requireNonNull(wildMonster, "Wild monster cannot be null.");

        Battle battle = Battle.createWildBattle(
                "battle-" + UUID.randomUUID().toString().substring(0, 8),
                currentGameState.getTrainer(),
                wildMonster
        );
        battleEngine.startBattle(battle);
        this.activeBattle = battle;
        this.activeBattleHistory.clear();
        this.applicationState = ApplicationState.BATTLE;
        return battle;
    }

    /**
     * Starts a Trainer, Gym, or Boss Battle against the given enemy Trainer.
     */
    public Battle startTrainerBattle(BattleType battleType, Trainer enemyTrainer) {
        ensureExploring();
        ensureTeamAbleToBattle();
        if (battleType == null || battleType == BattleType.WILD) {
            throw new GameException("Trainer battle requires TRAINER, GYM, or BOSS battle type.");
        }
        Objects.requireNonNull(enemyTrainer, "Enemy trainer cannot be null.");

        Battle battle = Battle.createTrainerBattle(
                "battle-" + UUID.randomUUID().toString().substring(0, 8),
                battleType,
                currentGameState.getTrainer(),
                enemyTrainer
        );
        battleEngine.startBattle(battle);
        this.activeBattle = battle;
        this.activeBattleHistory.clear();
        this.applicationState = ApplicationState.BATTLE;
        return battle;
    }

    /**
     * Returns the current access status and progress for every configured Gym.
     */
    public List<GymProgressionUseCase.GymStatus> getGymStatuses() {
        ensureSessionActive();
        return gymProgressionUseCase.getGymStatuses(currentGameState);
    }

    /**
     * Returns the access status for one Gym.
     */
    public GymProgressionUseCase.GymStatus getGymStatus(String gymId) {
        ensureSessionActive();
        return gymProgressionUseCase.getGymStatus(currentGameState, gymId);
    }

    /**
     * Returns the current access status for every configured Boss.
     */
    public List<GymProgressionUseCase.BossStatus> getBossStatuses() {
        ensureSessionActive();
        return gymProgressionUseCase.getBossStatuses(currentGameState);
    }

    /**
     * Returns the access status for one Boss.
     */
    public GymProgressionUseCase.BossStatus getBossStatus(String bossId) {
        ensureSessionActive();
        return gymProgressionUseCase.getBossStatus(currentGameState, bossId);
    }

    /**
     * Returns the unlock/completion status for every configured Region.
     */
    public List<GymProgressionUseCase.RegionStatus> getRegionStatuses() {
        ensureSessionActive();
        return gymProgressionUseCase.getRegionStatuses(currentGameState);
    }

    /**
     * Validates Gym access and starts the Gym Battle against the configured Leader team.
     */
    public Battle challengeGym(String gymId) {
        ensureExploring();
        ensureTeamAbleToBattle();
        GymProgressionUseCase.GymStatus status = gymProgressionUseCase.getGymStatus(currentGameState, gymId);
        if (!status.eligible()) {
            throw new GameException(status.reason());
        }
        Trainer enemy = gymProgressionUseCase.createGymEnemy(status.gym());
        Battle battle = startTrainerBattle(BattleType.GYM, enemy);
        this.activeGymId = status.gym().getId();
        this.activeBossId = null;
        return battle;
    }

    /**
     * Validates Boss access and starts the Boss Battle against the configured Boss team.
     */
    public Battle challengeBoss(String bossId) {
        ensureExploring();
        ensureTeamAbleToBattle();
        GymProgressionUseCase.BossStatus status = gymProgressionUseCase.getBossStatus(currentGameState, bossId);
        if (!status.eligible()) {
            throw new GameException(status.reason());
        }
        Trainer enemy = gymProgressionUseCase.createBossEnemy(status.boss());
        Battle battle = startTrainerBattle(BattleType.BOSS, enemy);
        this.activeBossId = status.boss().getId();
        this.activeGymId = null;
        return battle;
    }

    public List<BattleAction> getLegalPlayerActions() {
        if (activeBattle == null || activeBattle.isFinished()) {
            return List.of();
        }
        return battleEngine.getLegalActionProvider().getLegalActionsForPlayer(activeBattle);
    }

    public boolean isForcedSwitchPending() {
        if (activeBattle == null || activeBattle.isFinished()) {
            return false;
        }
        Monster active = activeBattle.getPlayerActiveMonster();
        return active != null && active.isFainted() && isSwitchLegal();
    }

    public boolean isEscapeLegal() {
        return getLegalPlayerActions().stream().anyMatch(a -> a.getType() == ActionType.ESCAPE);
    }

    public boolean isSwitchLegal() {
        return getLegalPlayerActions().stream().anyMatch(a -> a.getType() == ActionType.SWITCH);
    }

    public boolean isBagLegal() {
        return getLegalPlayerActions().stream()
                .anyMatch(a -> a.getType() == ActionType.CATCH || a.getType() == ActionType.ITEM);
    }

    public List<PartyMemberOption> getBattlePartyOptions() {
        if (activeBattle == null) {
            return List.of();
        }
        Monster active = activeBattle.getPlayerActiveMonster();
        List<BattleAction> legalActions = getLegalPlayerActions();
        List<PartyMemberOption> options = new ArrayList<>();
        for (Monster member : activeBattle.getPlayerBattleTeam().getMembers()) {
            boolean isActive = active != null && active.getId().equals(member.getId());
            boolean canSwitch = legalActions.stream()
                    .anyMatch(a -> a.getType() == ActionType.SWITCH && member.getId().equals(a.getTargetMonsterId()));
            options.add(new PartyMemberOption(
                    member.getId(),
                    member.getNickname(),
                    member.getSpecies().getId(),
                    member.getTypes().getFirst().name(),
                    member.getLevel(),
                    member.getCurrentHp(),
                    member.getMaxHp(),
                    member.getStatusEffect(),
                    isActive,
                    member.isFainted(),
                    canSwitch
            ));
        }
        return List.copyOf(options);
    }

    public List<BattleItemOption> getUsableBattleItems() {
        if (activeBattle == null || activeBattle.isFinished()) {
            return List.of();
        }
        List<BattleAction> legalActions = getLegalPlayerActions();
        Inventory inventory = activeBattle.getPlayerTrainer().getInventory();
        Map<String, BattleItemOption> uniqueItems = new LinkedHashMap<>();

        for (BattleAction action : legalActions) {
            if ((action.getType() != ActionType.CATCH && action.getType() != ActionType.ITEM)
                    || action.getItemId() == null) {
                continue;
            }
            if (uniqueItems.containsKey(action.getItemId())) {
                continue;
            }
            Item item = battleEngine.getItemResolver().findById(action.getItemId()).orElse(null);
            if (item == null) {
                continue;
            }
            boolean targetsOpponent = item.getType() == ItemType.POKEBALL;
            uniqueItems.put(item.getId(), new BattleItemOption(
                    item.getId(),
                    item.getName(),
                    item.getType(),
                    inventory.getItemCount(item.getId()),
                    targetsOpponent,
                    item.getDescription()
            ));
        }
        return List.copyOf(uniqueItems.values());
    }

    public double getLeadHealthRatio() {
        if (currentGameState == null) {
            return 1.0;
        }
        Monster lead = currentGameState.getTrainer().getTeam().getActiveMonster();
        if (lead == null || lead.getMaxHp() <= 0) {
            return 1.0;
        }
        return Math.clamp((double) lead.getCurrentHp() / lead.getMaxHp(), 0.0, 1.0);
    }

    public Monster getLeadMonster() {
        if (currentGameState == null) {
            return null;
        }
        return currentGameState.getTrainer().getTeam().getActiveMonster();
    }

    /**
     * Executes one battle turn using the player's action and an AI-selected opponent action.
     */
    public TurnOutcome executeBattleTurn(BattleAction playerAction) {
        if (applicationState != ApplicationState.BATTLE || activeBattle == null) {
            throw new GameException("No active battle is currently running.");
        }

        Battle battle = activeBattle;
        BattleAction enemyAction = chooseEnemyActionIfNeeded(battle, playerAction);
        BattleResult result = battleEngine.resolveTurn(battle, playerAction, enemyAction);
        activeBattleHistory.addAll(result.getEvents());

        if (!result.isFinished()) {
            return new TurnOutcome(result, null, List.of(), false, false, null, applicationState);
        }

        BattleResult fullBattleResult = battleEngine.getBattleResult(battle);
        boolean captured = result.getOutcome() == BattleOutcome.CAPTURED
                || fullBattleResult.getEvents().stream()
                        .anyMatch(e -> BattleEvent.TYPE_MONSTER_CAPTURED.equals(e.getEventType()));

        RewardResult rewardResult = null;
        List<Monster> ascensionEligible = Collections.emptyList();
        boolean recoveredFromDefeat = false;
        GymProgressionUseCase.ProgressionOutcome progressionOutcome = null;

        // HP lost in the battle stays lost: carry the battle copies' HP back to the real team
        for (Monster copy : battle.getPlayerBattleTeam().getMembers()) {
            currentGameState.getTrainer().getTeam().findMonsterById(copy.getId())
                    .ifPresent(real -> real.syncFromBattle(copy));
        }
        battleRewardUseCase.applyOutcomePenalties(battle, fullBattleResult);
        if (result.getOutcome() == BattleOutcome.PLAYER_WIN) {
            rewardResult = battleRewardUseCase.processBattleRewards(
                    battle,
                    fullBattleResult,
                    currentGameState.getWorldProgress().getStoryStep() > 0);
            ascensionEligible = findAscensionEligibleTeamMonsters();
            if (activeGymId != null) {
                progressionOutcome = gymProgressionUseCase.completeGym(currentGameState, activeGymId);
            } else if (activeBossId != null) {
                progressionOutcome = gymProgressionUseCase.completeBoss(currentGameState, activeBossId);
            }
        } else if (result.getOutcome() == BattleOutcome.PLAYER_LOSE) {
            applyDefeatRecovery();
            recoveredFromDefeat = true;
        }

        battleEngine.releaseBattleSession(battle.getId());
        this.activeBattle = null;
        this.activeGymId = null;
        this.activeBossId = null;
        this.applicationState = ApplicationState.EXPLORATION;

        if (currentGameState.getSettings().isAutoSaveEnabled()) {
            savePort.saveGame(activeSaveSlotId, currentGameState);
        }

        return new TurnOutcome(result, rewardResult, ascensionEligible, captured, recoveredFromDefeat,
                progressionOutcome, applicationState);
    }

    private BattleAction chooseEnemyActionIfNeeded(Battle battle, BattleAction playerAction) {
        boolean forcedPlayerSwitch = battle.getPlayerActiveMonster() != null
                && battle.getPlayerActiveMonster().isFainted()
                && playerAction != null
                && playerAction.getType() == ActionType.SWITCH;
        if (forcedPlayerSwitch) {
            return null;
        }

        List<BattleAction> legalEnemy = battleEngine.getLegalActionProvider().getLegalActionsForEnemy(battle);
        if (legalEnemy.isEmpty()) {
            return null;
        }

        BattleSnapshot snapshot = BattleSnapshot.fromBattle(battle, legalEnemy, activeBattleHistory);
        BattleAI effectiveAi = battleDifficultyOverride != null
                ? BattleAIFactory.forDifficulty(battleDifficultyOverride)
                : battleAI;
        return effectiveAi.chooseAction(snapshot);
    }

    private List<Monster> findAscensionEligibleTeamMonsters() {
        List<Monster> result = new ArrayList<>();
        for (Monster monster : currentGameState.getTrainer().getTeam().getMembers()) {
            if (canMonsterAscend(monster)) {
                result.add(monster);
            }
        }
        return List.copyOf(result);
    }

    private void applyDefeatRecovery() {
        // the team is carried back to camp but NOT healed: HP only comes back from items or the camp's rest spots
        currentGameState.getWorldProgress().setCurrentAreaId(STARTER_AREA_ID);
    }

    /**
     * Checks whether the given Monster currently meets Ascension requirements.
     */
    public boolean canMonsterAscend(Monster monster) {
        return monster != null && currentGameState != null
                && progressionUseCase.canAscend(
                        monster,
                        currentGameState.getTrainer(),
                        currentGameState.getWorldProgress());
    }

    /**
     * Returns EXP required for the Monster to reach its next level, or 0 at max level.
     */
    public int getExpToNextLevel(Monster monster) {
        if (monster == null) {
            return 0;
        }
        return progressionUseCase.expToNextLevel(monster.getLevel(), monster.getSpecies().getTier());
    }

    public int estimateLevelAfterExperience(Monster monster, int experience) {
        return progressionUseCase.estimateLevelAfterExperience(monster, experience);
    }

    public int getExperienceCandiesToLevelCap(Monster monster, int experiencePerCandy) {
        return progressionUseCase.experienceCandiesToLevelCap(monster, experiencePerCandy);
    }

    /** Consumes one EXP Candy on an owned Monster while exploring. */
    public List<LevelUpResult> useExperienceCandy(String monsterId, int experience) {
        ensureExploring();
        if (experience <= 0) {
            throw new GameException("EXP Candy must grant positive experience.");
        }
        Monster monster = collectionService.findById(currentGameState.getTrainer(), monsterId)
                .orElseThrow(() -> new GameException("Monster not found in collection: " + monsterId));
        if (monster.getLevel() >= monster.getLevelCap()) {
            throw new GameException("Monster has reached its level cap.");
        }
        if (!currentGameState.getInventory().removeItem(BattleRewardUseCase.EXP_CANDY_ITEM_ID, 1)) {
            throw new GameException("No EXP Candy available.");
        }

        List<LevelUpResult> levelUps = progressionUseCase.awardExperience(monster, experience);
        if (currentGameState.getSettings().isAutoSaveEnabled()) {
            savePort.saveGame(activeSaveSlotId, currentGameState);
        }
        return levelUps;
    }

    public boolean equipSpeciesSkill(String monsterId, String skillId) {
        if (currentGameState == null || activeBattle != null || monsterId == null || skillId == null) {
            return false;
        }
        Monster monster = currentGameState.getTrainer().getCollection().stream()
                .filter(candidate -> candidate.getId().equals(monsterId))
                .findFirst()
                .orElse(null);
        if (monster == null || !progressionUseCase.equipSpeciesSkill(monster, skillId)) {
            return false;
        }
        if (currentGameState.getSettings().isAutoSaveEnabled()) {
            savePort.saveGame(activeSaveSlotId, currentGameState);
        }
        return true;
    }

    /**
     * Ascends an eligible owned Monster, consuming its required materials and Gold.
     */
    public AscensionResult ascendMonster(String monsterId) {
        ensureExploring();
        Monster monster = collectionService.findById(currentGameState.getTrainer(), monsterId)
                .orElseThrow(() -> new GameException("Monster not found in collection: " + monsterId));
        return progressionUseCase.ascend(monster, currentGameState.getTrainer(), currentGameState.getWorldProgress());
    }

    /**
     * Adds obtained field items to the active Trainer's inventory during exploration.
     */
    public void addItemToInventory(String itemId, int quantity) {
        ensureExploring();
        if (itemId != null && !itemId.isBlank() && quantity > 0) {
            currentGameState.getInventory().addItem(itemId, quantity);
        }
    }

    /**
     * Restores HP and status for every owned Monster while exploring.
     */
    public void healTeam() {
        ensureExploring();
        collectionService.healAll(currentGameState.getTrainer());
    }

    /**
     * Switches the lead/active Monster in the player's Team during exploration.
     */
    public boolean setLeadMonster(String monsterId) {
        ensureExploring();
        Monster target = currentGameState.getTrainer().getTeam().findMonsterById(monsterId)
                .orElseThrow(() -> new GameException("Monster not on active team: " + monsterId));
        return currentGameState.getTrainer().getTeam().switchActiveMonster(target);
    }

    /**
     * Persists the current session. Saving during an active Battle is explicitly disallowed.
     */
    public void saveCurrentGame() {
        ensureSessionActive();
        if (applicationState == ApplicationState.BATTLE || activeBattle != null) {
            throw new GameException("Cannot save game while an active battle is in progress.");
        }
        savePort.saveGame(activeSaveSlotId, currentGameState);
    }

    /**
     * Returns to Main Menu without altering saved storage.
     */
    public void returnToMainMenu() {
        this.activeBattle = null;
        this.activeBattleHistory.clear();
        this.activeGymId = null;
        this.activeBossId = null;
        this.currentGameState = null;
        this.applicationState = ApplicationState.MAIN_MENU;
    }

    private void ensureSessionActive() {
        if (currentGameState == null) {
            throw new GameException("No active game session. Start a New Game or Continue first.");
        }
    }

    private void ensureExploring() {
        ensureSessionActive();
        if (applicationState != ApplicationState.EXPLORATION || activeBattle != null) {
            throw new GameException("Operation is only allowed while exploring.");
        }
    }

    private void ensureTeamAbleToBattle() {
        if (!currentGameState.getTrainer().getTeam().hasAliveMonster()) {
            throw new GameException("All monsters in your team have fainted. Heal your team first.");
        }
    }
}
