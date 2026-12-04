package com.monsterra.ui.screen;

import com.monsterra.ai.Difficulty;
import com.monsterra.model.GameState;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.player.Trainer;
import com.monsterra.model.world.AreaDefinition;
import com.monsterra.service.EvolutionResult;
import com.monsterra.service.GameSessionService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Exploration hub screen allowing area travel, wild encounter discovery, team inspection/healing/evolution,
 * and game saving.
 */
public class ExplorationView {

    private final BorderPane root;
    private final SceneNavigator navigator;
    private final GameSessionService sessionService;

    private final Label hudInfoLabel = new Label();
    private final Label feedbackLabel = new Label();
    private final Label areaDescLabel = new Label();
    private final VBox teamBox = new VBox(10);
    private final Label storageLabel = new Label();
    private final Label bagLabel = new Label();
    private final TextArea logArea = new TextArea();
    private final Button healBtn = new Button("Heal Team at Camp");

    public ExplorationView(SceneNavigator navigator, GameSessionService sessionService) {
        this.navigator = navigator;
        this.sessionService = sessionService;
        this.root = new BorderPane();

        root.setTop(buildTopHud());
        root.setCenter(buildMainContent());

        logArea.setEditable(false);
        logArea.setPrefHeight(130);
        logArea.getStyleClass().add("log-area");
        appendLog("Entered " + sessionService.getCurrentArea().getName() + ".");

        refresh();
    }

    private HBox buildTopHud() {
        HBox hud = new HBox(14);
        hud.setAlignment(Pos.CENTER_LEFT);
        hud.getStyleClass().add("hud-bar");

        hudInfoLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ComboBox<Difficulty> diffBox = new ComboBox<>();
        diffBox.getItems().addAll(Difficulty.values());
        diffBox.setValue(sessionService.getBattleDifficulty());
        diffBox.setOnAction(e -> sessionService.setBattleDifficulty(diffBox.getValue()));

        Button saveBtn = new Button("Save Game");
        saveBtn.getStyleClass().add("primary-button");
        saveBtn.setOnAction(e -> {
            try {
                sessionService.saveCurrentGame();
                feedbackLabel.getStyleClass().setAll("success-label");
                feedbackLabel.setText("Game saved successfully!");
                appendLog("Progress saved to SQLite.");
            } catch (RuntimeException ex) {
                feedbackLabel.getStyleClass().setAll("error-label");
                feedbackLabel.setText("Save failed: " + ex.getMessage());
            }
        });

        Button menuBtn = new Button("Main Menu");
        menuBtn.getStyleClass().add("secondary-button");
        menuBtn.setOnAction(e -> {
            sessionService.returnToMainMenu();
            navigator.showMainMenu();
        });

        hud.getChildren().addAll(hudInfoLabel, spacer, new Label("AI:"), diffBox, saveBtn, menuBtn);
        return hud;
    }

    private VBox buildMainContent() {
        VBox container = new VBox(14);
        container.setPadding(new Insets(18));

        HBox columns = new HBox(16);
        VBox leftColumn = buildExplorePanel();
        VBox rightColumn = buildTeamPanel();
        HBox.setHgrow(leftColumn, Priority.ALWAYS);
        HBox.setHgrow(rightColumn, Priority.ALWAYS);
        columns.getChildren().addAll(leftColumn, rightColumn);

        container.getChildren().addAll(columns, feedbackLabel, logArea);
        return container;
    }

    private VBox buildExplorePanel() {
        VBox panel = new VBox(12);
        panel.getStyleClass().add("card-panel");
        panel.setPrefWidth(420);

        Label title = new Label("World & Exploration");
        title.getStyleClass().add("section-header");

        VBox areaButtons = new VBox(8);
        for (AreaDefinition area : sessionService.getCatalog().getAllAreas()) {
            Button areaBtn = new Button(area.getName()
                    + (area.isSafeZone() ? " [Safe Zone]" : " [Lv. " + area.getMinLevel() + "-" + area.getMaxLevel() + "]"));
            areaBtn.getStyleClass().add("secondary-button");
            areaBtn.setMaxWidth(Double.MAX_VALUE);
            areaBtn.setOnAction(e -> {
                try {
                    AreaDefinition moved = sessionService.moveToArea(area.getId());
                    appendLog("Traveled to " + moved.getName() + ".");
                    feedbackLabel.setText("");
                    refresh();
                } catch (RuntimeException ex) {
                    feedbackLabel.getStyleClass().setAll("error-label");
                    feedbackLabel.setText(ex.getMessage());
                }
            });
            areaButtons.getChildren().add(areaBtn);
        }

        areaDescLabel.setWrapText(true);
        areaDescLabel.getStyleClass().add("subtitle-label");

        Button exploreBtn = new Button("Explore Area (Search for Wild Monsters)");
        exploreBtn.getStyleClass().add("accent-button");
        exploreBtn.setMaxWidth(Double.MAX_VALUE);
        exploreBtn.setOnAction(e -> {
            try {
                GameSessionService.ExploreResult result = sessionService.exploreCurrentArea();
                appendLog(result.message());
                if (result.encounterTriggered()) {
                    navigator.showBattle();
                } else {
                    refresh();
                }
            } catch (RuntimeException ex) {
                feedbackLabel.getStyleClass().setAll("error-label");
                feedbackLabel.setText(ex.getMessage());
            }
        });

        healBtn.getStyleClass().add("primary-button");
        healBtn.setMaxWidth(Double.MAX_VALUE);
        healBtn.setOnAction(e -> {
            sessionService.healTeam();
            feedbackLabel.getStyleClass().setAll("success-label");
            feedbackLabel.setText("All monsters restored to full HP & PP!");
            appendLog("Team healed at camp.");
            refresh();
        });

        bagLabel.setWrapText(true);
        bagLabel.getStyleClass().add("subtitle-label");

        panel.getChildren().addAll(title, areaButtons, areaDescLabel, exploreBtn, healBtn, bagLabel);
        return panel;
    }

    private VBox buildTeamPanel() {
        VBox panel = new VBox(12);
        panel.getStyleClass().add("card-panel");
        panel.setPrefWidth(500);

        Label title = new Label("Active Team & Progression");
        title.getStyleClass().add("section-header");

        ScrollPane scroll = new ScrollPane(teamBox);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(330);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: #1e293b;");

        storageLabel.getStyleClass().add("subtitle-label");
        panel.getChildren().addAll(title, scroll, storageLabel);
        return panel;
    }

    private void refresh() {
        GameState state = sessionService.getCurrentGameState();
        Trainer trainer = state.getTrainer();
        AreaDefinition currentArea = sessionService.getCurrentArea();

        hudInfoLabel.setText(String.format(
                "Trainer: %s  |  Gold: %d G  |  Location: %s",
                trainer.getName(),
                trainer.getMoney(),
                currentArea.getName()
        ));
        areaDescLabel.setText(currentArea.getDescription());
        healBtn.setDisable(!currentArea.isSafeZone());

        String itemsSummary = state.getInventory().getItems().entrySet().stream()
                .map(entry -> entry.getKey() + " x" + entry.getValue())
                .collect(Collectors.joining("  |  "));
        bagLabel.setText("Bag: " + (itemsSummary.isBlank() ? "Empty" : itemsSummary));

        teamBox.getChildren().clear();
        Monster active = trainer.getTeam().getActiveMonster();
        for (Monster monster : trainer.getTeam().getMembers()) {
            teamBox.getChildren().add(buildMonsterRow(monster, monster.equals(active)));
        }

        int storedCount = trainer.getCollection().size() - trainer.getTeam().size();
        storageLabel.setText("Collection: " + trainer.getCollection().size()
                + " total (" + storedCount + " in Storage)");
    }

    private VBox buildMonsterRow(Monster monster, boolean isLead) {
        VBox row = new VBox(6);
        row.getStyleClass().add(isLead ? "card-selected" : "card-panel");

        String types = monster.getTypes().stream().map(Enum::name).collect(Collectors.joining("/"));
        Label nameLabel = new Label(String.format(
                "%s (%s) — Lv. %d [%s]%s",
                monster.getNickname(),
                monster.getSpecies().getName(),
                monster.getLevel(),
                types,
                isLead ? " ★ LEAD" : ""
        ));
        nameLabel.setStyle("-fx-font-weight: bold;");

        double hpRatio = monster.getMaxHp() > 0 ? (double) monster.getCurrentHp() / monster.getMaxHp() : 0.0;
        ProgressBar hpBar = new ProgressBar(hpRatio);
        hpBar.setPrefWidth(220);
        hpBar.getStyleClass().add(hpRatio <= 0.3 ? "hp-bar-low" : "hp-bar");
        Label hpText = new Label(String.format("HP: %d/%d  |  Status: %s",
                monster.getCurrentHp(), monster.getMaxHp(), monster.getStatusEffect()));

        int nextExp = sessionService.getExpToNextLevel(monster);
        double expRatio = nextExp > 0 ? Math.min(1.0, (double) monster.getExperience() / nextExp) : 1.0;
        ProgressBar expBar = new ProgressBar(expRatio);
        expBar.setPrefWidth(220);
        expBar.getStyleClass().add("exp-bar");
        Label expText = new Label(nextExp > 0
                ? String.format("EXP: %d / %d", monster.getExperience(), nextExp)
                : "EXP: MAX");

        HBox controls = new HBox(8);
        if (!isLead && monster.canFight()) {
            Button leadBtn = new Button("Set Lead");
            leadBtn.getStyleClass().add("secondary-button");
            leadBtn.setOnAction(e -> {
                sessionService.setLeadMonster(monster.getId());
                refresh();
            });
            controls.getChildren().add(leadBtn);
        }

        if (sessionService.canMonsterEvolve(monster)) {
            Button evolveBtn = new Button("Evolve!");
            evolveBtn.getStyleClass().add("warning-button");
            evolveBtn.setOnAction(e -> {
                EvolutionResult evo = sessionService.confirmEvolution(monster.getId());
                if (evo.isSuccess()) {
                    feedbackLabel.getStyleClass().setAll("success-label");
                    feedbackLabel.setText(evo.getMessage());
                    appendLog(evo.getMessage());
                } else {
                    feedbackLabel.getStyleClass().setAll("error-label");
                    feedbackLabel.setText(evo.getMessage());
                }
                refresh();
            });
            controls.getChildren().add(evolveBtn);
        }

        row.getChildren().addAll(
                nameLabel,
                new HBox(10, hpBar, hpText),
                new HBox(10, expBar, expText),
                controls
        );
        return row;
    }

    private void appendLog(String line) {
        logArea.appendText(line + "\n");
    }

    public Parent getRoot() {
        return root;
    }
}
