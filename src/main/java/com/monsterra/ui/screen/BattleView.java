package com.monsterra.ui.screen;

import com.monsterra.model.battle.ActionType;
import com.monsterra.model.battle.Battle;
import com.monsterra.model.battle.BattleAction;
import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.battle.BattleOutcome;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.service.EvolutionResult;
import com.monsterra.service.GameSessionService;
import com.monsterra.service.RewardResult;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Turn-based Battle screen driven strictly by {@link GameSessionService} and legal {@link BattleAction}s.
 */
public class BattleView {

    private final BorderPane root;
    private final SceneNavigator navigator;
    private final GameSessionService sessionService;

    private final Label turnLabel = new Label();
    private final Label enemyTitle = new Label();
    private final Label enemyMeta = new Label();
    private final ProgressBar enemyHpBar = new ProgressBar();
    private final Label enemyHpText = new Label();

    private final Label playerTitle = new Label();
    private final Label playerMeta = new Label();
    private final ProgressBar playerHpBar = new ProgressBar();
    private final Label playerHpText = new Label();

    private final FlowPane skillsPane = new FlowPane(8, 8);
    private final FlowPane utilityPane = new FlowPane(8, 8);
    private final Label errorLabel = new Label();
    private final TextArea battleLog = new TextArea();

    public BattleView(SceneNavigator navigator, GameSessionService sessionService) {
        this.navigator = navigator;
        this.sessionService = sessionService;
        this.root = new BorderPane();

        battleLog.setEditable(false);
        battleLog.setPrefHeight(170);
        battleLog.getStyleClass().add("log-area");
        errorLabel.getStyleClass().add("error-label");

        root.setTop(buildHeader());
        root.setCenter(buildArena());
        root.setBottom(buildControlsAndLog());

        Battle battle = sessionService.getActiveBattle();
        if (battle != null && battle.getEnemyActiveMonster() != null) {
            battleLog.appendText("Wild " + battle.getEnemyActiveMonster().getNickname()
                    + " (Lv. " + battle.getEnemyActiveMonster().getLevel() + ") challenges you!\n");
        }
        refresh();
    }

    private HBox buildHeader() {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("hud-bar");
        turnLabel.getStyleClass().add("section-header");
        header.getChildren().add(turnLabel);
        return header;
    }

    private VBox buildArena() {
        VBox arena = new VBox(16);
        arena.setPadding(new Insets(18));

        VBox enemyCard = new VBox(6);
        enemyCard.getStyleClass().add("card-panel");
        enemyTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        enemyMeta.getStyleClass().add("subtitle-label");
        enemyHpBar.setPrefWidth(320);
        enemyCard.getChildren().addAll(
                new Label("OPPONENT"),
                enemyTitle,
                enemyMeta,
                new HBox(12, enemyHpBar, enemyHpText)
        );

        VBox playerCard = new VBox(6);
        playerCard.getStyleClass().add("card-selected");
        playerTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        playerMeta.getStyleClass().add("subtitle-label");
        playerHpBar.setPrefWidth(320);
        playerCard.getChildren().addAll(
                new Label("YOUR ACTIVE MONSTER"),
                playerTitle,
                playerMeta,
                new HBox(12, playerHpBar, playerHpText)
        );

        arena.getChildren().addAll(enemyCard, playerCard);
        return arena;
    }

    private VBox buildControlsAndLog() {
        VBox bottom = new VBox(10);
        bottom.setPadding(new Insets(0, 18, 18, 18));

        VBox actionBox = new VBox(8);
        actionBox.getStyleClass().add("card-panel");
        Label skillsLabel = new Label("Skills");
        skillsLabel.setStyle("-fx-font-weight: bold;");
        Label utilityLabel = new Label("Bag / Switch / Run");
        utilityLabel.setStyle("-fx-font-weight: bold;");
        actionBox.getChildren().addAll(skillsLabel, skillsPane, utilityLabel, utilityPane, errorLabel);

        bottom.getChildren().addAll(actionBox, battleLog);
        return bottom;
    }

    private void refresh() {
        Battle battle = sessionService.getActiveBattle();
        if (battle == null) {
            return;
        }

        turnLabel.setText("Wild Battle — Turn " + battle.getTurnNumber());

        Monster enemy = battle.getEnemyActiveMonster();
        if (enemy != null) {
            enemyTitle.setText(enemy.getNickname() + " — Lv. " + enemy.getLevel());
            enemyMeta.setText("Types: " + formatTypes(enemy) + "  |  Status: " + enemy.getStatusEffect());
            updateHpBar(enemyHpBar, enemyHpText, enemy);
        }

        Monster player = battle.getPlayerActiveMonster();
        if (player != null) {
            playerTitle.setText(player.getNickname() + " — Lv. " + player.getLevel());
            playerMeta.setText("Types: " + formatTypes(player)
                    + "  |  Status: " + player.getStatusEffect()
                    + "  |  EXP: " + player.getExperience());
            updateHpBar(playerHpBar, playerHpText, player);
        }

        populateLegalActions(battle);
    }

    private void populateLegalActions(Battle battle) {
        skillsPane.getChildren().clear();
        utilityPane.getChildren().clear();

        List<BattleAction> legal = sessionService.getLegalPlayerActions();
        Monster playerActive = battle.getPlayerActiveMonster();

        for (BattleAction action : legal) {
            if (action.getType() == ActionType.SKILL && playerActive != null) {
                Skill skill = playerActive.getSkills().stream()
                        .filter(s -> s.getId().equals(action.getSkillId()))
                        .findFirst()
                        .orElse(null);
                if (skill != null) {
                    Button btn = new Button(String.format("%s [%s | Pow %d | PP %d/%d]",
                            skill.getName(), skill.getType(), skill.getPower(), skill.getPp(), skill.getMaxPp()));
                    btn.getStyleClass().add("primary-button");
                    btn.setOnAction(e -> submitAction(action));
                    skillsPane.getChildren().add(btn);
                }
            } else if (action.getType() == ActionType.ITEM) {
                int count = battle.getPlayerTrainer().getInventory().getItemCount(action.getItemId());
                String targetName = battle.getPlayerTrainer().getTeam().findMonsterById(action.getTargetMonsterId())
                        .map(Monster::getNickname)
                        .orElse("Wild");
                Button btn = new Button(String.format("Use %s -> %s (x%d)", action.getItemId(), targetName, count));
                btn.getStyleClass().add("accent-button");
                btn.setOnAction(e -> submitAction(action));
                utilityPane.getChildren().add(btn);
            } else if (action.getType() == ActionType.SWITCH) {
                String targetName = battle.getPlayerTrainer().getTeam().findMonsterById(action.getTargetMonsterId())
                        .map(m -> m.getNickname() + " (" + m.getCurrentHp() + "/" + m.getMaxHp() + ")")
                        .orElse(action.getTargetMonsterId());
                Button btn = new Button("Switch: " + targetName);
                btn.getStyleClass().add("secondary-button");
                btn.setOnAction(e -> submitAction(action));
                utilityPane.getChildren().add(btn);
            } else if (action.getType() == ActionType.RUN) {
                Button btn = new Button("Run");
                btn.getStyleClass().add("warning-button");
                btn.setOnAction(e -> submitAction(action));
                utilityPane.getChildren().add(btn);
            }
        }
    }

    private void submitAction(BattleAction action) {
        errorLabel.setText("");
        try {
            GameSessionService.TurnOutcome outcome = sessionService.executeBattleTurn(action);
            for (BattleEvent event : outcome.battleResult().getEvents()) {
                battleLog.appendText(event.getDescription() + "\n");
            }
            battleLog.appendText("----------------------------------------\n");

            if (!outcome.battleResult().isFinished()) {
                refresh();
                return;
            }

            handleBattleFinished(outcome);
        } catch (RuntimeException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    private void handleBattleFinished(GameSessionService.TurnOutcome outcome) {
        StringBuilder summary = new StringBuilder();
        BattleOutcome battleOutcome = outcome.battleResult().getOutcome();

        if (battleOutcome == BattleOutcome.PLAYER_WIN) {
            summary.append(outcome.captured() ? "Wild Monster captured!\n" : "Victory!\n");
            RewardResult reward = outcome.rewardResult();
            if (reward != null && reward.isRewarded()) {
                summary.append("EXP gained: ").append(reward.getExperienceAwarded()).append("\n");
                if (reward.getMoneyAwarded() > 0) {
                    summary.append("Gold gained: ").append(reward.getMoneyAwarded()).append("\n");
                }
                reward.getLevelUpsByMonsterId().forEach((id, levelUps) ->
                        levelUps.forEach(lu -> summary.append("Level Up! Lv. ")
                                .append(lu.getPreviousLevel()).append(" -> Lv. ").append(lu.getNewLevel()).append("\n")));
            }
        } else if (battleOutcome == BattleOutcome.PLAYER_LOSE) {
            summary.append("All your monsters fainted! You returned to Starter Camp and healed.");
        } else {
            summary.append("Escaped safely from battle.");
        }

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Battle Complete");
        alert.setHeaderText(battleOutcome.name());
        alert.setContentText(summary.toString());
        alert.showAndWait();

        for (Monster candidate : outcome.evolvableMonsters()) {
            promptEvolution(candidate);
        }

        navigator.showExploration();
    }

    private void promptEvolution(Monster monster) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Evolution Available!");
        confirm.setHeaderText(monster.getNickname() + " is ready to evolve!");
        confirm.setContentText("Evolve " + monster.getSpecies().getName() + " now?");
        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isPresent() && choice.get() == ButtonType.OK) {
            EvolutionResult result = sessionService.confirmEvolution(monster.getId());
            Alert done = new Alert(Alert.AlertType.INFORMATION, result.getMessage());
            done.showAndWait();
        }
    }

    private static void updateHpBar(ProgressBar bar, Label label, Monster monster) {
        double ratio = monster.getMaxHp() > 0 ? (double) monster.getCurrentHp() / monster.getMaxHp() : 0.0;
        bar.setProgress(ratio);
        bar.getStyleClass().removeAll("hp-bar", "hp-bar-low");
        bar.getStyleClass().add(ratio <= 0.3 ? "hp-bar-low" : "hp-bar");
        label.setText(String.format("%d / %d HP", monster.getCurrentHp(), monster.getMaxHp()));
    }

    private static String formatTypes(Monster monster) {
        return monster.getTypes().stream().map(Enum::name).collect(Collectors.joining("/"));
    }

    public Parent getRoot() {
        return root;
    }
}
