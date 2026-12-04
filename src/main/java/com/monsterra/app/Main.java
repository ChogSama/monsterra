package com.monsterra.app;

import com.monsterra.model.world.GameSettings;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.theme.ThemeManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    private static final double DEFAULT_WIDTH = 1080;
    private static final double DEFAULT_HEIGHT = 680;

    @Override
    public void start(Stage primaryStage) {
        ThemeManager.ensureFontsLoaded();

        GameSettings settings = new GameSettings();
        SceneNavigator navigator = new SceneNavigator(settings);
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

}
