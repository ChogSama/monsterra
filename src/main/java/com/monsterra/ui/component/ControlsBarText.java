package com.monsterra.ui.component;

import javafx.geometry.Insets;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;

/** Rich text for a controls bar, with muted separators between instructions. */
public final class ControlsBarText extends TextFlow {
    private static final Color TEXT_COLOR = Color.BLACK;
    private static final Color SEPARATOR_COLOR = Color.web("#B0B0B0");

    public ControlsBarText(String text) {
        getStyleClass().add("controls-bar-text");
        setTextAlignment(TextAlignment.RIGHT);
        setPadding(new Insets(0, 20, 0, 12));
        setMaxWidth(Double.MAX_VALUE);
        setMaxHeight(Region.USE_PREF_SIZE);
        setText(text);
    }

    public void setText(String text) {
        getChildren().clear();
        String value = text == null ? "" : text.replace('·', '|').replace('•', '|');
        int segmentStart = 0;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) == '|') {
                addSegment(value.substring(segmentStart, i));
                Text separator = new Text("|");
                separator.getStyleClass().add("controls-bar-separator");
                separator.setFill(SEPARATOR_COLOR);
                getChildren().add(separator);
                segmentStart = i + 1;
            }
        }
        addSegment(value.substring(segmentStart));
    }

    private void addSegment(String value) {
        if (value.isEmpty()) {
            return;
        }
        Text segment = new Text(value);
        segment.getStyleClass().add("controls-bar-segment");
        segment.setFill(TEXT_COLOR);
        getChildren().add(segment);
    }
}