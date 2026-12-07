package com.monsterra.ui.controller;

import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainMenuControllerTest {

    @Test
    void scalesTheMenuToFitWhenTheWindowIsRestoredSmaller() {
        double scale = MainMenuController.menuScale(860, 560);

        assertTrue(scale < 1);
        assertTrue(1080 * scale <= 860);
        assertTrue(680 * scale <= 560);
    }

    @Test
    void keepsDefaultSizeAndScalesUpForFullscreen() {
        assertEquals(1, MainMenuController.menuScale(1080, 680), 0.001);
        assertEquals(1080.0 / 680, MainMenuController.menuScale(1920, 1080), 0.001);
    }

    @Test
    void fixedDesignSizeDoesNotForceTheWindowRootToStayLarge() {
        StackPane root = new StackPane();
        BorderPane menu = new BorderPane();
        root.getChildren().add(menu);

        MainMenuController.configureMenuSizing(root, menu);

        assertEquals(0, root.minWidth(-1), 0.001);
        assertEquals(0, root.minHeight(-1), 0.001);
        assertEquals(1080, menu.minWidth(-1), 0.001);
        assertEquals(680, menu.minHeight(-1), 0.001);
    }
}