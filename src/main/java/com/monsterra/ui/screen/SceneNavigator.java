package com.monsterra.ui.screen;

import com.monsterra.service.GameSessionService;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Objects;

/**
 * Coordinates screen navigation across the JavaFX vertical slice UI.
 */
public class SceneNavigator {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 700;

    private final Stage stage;
    private final GameSessionService sessionService;
    private final Scene scene;

    public SceneNavigator(Stage stage, GameSessionService sessionService) {
        this.stage = Objects.requireNonNull(stage, "Stage cannot be null.");
        this.sessionService = Objects.requireNonNull(sessionService, "GameSessionService cannot be null.");

        MainMenuView initialView = new MainMenuView(this, sessionService);
        this.scene = new Scene(initialView.getRoot(), WIDTH, HEIGHT);
        URL cssUrl = getClass().getResource("/ui/css/monsterra.css");
        if (cssUrl != null) {
            this.scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        stage.setTitle("MONSTERRA - Monster Battle RPG");
        stage.setMinWidth(900);
        stage.setMinHeight(640);
        stage.setScene(scene);
    }

    public void show() {
        stage.show();
    }

    public void showMainMenu() {
        setRoot(new MainMenuView(this, sessionService).getRoot());
    }

    public void showNewGame() {
        setRoot(new NewGameView(this, sessionService).getRoot());
    }

    public void showExploration() {
        setRoot(new ExplorationView(this, sessionService).getRoot());
    }

    public void showBattle() {
        setRoot(new BattleView(this, sessionService).getRoot());
    }

    public void exitApplication() {
        stage.close();
    }

    private void setRoot(Parent root) {
        scene.setRoot(root);
    }
}
