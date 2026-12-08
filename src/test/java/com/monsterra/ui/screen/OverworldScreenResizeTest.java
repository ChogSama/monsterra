package com.monsterra.ui.screen;

import javafx.scene.canvas.Canvas;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverworldScreenResizeTest {

    @Test
    void canvasSizedForFullscreenDoesNotKeepTheOverworldRootFromShrinking() {
        Canvas worldCanvas = new Canvas(1920, 1080);
        StackPane overworldRoot = new StackPane(worldCanvas);
        OverworldScreen.configureResizableRoot(overworldRoot);
        StackPane contentHost = new StackPane(overworldRoot);

        contentHost.resize(860, 560);
        contentHost.layout();
        overworldRoot.layout();

        assertEquals(860, overworldRoot.getWidth(), 0.01);
        assertEquals(560, overworldRoot.getHeight(), 0.01);
    }
}