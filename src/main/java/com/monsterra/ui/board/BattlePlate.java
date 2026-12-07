package com.monsterra.ui.board;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

import java.util.function.Supplier;

/**
 * The compact 104x47 name / level / HP plate of the battle screen, drawn from the info-box sprites at an
 * integer scale. It only mirrors values that the battle logic already keeps in plain controls, so the
 * fight code does not need to know about it.
 */
public final class BattlePlate extends Pane {
    public static final int W = 104;
    public static final int H = 47;

    private final LogicalBoard board = new LogicalBoard();
    private final Label name;
    private final Label level;
    private final Label hpText;
    private final PixelBar hp;
    private final Pane badges = new Pane();
    private final Supplier<String> elementLabel;
    private final Supplier<String> statusLabel;

    public BattlePlate(boolean player, Supplier<String> elementLabel, Supplier<String> statusLabel) {
        this.elementLabel = elementLabel;
        this.statusLabel = statusLabel;
        setMouseTransparent(true);
        prefWidthProperty().bind(board.scale().multiply(W));
        prefHeightProperty().bind(board.scale().multiply(H));
        setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        getChildren().add(board.sprite("/media/image/ui/battle/" + (player ? "info_player.png" : "info_enemy.png")));
        name = board.styled(new Label(), "pt-dark");
        board.pos(name, 8, 2);
        level = board.styled(new Label(), "pt-dark");
        board.pos(level, 78, 2);
        hp = new PixelBar(PixelBar.Kind.HP, player ? 32 : 62, 4, false, board.scale());
        board.pos(hp, 35, 19);
        hpText = board.styled(new Label(), "pt-dark");
        board.pos(hpText, 71, 30);
        board.pos(badges, 6, 29);
        Label hpTag = board.styled(new Label("HP"), "pt-light");
        hpTag.setAlignment(Pos.CENTER);
        hpTag.prefWidthProperty().bind(board.scale().multiply(24));
        board.pos(hpTag, 6, 15);
        getChildren().addAll(name, level, hpTag, hp, badges);
        if (player) {
            getChildren().add(hpText);
        }
    }

    /** Integer scale of the plate, following the window like the rest of the pixel UI. */
    public void bindScale(ObservableValue<? extends Number> scale) {
        board.scale().bind(scale);
    }

    public void setScale(int scale) {
        board.scale().unbind();
        board.scale().set(scale);
    }

    /** Follows a name, level, HP bar and "hp / max" label that something else keeps up to date. */
    public void follow(Label nameSrc, Label levelSrc, Label statusSrc,
                       javafx.scene.control.ProgressBar hpSrc, Label hpNumSrc) {
        name.setText(nameSrc.getText());
        nameSrc.textProperty().addListener((o, a, b) -> {
            name.setText(b);
            refreshBadges();
        });
        level.setText(shortLevel(levelSrc.getText()));
        levelSrc.textProperty().addListener((o, a, b) -> level.setText(shortLevel(b)));
        level.textProperty().addListener((o, a, b) -> rightAlign(level, 100, 2));
        rightAlign(level, 100, 2);
        statusSrc.textProperty().addListener((o, a, b) -> refreshBadges());
        hp.setFraction(Math.max(0, hpSrc.getProgress()));
        ReadOnlyDoubleProperty p = hpSrc.progressProperty();
        p.addListener((o, a, b) -> hp.setFraction(Math.max(0, b.doubleValue())));
        hpText.setText(compact(hpNumSrc.getText()));
        hpNumSrc.textProperty().addListener((o, a, b) -> hpText.setText(compact(b)));
        hpText.textProperty().addListener((o, a, b) -> rightAlign(hpText, 102, 30));
        rightAlign(hpText, 102, 30);
        refreshBadges();
    }

    /** Keeps a label's right edge at logical x (VT323 is ~5 logical px per character at this size). */
    private void rightAlign(Label l, double right, double y) {
        l.layoutXProperty().bind(board.scale().multiply(right - 5.0 * l.getText().length()));
        l.layoutYProperty().bind(board.scale().multiply(y));
    }

    private static String shortLevel(String t) {
        return t == null ? "" : t.replace("Lv.", "Lv");
    }

    private static String compact(String t) {
        return t == null ? "" : t.replace(" / ", "/");
    }

    public void refreshBadges() {
        badges.getChildren().clear();
        double x = 0;
        String el = elementLabel.get();
        if (el != null && !el.isBlank()) {
            String key = typeKey(el);
            x += chip(x, "chip_" + key, el.replace("HỆ ", ""));
        }
        String st = statusLabel.get();
        if (st != null && !st.isBlank()) {
            chip(x, "chip_s_" + statusKey(st), st);
        }
    }

    private static String typeKey(String label) {
        String l = label.toUpperCase();
        if (l.contains("LỬA")) return "fire";
        if (l.contains("NƯỚC")) return "water";
        if (l.contains("CỎ")) return "grass";
        if (l.contains("ĐIỆN")) return "electric";
        if (l.contains("ĐẤT")) return "earth";
        if (l.contains("GIÓ")) return "air";
        if (l.contains("SÁNG")) return "light";
        if (l.contains("TỐI")) return "dark";
        return "normal";
    }

    private static String statusKey(String label) {
        String l = label.toUpperCase();
        if (l.contains("BỎNG")) return "burn";
        if (l.contains("ĐỘC")) return "poison";
        if (l.contains("TÊ")) return "paralysis";
        if (l.contains("CHOÁNG")) return "stun";
        if (l.contains("NGỦ")) return "sleep";
        if (l.contains("BĂNG") || l.contains("ĐÓNG")) return "freeze";
        if (l.contains("CÂM")) return "silence";
        if (l.contains("HỒI")) return "regeneration";
        if (l.contains("GIÁP")) return "protection";
        if (l.contains("MIỄN")) return "immunity";
        return "evasion";
    }

    /** A coloured chip (9-slice) with its label in the game font; returns the space it takes. */
    private double chip(double x, String art, String label) {
        double w = Math.max(24, Math.round(label.length() * 6.6 + 12));
        var panel = new NinePanel(Sprites.BATTLE_DIR + art + ".png", 3, board.scale());
        panel.prefWidthProperty().bind(board.scale().multiply(w));
        panel.prefHeightProperty().bind(board.scale().multiply(14));
        panel.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        board.pos(panel, x, 0);
        Label text = board.styled(new Label(label), "pt-light");
        text.setAlignment(Pos.CENTER);
        text.prefWidthProperty().bind(board.scale().multiply(w));
        board.pos(text, x, 1);
        badges.getChildren().addAll(panel, text);
        return w + 2;
    }
}
