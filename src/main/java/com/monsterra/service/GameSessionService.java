package com.monsterra.service;

import com.monsterra.ai.BattleAI;
import com.monsterra.ai.BattleAIFactory;
import com.monsterra.ai.BattleSnapshot;
import com.monsterra.ai.Difficulty;
import com.monsterra.battle.engine.DefaultBattleEngine;
import com.monsterra.exception.GameException;
import com.monsterra.model.GameState;
import com.monsterra.model.battle.Battle;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.battle.BattleOutcome;
import com.monsterra.model.battle.BattleResult;
import com.monsterra.model.item.Inventory;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Species;
import com.monsterra.model.player.Trainer;
import com.monsterra.model.world.AreaDefinition;
import com.monsterra.model.world.GameSettings;
import com.monsterra.model.world.WorldProgress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Central application service orchestrating the MONSTERRA core gameplay loop:
 * New Game, Continue, Area Exploration, Wild Encounters, Battle Turns, Rewards, Evolution, and Save/Load.
 *
 * <p>Strictly independent of JavaFX and direct database details.</p>
 */
public class GameSessionService {

    public static final int STARTING_MONEY = 500;
    public static final int STARTER_LEVEL = 5;
    public static final String STARTER_AREA_ID = "area_starter";

    public record ExploreResult(boolean encounterTriggered, AreaDefinition area, Battle battle, String message) {
    }

    public record TurnOutcome(
            BattleResult battleResult,
            RewardResult rewardResult,
            List<Monster> evolvableMonsters,
            boolean captured,
            boolean recoveredFromDefeat,
            ApplicationState applicationState
    ) {
    }

    private final GameDataCatalog catalog;
    private final DefaultProgressionService progressionService;
    private final CollectionService collectionService;
    private final BattleRewardService battleRewardService;
    private final DefaultBattleEngine battleEngine;
    private final BattleAI battleAI;
    private final SaveService saveService;
    private final EncounterService encounterService;
    private final MonsterFactory monsterFactory;

    private ApplicationState applicationState = ApplicationState.MAIN_MENU;
    private GameState currentGameState;
    private Battle activeBattle;
    private final List<BattleEvent> activeBattleHistory = new ArrayList<>();
    private Difficulty battleDifficultyOverride;
    private String activeSaveSlotId = "default";

    public GameSessionService(
            GameDataCatalog catalog,
            DefaultProgressionService progressionService,
            CollectionService collectionService,
            BattleRewardService battleRewardService,
            DefaultBattleEngine battleEngine,
            BattleAI battleAI,
            SaveService saveService,
            EncounterService encounterService,
            MonsterFactory monsterFactory
    ) {
        this.catalog = Objects.requireNonNull(catalog, "GameDataCatalog cannot be null.");
        this.progressionService = Objects.requireNonNull(progressionService, "ProgressionService cannot be null.");
        this.collectionService = Objects.requireNonNull(collectionService, "CollectionService cannot be null.");
        this.battleRewardService = Objects.requireNonNull(battleRewardService, "BattleRewardService cannot be null.");
        this.battleEngine = Objects.requireNonNull(battleEngine, "BattleEngine cannot be null.");
        this.battleAI = Objects.requireNonNull(battleAI, "BattleAI cannot be null.");
        this.saveService = Objects.requireNonNull(saveService, "SaveService cannot be null.");
        this.encounterService = Objects.requireNonNull(encounterService, "EncounterService cannot be null.");
        this.monsterFactory = Objects.requireNonNull(monsterFactory, "MonsterFactory cannot be null.");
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

    public GameDataCatalog getCatalog() {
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
        return saveService.hasSaveData();
    }

    public java.util.Optional<SaveService.SaveSummary> getSaveSummary(String saveId) {
        return saveService.getSaveSummary(saveId);
    }

    public void deleteSaveSlot(String saveId) {
        saveService.deleteSave(saveId);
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

        GameState newState = new GameState(
                trainer,
                inventory,
                worldProgress,
                new GameSettings(),
                System.currentTimeMillis()
        );

        saveService.saveGame(resolvedSlotId, newState);

        this.activeSaveSlotId = resolvedSlotId;
        this.currentGameState = newState;
        this.activeBattle = null;
        this.activeBattleHistory.clear();
        this.applicationState = ApplicationState.EXPLORATION;
        return newState;
    }

    /**
     * Loads an existing saved game into the active session without corrupting the current session on failure.
     */
    public GameState continueGame(String saveId) {
        String resolvedSlotId = (saveId == null || saveId.isBlank()) ? "default" : saveId.trim();
        GameState loaded = saveService.loadGame(resolvedSlotId);
        if (loaded == null) {
            throw new GameException("Loaded game state cannot be null.");
        }
        this.activeSaveSlotId = resolvedSlotId;
        this.currentGameState = loaded;
        this.activeBattle = null;
        this.activeBattleHistory.clear();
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
            return new ExploreResult(false, area, null, area.getName() + " is a peaceful safe zone. No wild monsters appeared.");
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

    public List<BattleAction> getLegalPlayerActions() {
        if (activeBattle == null || activeBattle.isFinished()) {
            return List.of();
        }
        return battleEngine.getLegalActionProvider().getLegalActionsForPlayer(activeBattle);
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
            return new TurnOutcome(result, null, List.of(), false, false, applicationState);
        }

        boolean captured = result.getEvents().stream()
                .anyMatch(e -> DefaultBattleEngine.EVENT_MONSTER_CAPTURED.equals(e.getEventType()));

        RewardResult rewardResult = null;
        List<Monster> evolvable = Collections.emptyList();
        boolean recoveredFromDefeat = false;

        if (result.getOutcome() == BattleOutcome.PLAYER_WIN) {
            rewardResult = battleRewardService.processBattleRewards(battle, result);
            evolvable = findEvolvableTeamMonsters();
        } else if (result.getOutcome() == BattleOutcome.PLAYER_LOSE) {
            applyDefeatRecovery();
            recoveredFromDefeat = true;
        }

        this.activeBattle = null;
        this.applicationState = ApplicationState.EXPLORATION;

        if (currentGameState.getSettings().isAutoSaveEnabled()) {
            saveService.saveGame(activeSaveSlotId, currentGameState);
        }

        return new TurnOutcome(result, rewardResult, evolvable, captured, recoveredFromDefeat, applicationState);
    }

    private BattleAction chooseEnemyActionIfNeeded(Battle battle, BattleAction playerAction) {
        boolean forcedPlayerSwitch = battle.getPlayerActiveMonster() != null
                && battle.getPlayerActiveMonster().isFainted()
                && playerAction != null
                && playerAction.getType() == com.monsterra.model.battle.ActionType.SWITCH;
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

    private List<Monster> findEvolvableTeamMonsters() {
        List<Monster> result = new ArrayList<>();
        for (Monster monster : currentGameState.getTrainer().getTeam().getMembers()) {
            if (progressionService.canEvolve(monster)) {
                result.add(monster);
            }
        }
        return List.copyOf(result);
    }

    private void applyDefeatRecovery() {
        currentGameState.getWorldProgress().setCurrentAreaId(STARTER_AREA_ID);
        collectionService.healAll(currentGameState.getTrainer());
    }

    /**
     * Checks whether the given Monster currently meets evolution requirements.
     */
    public boolean canMonsterEvolve(Monster monster) {
        return monster != null && progressionService.canEvolve(monster);
    }

    /**
     * Returns EXP required for the Monster to reach its next level, or 0 at max level.
     */
    public int getExpToNextLevel(Monster monster) {
        if (monster == null) {
            return 0;
        }
        return progressionService.expToNextLevel(monster.getLevel());
    }

    /**
     * Confirms evolution for an eligible owned Monster.
     */
    public EvolutionResult confirmEvolution(String monsterId) {
        ensureSessionActive();
        Monster monster = collectionService.findById(currentGameState.getTrainer(), monsterId)
                .orElseThrow(() -> new GameException("Monster not found in collection: " + monsterId));
        return progressionService.evolve(monster);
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
     * Restores HP, status, and PP for every owned Monster while exploring.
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
        saveService.saveGame(activeSaveSlotId, currentGameState);
    }

    /**
     * Returns to Main Menu without altering saved storage.
     */
    public void returnToMainMenu() {
        this.activeBattle = null;
        this.activeBattleHistory.clear();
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
