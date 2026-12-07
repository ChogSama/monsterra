package com.monsterra.ui.screen;

import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.ui.board.LevelUpCard;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.component.ControlsBarText;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;

import java.util.List;

/** Displays the stat growth for each level gained from EXP Candy. */
public final class LevelUpScreen {
    private final LogicalBoard board = new LogicalBoard();
    private final StackPane host = new StackPane();
    private final Pane content = new Pane();
    private final Monster monster;
    private final List<LevelUpResult> levels;
    private final Runnable onClose;
    private Node card;
    private ControlsBarText hint;
    private int index;

    private LevelUpScreen(Monster monster, List<LevelUpResult> levels, Runnable onClose) {
        this.monster = monster;
        this.levels = List.copyOf(levels);
        this.onClose = onClose;
    }

    public static Node create(Monster monster, List<LevelUpResult> levels, Runnable onClose) {
        LevelUpScreen screen = new LevelUpScreen(monster, levels, onClose);
        screen.build();
        return screen.host;
    }

    private void build() {
        host.getChildren().add(board);
        PixelUi.backdrop(board);
        board.pane().getChildren().add(content);
        hint = PixelUi.controlsBar(board, "");
        ImageView sprite = board.sprite(Sprites.monster(monster.getSpecies().getId(), "front"));
        board.pos(sprite, 28, 54);
        content.getChildren().add(sprite);
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, scene) -> {
            if (scene != null) {
                javafx.application.Platform.runLater(board::requestFocus);
            }
        });
        render();
    }

    private void render() {
        content.getChildren().removeIf(node -> node instanceof Label);
        if (card != null) {
            board.pane().getChildren().remove(card);
        }
        LevelUpResult result = levels.get(index);
        content.getChildren().add(label(PixelUi.name(monster) + " LÊN CẤP!", "pt-gold", 12, 20));
        content.getChildren().add(label("Lv" + result.getPreviousLevel() + " → Lv" + result.getNewLevel(),
                "pt-light", 14, 126));
        content.getChildren().add(label((index + 1) + "/" + levels.size(), "pt-light", 284, 20));
        card = LevelUpCard.create(board, result, 176, 50);
        hint.setText(index + 1 < levels.size()
                ? "Enter: Xem cấp tiếp theo  ·  Esc: Đóng"
                : "Enter / Esc: Đóng");
    }

    private Label label(String text, String style, double x, double y) {
        return board.pos(board.styled(new Label(text), style), x, y);
    }

    private void onKey(KeyEvent event) {
        if (PixelUi.isConfirm(event.getCode()) && index + 1 < levels.size()) {
            index++;
            render();
        } else if (PixelUi.isConfirm(event.getCode()) || PixelUi.isCancel(event.getCode())) {
            onClose.run();
        }
        event.consume();
    }
}