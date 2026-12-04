package com.monsterra.ui.screen;

import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.Type;
import com.monsterra.service.GameSessionService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * New Game setup screen for entering a Trainer name and selecting a Starter Monster.
 */
public class NewGameView {

    private final VBox root;
    private String selectedStarterId;

    public NewGameView(SceneNavigator navigator, GameSessionService sessionService) {
        root = new VBox(20);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(32));

        Label header = new Label("Start Your Adventure");
        header.getStyleClass().add("section-header");

        Label namePrompt = new Label("Trainer Name:");
        TextField trainerNameField = new TextField();
        trainerNameField.setPromptText("Enter Trainer name (e.g. Ash)");
        trainerNameField.setMaxWidth(320);

        Label starterPrompt = new Label("Choose Your Starter Monster:");
        starterPrompt.getStyleClass().add("section-header");

        List<Species> starters = sessionService.getCatalog().getStarterSpecies();
        if (!starters.isEmpty()) {
            selectedStarterId = starters.getFirst().getId();
        }

        HBox starterRow = new HBox(16);
        starterRow.setAlignment(Pos.CENTER);
        List<VBox> cards = new ArrayList<>();

        for (Species species : starters) {
            VBox card = buildStarterCard(species, cards);
            cards.add(card);
            starterRow.getChildren().add(card);
        }

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("error-label");

        Button startBtn = new Button("Begin Journey");
        startBtn.getStyleClass().add("accent-button");
        startBtn.setOnAction(e -> {
            try {
                sessionService.startNewGame(trainerNameField.getText(), selectedStarterId);
                navigator.showExploration();
            } catch (RuntimeException ex) {
                errorLabel.setText(ex.getMessage());
            }
        });

        Button backBtn = new Button("Back to Menu");
        backBtn.getStyleClass().add("secondary-button");
        backBtn.setOnAction(e -> navigator.showMainMenu());

        HBox actions = new HBox(12, backBtn, startBtn);
        actions.setAlignment(Pos.CENTER);

        root.getChildren().addAll(header, namePrompt, trainerNameField, starterPrompt, starterRow, errorLabel, actions);
    }

    private VBox buildStarterCard(Species species, List<VBox> allCards) {
        VBox card = new VBox(8);
        card.setPrefWidth(260);
        boolean isDefault = species.getId().equals(selectedStarterId);
        card.getStyleClass().add(isDefault ? "card-selected" : "card-panel");

        Label nameLabel = new Label(species.getName());
        nameLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        String typeText = species.getTypes().stream().map(Type::name).collect(Collectors.joining(" / "));
        Label typeBadge = new Label(typeText);
        typeBadge.getStyleClass().add("badge-chip");

        Label descLabel = new Label(species.getDescription());
        descLabel.setWrapText(true);
        descLabel.getStyleClass().add("subtitle-label");

        Label statsLabel = new Label(String.format(
                "Base HP %d | ATK %d | DEF %d | SPD %d",
                species.getBaseStats().getMaxHp(),
                species.getBaseStats().getAttack(),
                species.getBaseStats().getDefense(),
                species.getBaseStats().getSpeed()
        ));
        statsLabel.setStyle("-fx-font-size: 12px;");

        String skillsText = species.getLearnableSkills().stream()
                .map(Skill::getName)
                .collect(Collectors.joining(", "));
        Label skillsLabel = new Label("Skills: " + skillsText);
        skillsLabel.setWrapText(true);
        skillsLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #93c5fd;");

        card.getChildren().addAll(nameLabel, typeBadge, descLabel, statsLabel, skillsLabel);
        card.setOnMouseClicked(e -> {
            selectedStarterId = species.getId();
            for (VBox other : allCards) {
                other.getStyleClass().remove("card-selected");
                if (!other.getStyleClass().contains("card-panel")) {
                    other.getStyleClass().add("card-panel");
                }
            }
            card.getStyleClass().remove("card-panel");
            card.getStyleClass().add("card-selected");
        });

        return card;
    }

    public Parent getRoot() {
        return root;
    }
}
