package com.monsterra.ui.board;

import com.monsterra.ui.component.IconFactory;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

/**
 * HP / EXP bar built from sprites: an optional 9-sliced track plus a stretched fill tile.
 * HP bars switch green / yellow / red at 50% and 20%.
 */
public final class PixelBar extends Pane {
    public enum Kind { HP, EXP }

    private static final String DIR = "/media/image/ui/battle/";

    private final Kind kind;
    private final double logicalWidth;
    private final double logicalHeight;
    private final IntegerProperty scale;
    private final ImageView fill = new ImageView();
    private final DoubleProperty value = new SimpleDoubleProperty(1.0);
    private Timeline running;

    /**
     * @param withTrack draw the dark track too (false when the track is part of a bigger sprite)
     */
    public PixelBar(Kind kind, double logicalWidth, double logicalHeight, boolean withTrack, IntegerProperty scale) {
        this.kind = kind;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        this.scale = scale;
        setMouseTransparent(true);
        prefWidthProperty().bind(scale.multiply(logicalWidth));
        prefHeightProperty().bind(scale.multiply(logicalHeight));
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        double inset = 0;
        if (withTrack) {
            NinePanel track = new NinePanel(DIR + "bar_track.png", 1, scale);
            track.prefWidthProperty().bind(prefWidthProperty());
            track.prefHeightProperty().bind(prefHeightProperty());
            getChildren().add(track);
            inset = 1;
        }
        fill.setSmooth(false);
        fill.setPreserveRatio(false);
        fill.layoutXProperty().bind(scale.multiply(inset));
        fill.layoutYProperty().bind(scale.multiply(inset));
        fill.fitHeightProperty().bind(scale.multiply(logicalHeight - 2 * inset));
        fill.fitWidthProperty().bind(scale.multiply(logicalWidth - 2 * inset).multiply(value));
        getChildren().add(fill);
        value.addListener((o, a, b) -> refreshColour());
        refreshColour();
    }

    public static double hpFraction(int current, int max) {
        return max <= 0 ? 0 : Math.clamp((double) current / max, 0.0, 1.0);
    }

    /** Which fill sprite an HP fraction uses. */
    public static String hpFillName(double fraction) {
        return fraction > 0.5 ? "hp_green.png" : fraction > 0.2 ? "hp_yellow.png" : "hp_red.png";
    }

    private void refreshColour() {
        String name = kind == Kind.EXP ? "exp_fill.png" : hpFillName(value.get());
        Image img = IconFactory.load(DIR + name);
        if (fill.getImage() != img) {
            fill.setImage(img);
        }
        fill.setVisible(value.get() > 0.0005);
    }

    public double getFraction() {
        return value.get();
    }

    public void setFraction(double fraction) {
        stop();
        value.set(Math.clamp(fraction, 0.0, 1.0));
    }

    /** Smoothly moves the bar; the duration scales with the distance travelled. */
    public void animateTo(double fraction, Runnable done) {
        double target = Math.clamp(fraction, 0.0, 1.0);
        stop();
        double ms = 120 + 900 * Math.abs(target - value.get());
        running = new Timeline(new KeyFrame(Duration.millis(ms), new KeyValue(value, target, Interpolator.LINEAR)));
        running.setOnFinished(e -> {
            running = null;
            if (done != null) {
                done.run();
            }
        });
        running.play();
    }

    public void stop() {
        if (running != null) {
            running.stop();
            running = null;
        }
    }

    public double logicalWidth() {
        return logicalWidth;
    }

    public double logicalHeight() {
        return logicalHeight;
    }

    public IntegerProperty scale() {
        return scale;
    }
}
