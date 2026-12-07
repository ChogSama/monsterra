package com.monsterra.ui.board;

import com.monsterra.ui.component.IconFactory;
import javafx.beans.property.IntegerProperty;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;

/** A 9-sliced sprite frame drawn with nearest-neighbour scaling; swap the sprite to restyle it. */
public final class NinePanel extends Region {
    private final Canvas canvas = new Canvas();
    private final int slice;
    private final IntegerProperty scale;
    private Image sprite;

    public NinePanel(String spritePath, int slice, IntegerProperty scale) {
        this.slice = slice;
        this.scale = scale;
        this.sprite = IconFactory.load(spritePath);
        canvas.setMouseTransparent(true);
        getChildren().add(canvas);
        scale.addListener((o, a, b) -> redraw());
    }

    public void setSprite(String spritePath) {
        this.sprite = IconFactory.load(spritePath);
        redraw();
    }

    @Override
    protected void layoutChildren() {
        double w = Math.max(1, getWidth());
        double h = Math.max(1, getHeight());
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
        }
        redraw();
    }

    private void redraw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 1 || h <= 1) {
            return;
        }
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        gc.clearRect(0, 0, w, h);
        double iw = sprite.getWidth();
        double ih = sprite.getHeight();
        double c = slice;
        double d = slice * scale.get();
        double mw = Math.max(0, w - 2 * d);
        double mh = Math.max(0, h - 2 * d);
        double sw = iw - 2 * c;
        double sh = ih - 2 * c;
        gc.drawImage(sprite, 0, 0, c, c, 0, 0, d, d);
        gc.drawImage(sprite, iw - c, 0, c, c, w - d, 0, d, d);
        gc.drawImage(sprite, 0, ih - c, c, c, 0, h - d, d, d);
        gc.drawImage(sprite, iw - c, ih - c, c, c, w - d, h - d, d, d);
        if (sw > 0 && mw > 0) {
            gc.drawImage(sprite, c, 0, sw, c, d, 0, mw, d);
            gc.drawImage(sprite, c, ih - c, sw, c, d, h - d, mw, d);
        }
        if (sh > 0 && mh > 0) {
            gc.drawImage(sprite, 0, c, c, sh, 0, d, d, mh);
            gc.drawImage(sprite, iw - c, c, c, sh, w - d, d, d, mh);
        }
        if (sw > 0 && sh > 0 && mw > 0 && mh > 0) {
            gc.drawImage(sprite, c, c, sw, sh, d, d, mw, mh);
        }
    }
}
