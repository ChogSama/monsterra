package com.monsterra.app;

import com.monsterra.ai.AdaptiveBattleAI;
import com.monsterra.ai.BattleAI;
import com.monsterra.ai.Difficulty;
import com.monsterra.battle.engine.DefaultBattleEngine;
import com.monsterra.persistence.SqliteSaveService;
import com.monsterra.service.BattleRewardService;
import com.monsterra.service.CollectionService;
import com.monsterra.service.DefaultProgressionService;
import com.monsterra.service.EncounterService;
import com.monsterra.service.GameDataCatalog;
import com.monsterra.service.GameSessionService;
import com.monsterra.service.MonsterFactory;
import com.monsterra.service.SaveService;
import com.monsterra.ui.screen.SceneNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Application composition root wiring domain services, AI, SQLite persistence, and JavaFX UI.
 */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        GameSessionService sessionService = createDefaultSessionService();
        SceneNavigator navigator = new SceneNavigator(primaryStage, sessionService);
        navigator.show();
    }

    /**
     * Instantiates and wires the default runtime dependency graph.
     */
    public static GameSessionService createDefaultSessionService() {
        GameDataCatalog catalog = GameDataCatalog.loadDefault();
        DefaultProgressionService progressionService = new DefaultProgressionService(catalog.getSpeciesRegistry());
        CollectionService collectionService = new CollectionService();
        BattleRewardService rewardService = new BattleRewardService(progressionService);
        DefaultBattleEngine battleEngine = new DefaultBattleEngine();
        BattleAI battleAI = new AdaptiveBattleAI(Difficulty.NORMAL);
        SaveService saveService = new SqliteSaveService(catalog, progressionService);
        MonsterFactory monsterFactory = new MonsterFactory(progressionService);
        EncounterService encounterService = new EncounterService(catalog.getSpeciesRegistry(), monsterFactory);

        return new GameSessionService(
                catalog,
                progressionService,
                collectionService,
                rewardService,
                battleEngine,
                battleAI,
                saveService,
                encounterService,
                monsterFactory
        );
    }

    public static void main(String[] args) {
        launch(args);
    }
}
