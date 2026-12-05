package com.monsterra.app;

import com.monsterra.ai.BattleAI;
import com.monsterra.ai.BattleAIFactory;
import com.monsterra.battle.engine.DefaultBattleEngine;
import com.monsterra.model.world.GameSettings;
import com.monsterra.persistence.SqliteSaveService;
import com.monsterra.service.BattleRewardService;
import com.monsterra.service.CollectionService;
import com.monsterra.service.DefaultProgressionService;
import com.monsterra.service.EncounterService;
import com.monsterra.service.GameDataCatalog;
import com.monsterra.service.GameSessionService;
import com.monsterra.service.MonsterFactory;
import com.monsterra.service.SaveService;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.theme.ThemeManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Application composition root wiring domain services, adaptive AI, SQLite persistence,
 * and the pixel-art JavaFX presentation layer.
 */
public class Main extends Application {

    private static final double DEFAULT_WIDTH = 1080;
    private static final double DEFAULT_HEIGHT = 680;

    @Override
    public void start(Stage primaryStage) {
        ThemeManager.ensureFontsLoaded();

        GameSessionService sessionService = createDefaultSessionService();
        GameSettings settings = new GameSettings();
        SceneNavigator navigator = new SceneNavigator(settings, sessionService);
        navigator.showInitialMainMenu();

        Scene scene = new Scene(navigator.getRoot(), DEFAULT_WIDTH, DEFAULT_HEIGHT);
        ThemeManager.applyTheme(scene);

        primaryStage.setTitle("MONSTERRA");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(860);
        primaryStage.setMinHeight(560);
        primaryStage.show();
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
        BattleAI battleAI = BattleAIFactory.adaptive();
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
