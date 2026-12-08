package com.monsterra.ui.board;

import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.ControlsBarText;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelUiTest {

    @BeforeAll
    static void startJavaFxToolkit() throws InterruptedException {
        CountDownLatch startup = new CountDownLatch(1);
        Platform.startup(startup::countDown);
        assertTrue(startup.await(10, TimeUnit.SECONDS));
    }

    @AfterAll
    static void stopJavaFxToolkit() {
        Platform.exit();
    }

    @Test
    void controlsBarUsesTheSharedFullWidthFooter() {
        LogicalBoard board = new LogicalBoard();
        ControlsBarText label = PixelUi.controlsBar(board, "Esc: Quay lại");

        board.resize(1280, 720);
        board.layout();

        StackPane controlsBar = (StackPane) label.getParent();
        assertTrue(board.getChildren().contains(controlsBar));
        assertEquals(1280, controlsBar.getWidth(), 0.001);
        assertEquals(40, controlsBar.getHeight(), 0.001);
        assertEquals(680, controlsBar.getLayoutY(), 0.001);
        assertTrue(label.getStyleClass().contains("controls-bar-text"));
        assertEquals(new Insets(0, 20, 0, 12), label.getPadding());
    }

    @Test
    void controlsBarUsesLightGrayPipeSeparators() {
        ControlsBarText text = new ControlsBarText("Trái  ·  Giữa  •  Phải");

        assertEquals("Trái  ", ((Text) text.getChildren().get(0)).getText());
        assertEquals("|", ((Text) text.getChildren().get(1)).getText());
        assertEquals(Color.web("#B0B0B0"), ((Text) text.getChildren().get(1)).getFill());
        assertEquals(Color.BLACK, ((Text) text.getChildren().get(0)).getFill());
        assertEquals("|", ((Text) text.getChildren().get(3)).getText());
    }

    @Test
    void controlsBarKeepsRightInsetWhenGbaMetaStyleIsApplied() throws InterruptedException {
        CountDownLatch cssApplied = new CountDownLatch(1);
        AtomicReference<Insets> padding = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();

        Platform.runLater(() -> {
            try {
                Label label = new Label("Esc: Quay lại");
                label.getStyleClass().add("gba-menu-meta");
                StackPane controlsBar = IconFactory.createControlsBar(label);
                Scene scene = new Scene(new StackPane(controlsBar), 800, 600);
                scene.getStylesheets().add(PixelUiTest.class.getResource("/ui/css/app.css").toExternalForm());
                scene.getRoot().applyCss();
                padding.set(label.getPadding());
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                cssApplied.countDown();
            }
        });

        assertTrue(cssApplied.await(10, TimeUnit.SECONDS));
        if (failure.get() != null) {
            throw new AssertionError("Could not apply the controls-bar stylesheet", failure.get());
        }
        assertEquals(20, padding.get().getRight(), 0.001);
    }
}