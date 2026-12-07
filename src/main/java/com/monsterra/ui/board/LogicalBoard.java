package com.monsterra.ui.board;

import com.monsterra.ui.component.IconFactory;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

/**
 * A 320x200 "logical pixel" canvas shown at an integer scale and expanded to fill the window.
 * Every node is placed in logical pixels and bound to the scale, so resizing the window re-lays-out
 * without re-building anything.
 */
public class LogicalBoard extends StackPane {
    public static final int W = 320;
    public static final int H = 200;

    private final IntegerProperty scale = new SimpleIntegerProperty(3);
    private final Pane board = new Pane();

    public LogicalBoard() {
        getStyleClass().add("board-root");
        setSnapToPixel(false);
        board.prefWidthProperty().bind(scale.multiply(W));
        board.prefHeightProperty().bind(scale.multiply(H));
        board.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        board.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(board.prefWidthProperty());
        clip.heightProperty().bind(board.prefHeightProperty());
        board.setClip(clip);
        getChildren().add(board);
        // Keep the scaled content's preferred size from becoming the window's minimum size.
        // Otherwise a fullscreen scale can prevent the board from shrinking when the window restores.
        setMinSize(0, 0);
        widthProperty().addListener((o, a, b) -> refit());
        heightProperty().addListener((o, a, b) -> refit());
        setFocusTraversable(true);
    }

    private void refit() {
        scale.set(fit(getWidth(), getHeight()));
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        if (board.getWidth() > 0 && board.getHeight() > 0) {
            board.setScaleX(getWidth() / board.getWidth());
            board.setScaleY(getHeight() / board.getHeight());
        }
    }

    /** Largest integer scale that fits the window, never below 2. */
    public static int fit(double width, double height) {
        if (width <= 0 || height <= 0) {
            return 3;
        }
        return Math.max(2, (int) Math.floor(Math.min(width / W, height / H)));
    }

    /** VT323 only stays crisp on multiples of its 12.5 px grid; the em is kept at ~12.5 logical pixels. */
    public static double fontPx(int scale) {
        return 12.5 * Math.max(2, scale);
    }

    public IntegerProperty scale() {
        return scale;
    }

    public Pane pane() {
        return board;
    }

    /** Places a node at logical coordinates, following the scale. */
    public <T extends Node> T put(T node, double x, double y) {
        node.layoutXProperty().bind(scale.multiply(x));
        node.layoutYProperty().bind(scale.multiply(y));
        board.getChildren().add(node);
        return node;
    }

    /** Like {@link #put} but without adding (for nodes inside another pane). */
    public <T extends Node> T pos(T node, double x, double y) {
        node.layoutXProperty().bind(scale.multiply(x));
        node.layoutYProperty().bind(scale.multiply(y));
        return node;
    }

    public ImageView image(String path, double x, double y) {
        ImageView view = sprite(path);
        return put(view, x, y);
    }

    /** A pixel-sharp ImageView whose size follows the scale (image pixels = logical pixels). */
    public ImageView sprite(String path) {
        Image img = IconFactory.load(path);
        ImageView view = new ImageView();
        view.setSmooth(false);
        view.setPreserveRatio(false);
        // pre-scale by whole pixels so the scene graph never resamples (no blur at any scale)
        Image[] ours = new Image[1];
        Runnable refresh = () -> {
            // never overwrite an image the caller swapped in (e.g. the next monster)
            if (ours[0] == null || view.getImage() == ours[0]) {
                ours[0] = nearest(img, scale.get());
                view.setImage(ours[0]);
            }
        };
        refresh.run();
        scale.addListener((o, a, b) -> refresh.run());
        return view;
    }

    /** A sprite sheet shown one frame at a time through a viewport; size follows the scale. */
    public ImageView sheet(String path, int frameW, int frameH) {
        ImageView view = new ImageView(IconFactory.load(path));
        view.setSmooth(false);
        view.setPreserveRatio(false);
        view.setViewport(new javafx.geometry.Rectangle2D(0, 0, frameW, frameH));
        view.fitWidthProperty().bind(scale.multiply(frameW));
        view.fitHeightProperty().bind(scale.multiply(frameH));
        return put(view, 0, 0);
    }

    /** Nearest-neighbour enlargement by a whole factor. */
    static Image nearest(Image src, int k) {
        int w = (int) src.getWidth();
        int h = (int) src.getHeight();
        javafx.scene.image.WritableImage out = new javafx.scene.image.WritableImage(w * k, h * k);
        javafx.scene.image.PixelReader in = src.getPixelReader();
        javafx.scene.image.PixelWriter wr = out.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = in.getArgb(x, y);
                for (int dy = 0; dy < k; dy++) {
                    for (int dx = 0; dx < k; dx++) {
                        wr.setArgb(x * k + dx, y * k + dy, argb);
                    }
                }
            }
        }
        return out;
    }

    public Label label(String text, String styleClass, double x, double y) {
        return put(styled(new Label(text), styleClass), x, y);
    }

    /** Applies a style class and the scale-matched pixel font size. */
    public <L extends Label> L styled(L label, String styleClass) {
        return styled(label, styleClass, 1.0);
    }

    /** Applies a style class and a scaled pixel font size adjustment. */
    public <L extends Label> L styled(L label, String styleClass, double fontScale) {
        label.getStyleClass().add(styleClass);
        label.styleProperty().bind(Bindings.createStringBinding(
                () -> "-fx-font-size: " + (fontPx(scale.get()) * fontScale) + "px;", scale));
        label.setMouseTransparent(true);
        return label;
    }

    /** Wrapped paragraph in a logical-pixel box. */
    public Label paragraph(String text, String styleClass, double x, double y, double w) {
        return paragraph(text, styleClass, x, y, w, 1.0);
    }

    public Label paragraph(String text, String styleClass, double x, double y, double w, double fontScale) {
        Label l = styled(new Label(text), styleClass, fontScale);
        put(l, x, y);
        l.setWrapText(true);
        l.prefWidthProperty().bind(scale.multiply(w));
        l.maxWidthProperty().bind(scale.multiply(w));
        return l;
    }

    public NinePanel panel(String sprite, double x, double y, double w, double h, int slice) {
        NinePanel p = new NinePanel(sprite, slice, scale);
        p.prefWidthProperty().bind(scale.multiply(w));
        p.prefHeightProperty().bind(scale.multiply(h));
        p.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        p.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return put(p, x, y);
    }
}
