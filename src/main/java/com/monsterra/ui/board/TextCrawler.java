package com.monsterra.ui.board;

import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.util.Duration;

import java.util.function.IntSupplier;

/**
 * Message box text that types out character by character (about 55/s), then waits for a key
 * or click with a blinking arrow. {@link #advance()} first completes the line, then moves on.
 */
public final class TextCrawler {
    private final LogicalBoard board;
    private final Label label;
    private final ImageView arrow;
    private final double width;
    private final double height;
    private final IntSupplier charsPerSecond;
    private Timeline typing;
    private Timeline blink;
    private PauseTransition hold;
    private Runnable done;
    private String full = "";
    private boolean revealing;
    private boolean waiting;

    public TextCrawler(LogicalBoard board, String styleClass, double x, double y, double w, double h,
                       IntSupplier charsPerSecond) {
        this.board = board;
        this.width = w;
        this.height = h;
        this.charsPerSecond = charsPerSecond;
        label = board.paragraph("", styleClass, x, y, w);
        label.setMouseTransparent(true);
        arrow = board.image("/media/image/ui/dialog_arrow.png", x + w - 8, y + h - 8);
        arrow.setVisible(false);
        arrow.setMouseTransparent(true);
    }

    public Label label() {
        return label;
    }

    public void setPosition(double x, double y) {
        board.pos(label, x, y);
        board.pos(arrow, x + width - 8, y + height - 8);
    }

    public void setVisible(boolean visible) {
        label.setVisible(visible);
        if (!visible) {
            arrow.setVisible(false);
        }
    }

    public boolean isBusy() {
        return revealing || waiting;
    }

    /** Types the text, then waits for the player to confirm before calling {@code onDone}. */
    public void show(String text, Runnable onDone) {
        start(text, onDone, -1);
    }

    /** Types the text, holds it for {@code holdMs}, then continues on its own. */
    public void showAuto(String text, long holdMs, Runnable onDone) {
        start(text, onDone, holdMs);
    }

    /** Shows the text at once with no waiting (prompts such as "What will X do?"). */
    public void sticky(String text) {
        cancel();
        label.setText(text);
        full = text;
        arrow.setVisible(false);
    }

    public void clear() {
        sticky("");
    }

    private void start(String text, Runnable onDone, long holdMs) {
        cancel();
        full = text == null ? "" : text;
        done = onDone;
        label.setText("");
        revealing = true;
        int cps = Math.max(10, charsPerSecond.getAsInt());
        int[] shown = {0};
        if (full.isEmpty()) {
            finishReveal(holdMs);
            return;
        }
        typing = new Timeline(new KeyFrame(Duration.millis(1000.0 / cps), e -> {
            shown[0]++;
            label.setText(full.substring(0, Math.min(shown[0], full.length())));
        }));
        typing.setCycleCount(full.length());
        typing.setOnFinished(e -> finishReveal(holdMs));
        typing.play();
    }

    private void finishReveal(long holdMs) {
        revealing = false;
        label.setText(full);
        if (holdMs >= 0) {
            hold = new PauseTransition(Duration.millis(holdMs));
            hold.setOnFinished(e -> complete());
            hold.play();
            return;
        }
        waiting = true;
        arrow.setVisible(true);
        blink = new Timeline(new KeyFrame(Duration.millis(380), e -> arrow.setVisible(!arrow.isVisible())));
        blink.setCycleCount(Timeline.INDEFINITE);
        blink.play();
    }

    /** Confirm pressed / clicked. @return true if it was consumed by the crawler. */
    public boolean advance() {
        if (revealing) {
            if (typing != null) {
                typing.stop();
            }
            finishReveal(-2);   // skip the hold, wait for the next confirm
            return true;
        }
        if (waiting) {
            complete();
            return true;
        }
        return false;
    }

    private void complete() {
        waiting = false;
        arrow.setVisible(false);
        if (blink != null) {
            blink.stop();
            blink = null;
        }
        Runnable r = done;
        done = null;
        if (r != null) {
            r.run();
        }
    }

    private void cancel() {
        revealing = false;
        waiting = false;
        done = null;
        if (typing != null) {
            typing.stop();
        }
        if (blink != null) {
            blink.stop();
            blink = null;
        }
        if (hold != null) {
            hold.stop();
        }
        arrow.setVisible(false);
    }

    /** Chars per second for a settings value (SLOW / NORMAL / FAST). */
    public static int speedFor(String setting) {
        if (setting == null) {
            return 55;
        }
        return switch (setting.toUpperCase()) {
            case "SLOW", "CHẬM" -> 28;
            case "FAST", "NHANH" -> 110;
            default -> 55;
        };
    }
}
