package com.monsterra;

import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.port.SavePort;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.CollectionService;
import com.monsterra.application.usecase.EncounterService;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.mechanic.battle.ai.BattleAIFactory;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.mechanic.progression.ProgressionService;
import com.monsterra.infra.loader.JsonGameCatalog;
import com.monsterra.infra.loader.JsonRuleCatalog;
import com.monsterra.infra.persistence.SqliteSaveAdapter;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.theme.ThemeManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Random;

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

        GameSettings settings = new GameSettings();
        GameCatalog catalog = JsonGameCatalog.loadDefault();
        ProgressionService progressionService = new DefaultProgressionService();
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(progressionService);
        SavePort savePort = new SqliteSaveAdapter(
                defaultDatabasePath(), catalog, progressionService);

        CollectionService collectionService = new CollectionService();
        BattleRewardUseCase battleRewardUseCase = new BattleRewardUseCase(progressionUseCase);
        MonsterFactory monsterFactory = new MonsterFactory(progressionService);
        EncounterService encounterService = new EncounterService(catalog.getSpeciesRegistry(), monsterFactory);
        GymProgressionUseCase gymProgressionUseCase = new GymProgressionUseCase(catalog, monsterFactory);

        DefaultBattleEngine battleEngine = createBattleEngine();
        GameSessionUseCase sessionService = new GameSessionUseCase(
                catalog,
                progressionUseCase,
                collectionService,
                battleRewardUseCase,
                battleEngine,
                BattleAIFactory.adaptive(),
                savePort,
                encounterService,
                monsterFactory,
                gymProgressionUseCase
        );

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

    public static void main(String[] args) {
        launch(args);
    }

    private static java.nio.file.Path defaultDatabasePath() {
        String configuredPath = System.getProperty("monsterra.save.path");
        if (configuredPath != null && !configuredPath.isBlank()) {
            return java.nio.file.Path.of(configuredPath);
        }
        return java.nio.file.Path.of(System.getProperty("user.home"), ".monsterra", "saves.sqlite");
    }

    private static DefaultBattleEngine createBattleEngine() {
        Random random = new Random();
        JsonRuleCatalog ruleCatalog = JsonRuleCatalog.loadDefault();

        return new DefaultBattleEngine(
                ruleCatalog.getBattleRulePolicy(),
                ruleCatalog.getItemResolver(),
                new StandardDamageCalculator(random),
                new DefaultTurnOrderResolver(random),
                new StandardCaptureCalculator(random),
                new StandardRunCalculator(random),
                new StatusEffectProcessor(random),
                new DefaultCaptureHandler(),
                BattleAIFactory.adaptive(),
                random
        );
    }
}
