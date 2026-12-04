package com.monsterra.ui.screen;

import com.monsterra.service.GameSessionService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Main Menu screen offering New Game, Continue (when a save exists), and Exit.
 */
public class MainMenuView {

    private final VBox root;

    public MainMenuView(SceneNavigator navigator, GameSessionService sessionService) {
        root = new VBox(18);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));

        Label title = new Label("MONSTERRA");
        title.getStyleClass().add("title-banner");

        Label subtitle = new Label("Monster Battle RPG — Vertical Slice");
        subtitle.getStyleClass().add("subtitle-label");

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("error-label");

        Button newGameBtn = new Button("New Game");
        newGameBtn.getStyleClass().add("primary-button");
        newGameBtn.setPrefWidth(240);
        newGameBtn.setOnAction(e -> navigator.showNewGame());

        Button continueBtn = new Button("Continue");
        continueBtn.getStyleClass().add("accent-button");
        continueBtn.setPrefWidth(240);
        boolean hasSave = false;
        try {
            hasSave = sessionService.hasSaveData();
        } catch (RuntimeException ex) {
            statusLabel.setText("Could not check saved data: " + ex.getMessage());
        }
        continueBtn.setDisable(!hasSave);
        continueBtn.setOnAction(e -> {
            try {
                sessionService.continueGame(null);
                navigator.showExploration();
            } catch (RuntimeException ex) {
                statusLabel.setText("Load failed: " + ex.getMessage());
            }
        });

        Button exitBtn = new Button("Exit");
        exitBtn.getStyleClass().add("secondary-button");
        exitBtn.setPrefWidth(240);
        exitBtn.setOnAction(e -> navigator.exitApplication());

        VBox card = new VBox(14, newGameBtn, continueBtn, exitBtn);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(320);
        card.getStyleClass().add("card-panel");

        root.getChildren().addAll(title, subtitle, card, statusLabel);
    }

    public Parent getRoot() {
        return root;
    }
}
