package com.monsterra.ui.board;

import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

/** A small coloured chip (9-slice art) with a short white label, for types and status effects. */
public final class TypeChip {
    public static final double H = 11;
    /** Text is drawn at 3/4 of the normal pixel-font size so it fits inside the chip. */
    private static final double TEXT = 0.62;

    private TypeChip() {
    }

    public static double widthFor(String label) {
        return Math.max(17, Math.round(label.length() * 5.0 + 5));
    }

    public static Pane type(LogicalBoard board, Type type) {
        return make(board, "chip_" + type.name().toLowerCase(), Sprites.typeName(type));
    }

    public static Pane status(LogicalBoard board, StatusEffect status) {
        return make(board, "chip_s_" + status.name().toLowerCase(), Sprites.statusName(status));
    }

    /** Chip at the origin of its own pane; place the pane with {@code board.pos}. */
    public static Pane make(LogicalBoard board, String art, String label) {
        double w = widthFor(label);
        Pane box = new Pane();
        box.setMouseTransparent(true);
        NinePanel panel = new NinePanel(Sprites.BATTLE_DIR + art + ".png", 3, board.scale());
        panel.prefWidthProperty().bind(board.scale().multiply(w));
        panel.prefHeightProperty().bind(board.scale().multiply(H));
        panel.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Label text = smallText(board, label);
        text.setAlignment(Pos.CENTER);
        text.prefWidthProperty().bind(board.scale().multiply(w));
        text.prefHeightProperty().bind(board.scale().multiply(H));
        box.getChildren().addAll(panel, text);
        return box;
    }

    /** A white label at 3/4 size. */
    public static Label smallText(LogicalBoard board, String s) {
        Label l = new Label(s);
        l.getStyleClass().add("pt-light");
        l.styleProperty().bind(Bindings.createStringBinding(
                () -> "-fx-font-size: " + LogicalBoard.fontPx(board.scale().get()) * TEXT + "px;", board.scale()));
        l.translateYProperty().bind(board.scale().multiply(0.0));
        l.setMouseTransparent(true);
        return l;
    }
}
