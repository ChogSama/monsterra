package com.monsterra.ui.screen;

import com.monsterra.ui.component.IconFactory;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SecondaryScreensTest {

    @Test
    void controlsBarFillsWindowWidthAndSitsFlushAtTheBottom() {
        Region controlsBar = new Region();
        IconFactory.configureControlsBar(controlsBar);
        StackPane root = new StackPane(controlsBar);

        root.resize(1920, 1080);
        root.layout();

        assertEquals(1920, controlsBar.getWidth(), 0.001);
        assertEquals(40, controlsBar.getHeight(), 0.001);
        assertEquals(1040, controlsBar.getLayoutY(), 0.001);
    }
}