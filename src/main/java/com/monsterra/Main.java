package com.monsterra;

import com.monsterra.application.port.SavePort;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.application.usecase.BattleRewardUseCase;
import com.monsterra.application.usecase.BattleUseCase;
import com.monsterra.application.usecase.ProgressionUseCase;
import com.monsterra.application.usecase.SaveGameUseCase;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.engine.DefaultBattleEngine;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.infra.loader.JsonSpeciesRegistry;
import com.monsterra.infra.persistence.SqliteSaveAdapter;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.theme.ThemeManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Random;

public class Main extends Application {

    private static final double DEFAULT_WIDTH = 1080;
    private static final double DEFAULT_HEIGHT = 680;

    @Override
    public void start(Stage primaryStage) {
        ThemeManager.ensureFontsLoaded();

        GameSettings settings = new GameSettings();
        SpeciesRegistry speciesRegistry = new JsonSpeciesRegistry();
        SavePort savePort = new SqliteSaveAdapter();
        SaveGameUseCase saveGameUseCase = new SaveGameUseCase(savePort, speciesRegistry);
        SceneNavigator navigator = new SceneNavigator(
                settings, createBattleUseCase(speciesRegistry, savePort), saveGameUseCase);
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

    private static BattleUseCase createBattleUseCase(SpeciesRegistry speciesRegistry, SavePort savePort) {
        Random random = new Random();
        InMemoryItemResolver itemResolver = new InMemoryItemResolver();
        itemResolver.register(new Item(
                BattleUseCase.POTION_ITEM_ID, "Bình Hồi Phục", ItemType.POTION, 20));
        itemResolver.register(new Item(
                BattleUseCase.CAPTURE_ORB_ITEM_ID, "Bóng MONSTERRA", ItemType.POKEBALL, 35));

        DefaultBattleEngine battleEngine = new DefaultBattleEngine(
                new BattleRulePolicy(),
                itemResolver,
                new StandardDamageCalculator(random),
                new DefaultTurnOrderResolver(random),
                new StandardCaptureCalculator(random),
                new StandardRunCalculator(random),
                new StatusEffectProcessor(random),
                new DefaultCaptureHandler(),
                null
        );
        ProgressionUseCase progressionUseCase = new ProgressionUseCase(
                new DefaultProgressionService(), speciesRegistry);
        return new BattleUseCase(
                battleEngine,
                new BattleRewardUseCase(progressionUseCase),
                progressionUseCase,
                speciesRegistry,
                savePort
        );
    }

}
