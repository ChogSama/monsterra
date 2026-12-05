package com.monsterra.ui.component;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.util.Duration;

/**
 * Subtle, purposeful UI transitions (140-180ms) for state reveals and screen swaps.
 * Zero continuous ambient loops, zero decorative particles, full reduced-motion compliance.
 */
public final class MenuMotion {

    private static final Interpolator EASE_OUT = Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);

    private MenuMotion() {
    }

    /**
     * Plays a brief, calm entrance fade + 6px settle when a screen or dialog opens.
     */
    public static void playGentleReveal(Node node, boolean reducedMotion) {
        if (node == null) {
            return;
        }
        if (reducedMotion) {
            node.setOpacity(1.0);
            node.setTranslateY(0.0);
            return;
        }
        node.setOpacity(0.0);
        node.setTranslateY(6.0);

        Duration dur = Duration.millis(160);
        FadeTransition fade = new FadeTransition(dur, node);
        fade.setToValue(1.0);
        fade.setInterpolator(EASE_OUT);

        TranslateTransition slide = new TranslateTransition(dur, node);
        slide.setToY(0.0);
        slide.setInterpolator(EASE_OUT);

        new ParallelTransition(fade, slide).play();
    }
}
