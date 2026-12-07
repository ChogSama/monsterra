package com.monsterra.ui.screen;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.domain.mechanic.progression.AscensionResult;
import com.monsterra.ui.board.ChoiceMenu;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.board.TextCrawler;
import com.monsterra.ui.component.ControlsBarText;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.List;

/** Breakthrough: white-out flashes around the sprite, ĐỘT PHÁ / HỦY choice, then the ascension is applied. */
public final class EvolutionScreen {
    private final LogicalBoard board = new LogicalBoard();
    private final Monster monster;
    private final GameSessionUseCase service;
    private AscensionResult result;
    private final Runnable onDone;
    private final ImageView sprite;
    private final ColorAdjust white = new ColorAdjust();
    private final Region flash = new Region();
    private final TextCrawler text;
    private final ChoiceMenu choice;
    private final StackPane host = new StackPane();
    private final Node panelChoice;
    private final ControlsBarText controls;
    private boolean busy = true;
    private boolean cancelled;

    private EvolutionScreen(Monster monster, GameSessionUseCase service, Runnable onDone) {
        this.monster = monster;
        this.service = service;
        this.onDone = onDone;
        PixelUi.backdrop(board);
        board.panel(PixelUi.DARK, 4, 144, 312, 32, 8);
        sprite = board.sprite(Sprites.battle(monster.getSpecies().getId(), "front"));
        sprite.setEffect(white);
        sprite.fitWidthProperty().bind(board.scale().multiply(64));
        sprite.fitHeightProperty().bind(board.scale().multiply(64));
        sprite.setSmooth(true);
        board.put(sprite, 128, 36);
        flash.setStyle("-fx-background-color: white;");
        flash.setOpacity(0);
        flash.setMouseTransparent(true);
        flash.prefWidthProperty().bind(board.scale().multiply(LogicalBoard.W));
        flash.prefHeightProperty().bind(board.scale().multiply(LogicalBoard.H));
        panelChoice = board.panel(PixelUi.DIALOG, 232, 96, 80, 44, 8);
        panelChoice.setVisible(false);
        choice = new ChoiceMenu(board, 240, 102, 1, 70, 16, "pt-dark");
        text = new TextCrawler(board, "pt-light", 12, 149, 296, 26, () -> 3);
        controls = PixelUi.controlsBar(board, "Enter / Space / E: Tiếp tục");
        board.pane().getChildren().add(flash);
        choice.setVisible(false);
        host.getChildren().add(board);
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, sc) -> {
            if (sc != null) {
                javafx.application.Platform.runLater(board::requestFocus);
            }
        });
    }

    public static Node create(Monster monster, GameSessionUseCase service, Runnable onDone) {
        EvolutionScreen s = new EvolutionScreen(monster, service, onDone);
        s.start();
        return s.host;
    }

    private void start() {
        String from = PixelUi.name(monster);
        text.show("Gì vậy? " + from + " đang đột phá!", () -> {
            choice.setItems(List.of("ĐỘT PHÁ", "HỦY"));
            choice.reset();
            choice.setListener(new ChoiceMenu.Listener() {
                @Override
                public void onChoose(int index) {
                    if (index == 0) {
                        evolve();
                    } else {
                        cancel();
                    }
                }

                @Override
                public void onCancel() {
                    cancel();
                }
            });
            choice.setVisible(true);
            if (panelChoice != null) {
                panelChoice.setVisible(true);
            }
            busy = false;
            controls.setText("↑↓ Chọn  ·  Enter Xác nhận  ·  Esc Hủy");
        });
    }

    private void closeChoice() {
        busy = true;
        choice.setVisible(false);
        if (panelChoice != null) {
            panelChoice.setVisible(false);
        }
    }

    private void cancel() {
        closeChoice();
        cancelled = true;
        controls.setText("Enter / Space / E: Tiếp tục");
        text.show("Hừm? " + PixelUi.name(monster) + " đã ngừng đột phá.", () -> onDone.run());
    }

    private void evolve() {
        closeChoice();
        controls.setText("Đang đột phá...");
        String from = PixelUi.name(monster);
        Timeline blink = new Timeline();
        // alternate white silhouette / flash, the sprite swaps at the brightest point
        for (int i = 0; i < 8; i++) {
            final int n = i;
            blink.getKeyFrames().add(new KeyFrame(Duration.millis(i * 220), e -> {
                white.setBrightness(n % 2 == 0 ? 1.0 : 0.0);
                flash.setOpacity(n % 2 == 0 ? 0.0 : 0.0);
            }));
        }
        blink.getKeyFrames().add(new KeyFrame(Duration.millis(1900), e -> flash.setOpacity(1)));
        blink.getKeyFrames().add(new KeyFrame(Duration.millis(2100), e -> {
            result = service.ascendMonster(monster.getId());
            white.setBrightness(1.0);
        }));
        blink.getKeyFrames().add(new KeyFrame(Duration.millis(2500), e -> {
            flash.setOpacity(0);
            white.setBrightness(0.0);
        }));
        blink.setOnFinished(e -> {
            String msg = result != null && result.isSuccess()
                    ? "Chúc mừng! " + from + " đã đạt Cấp đột phá A" + result.newPhase() + "!"
                    : "Không thể đột phá: " + (result == null ? "" : result.message());
            controls.setText("Enter / Space / E: Tiếp tục");
            text.show(msg, () -> {
                PauseTransition pause = new PauseTransition(Duration.millis(400));
                pause.setOnFinished(x -> onDone.run());
                pause.play();
            });
        });
        blink.play();
    }

    private void onKey(KeyEvent e) {
        if (busy) {
            if (PixelUi.isConfirm(e.getCode())) {
                text.advance();
            }
        } else {
            choice.handleKey(e);
        }
        e.consume();
    }
}
