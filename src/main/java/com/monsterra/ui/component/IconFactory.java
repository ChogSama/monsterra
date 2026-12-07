package com.monsterra.ui.component;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.Text;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads transparent PNG pixel-art sprites (/media/image/ui/) with nearest-neighbor sharpness
 * (setSmooth(false) / setImageSmoothing(false)) and builds plaque buttons & pixel-outlined labels.
 */
public final class IconFactory {

    private static final Map<String, Image> CACHE = new HashMap<>();

    private IconFactory() {
    }

    public static Image load(String resourcePath) {
        return CACHE.computeIfAbsent(resourcePath, path -> {
            try (InputStream in = IconFactory.class.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IllegalStateException("Missing sprite resource: " + path);
                }
                return new Image(in);
            } catch (Exception e) {
                throw new RuntimeException("Failed to load sprite: " + path, e);
            }
        });
    }

    /**
     * First 32x32 frame of a monster's icon sheet (ART_SPEC 2.3), shown at an integer scale.
     * Accepts the monster's front sprite path ({@code .../monsters/<species>/front.png}).
     */
    public static ImageView createMonsterIcon(String frontSpritePath, int scale) {
        String iconPath = frontSpritePath.replace("front.png", "icon.png");
        ImageView view = new ImageView(load(iconPath));
        view.setSmooth(false);
        view.setViewport(new javafx.geometry.Rectangle2D(0, 0, 32, 32));
        view.setFitWidth(32.0 * scale);
        view.setFitHeight(32.0 * scale);
        return view;
    }

    public static ImageView createPixelSprite(String resourcePath, double fitWidth, double fitHeight) {
        ImageView view = new ImageView(load(resourcePath));
        view.setSmooth(false);
        view.setPreserveRatio(true);
        if (fitWidth > 0) {
            view.setFitWidth(fitWidth);
        }
        if (fitHeight > 0) {
            view.setFitHeight(fitHeight);
        }
        return view;
    }

    /**
     * Reusable nearest-neighbor Sunset Valley PNG backdrop pane for both Main Menu and secondary screens.
     */
    public static Pane createSunsetBackdropPane() {
        Image bgImage = load("/media/image/main-menu-bg.png");
        Canvas canvas = new Canvas();
        canvas.setMouseTransparent(true);

        Pane pane = new Pane(canvas);
        pane.setMouseTransparent(true);

        Runnable redraw = () -> {
            double w = Math.max(1, pane.getWidth());
            double h = Math.max(1, pane.getHeight());
            canvas.setWidth(w);
            canvas.setHeight(h);

            GraphicsContext gc = canvas.getGraphicsContext2D();
            gc.setImageSmoothing(false);
            gc.clearRect(0, 0, w, h);

            if (bgImage != null && bgImage.getWidth() > 0) {
                double scale = Math.max(w / bgImage.getWidth(), h / bgImage.getHeight());
                double drawW = Math.ceil(bgImage.getWidth() * scale);
                double drawH = Math.ceil(bgImage.getHeight() * scale);
                double dx = Math.floor((w - drawW) * 0.5);
                double dy = Math.floor((h - drawH) * 0.5);
                gc.drawImage(bgImage, dx, dy, drawW, drawH);
            }
        };

        pane.widthProperty().addListener((obs, o, n) -> redraw.run());
        pane.heightProperty().addListener((obs, o, n) -> redraw.run());
        return pane;
    }

    public static ImageView createLogoEmblem(double fitWidth) {
        return createPixelSprite("/media/image/ui/logo_monsterra.png", fitWidth, 0);
    }

    public static ImageView createVolumeOnIcon() {
        return createPixelSprite("/media/image/ui/icon_sound_on.png", 18, 18);
    }

    public static ImageView createVolumeMutedIcon() {
        return createPixelSprite("/media/image/ui/icon_sound_off.png", 18, 18);
    }

    public static ImageView createHelpIcon() {
        return createPixelSprite("/media/image/ui/icon_help.png", 16, 16);
    }

    public static ImageView createBackIcon() {
        return createPixelSprite("/media/image/ui/icon_back.png", 16, 16);
    }

    public static ImageView createGearIcon() {
        return createPixelSprite("/media/image/ui/icon_gear.png", 26, 26);
    }

    public static ImageView createBagIcon() {
        return createPixelSprite("/media/image/ui/icon_bag.png", 26, 26);
    }

    public static ImageView createTrophyIcon() {
        return createPixelSprite("/media/image/ui/icon_trophy.png", 26, 26);
    }

    public static ImageView createMailIcon() {
        return createPixelSprite("/media/image/ui/icon_mail.png", 26, 26);
    }

    /**
     * Wraps a single complete PNG icon-button sprite (such as the 4 detailed wooden corner buttons)
     * with nearest-neighbor sharpness and lively golden hover highlight.
     */
    public static void buildSpriteOnlyButton(
            ButtonBase button,
            String spritePath,
            double width,
            double height,
            String accessibleLabel
    ) {
        ImageView view = new ImageView(load(spritePath));
        view.setSmooth(false);
        view.setPreserveRatio(false);
        view.setFitWidth(width);
        view.setFitHeight(height);

        button.setText("");
        button.setAccessibleText(accessibleLabel);
        button.setGraphic(view);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setMinSize(width, height);
        button.setPrefSize(width, height);
        button.setMaxSize(width, height);

        attachGoldenHoverEffect(button);
    }

    /**
     * Composes a crisp nearest-neighbor PNG plaque sprite + centered overlay (sharp pixel text or icon)
     * directly inside a Button's graphic StackPane so CSS can never wipe out the plaque box,
     * with warm golden hover highlight + press feedback.
     */
    public static void buildPlaqueButton(
            ButtonBase button,
            String plaqueSpritePath,
            double width,
            double height,
            Node foregroundContent,
            String accessibleLabel
    ) {
        ImageView plaqueView = new ImageView(load(plaqueSpritePath));
        plaqueView.setSmooth(false);
        plaqueView.setPreserveRatio(false);
        plaqueView.setFitWidth(width);
        plaqueView.setFitHeight(height);

        StackPane layered = new StackPane(plaqueView, foregroundContent);
        layered.setAlignment(Pos.CENTER);
        layered.setMinSize(width, height);
        layered.setPrefSize(width, height);
        layered.setMaxSize(width, height);

        button.setText("");
        button.setAccessibleText(accessibleLabel);
        button.setGraphic(layered);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setMinSize(width, height);
        button.setPrefSize(width, height);
        button.setMaxSize(width, height);

        attachGoldenHoverEffect(button);
    }

    private static void attachGoldenHoverEffect(ButtonBase button) {
        ColorAdjust adjust = new ColorAdjust();
        DropShadow hoverRim = new DropShadow();
        hoverRim.setColor(Color.web("#FFE28A", 0.85));
        hoverRim.setRadius(10.0);
        hoverRim.setSpread(0.32);
        hoverRim.setInput(adjust);

        button.setEffect(adjust);

        Runnable sync = () -> {
            if (button.isPressed()) {
                adjust.setBrightness(-0.12);
                adjust.setSaturation(0.05);
                button.setEffect(adjust);
            } else if (button.isHover() || button.isFocused()) {
                adjust.setBrightness(0.15);
                adjust.setSaturation(0.12);
                button.setEffect(hoverRim);
            } else {
                adjust.setBrightness(0.0);
                adjust.setSaturation(0.0);
                button.setEffect(adjust);
            }
        };
        button.hoverProperty().addListener((obs, o, n) -> sync.run());
        button.focusedProperty().addListener((obs, o, n) -> sync.run());
        button.pressedProperty().addListener((obs, o, n) -> sync.run());
    }

    /**
     * Wraps a subscreen panel in Kenney's genuine 9-sliced 16-bit Pixel RPG Parchment Window
     * with crisp nearest-neighbor scaling (setImageSmoothing(false)).
     */
    public static StackPane createNineSlicePanel(String spritePath, Region content, int sliceSrcPx, int scale) {
        Image sprite = load(spritePath);
        Canvas bgCanvas = new Canvas();
        bgCanvas.setMouseTransparent(true);

        return new StackPane(bgCanvas, content) {
            @Override
            protected void layoutChildren() {
                super.layoutChildren();
                double w = Math.max(1, getWidth());
                double h = Math.max(1, getHeight());
                if (bgCanvas.getWidth() != w || bgCanvas.getHeight() != h) {
                    bgCanvas.setWidth(w);
                    bgCanvas.setHeight(h);
                }
                GraphicsContext gc = bgCanvas.getGraphicsContext2D();
                gc.setImageSmoothing(false);
                gc.clearRect(0, 0, w, h);
                drawNineSlice(gc, sprite, 0, 0, w, h, sliceSrcPx, scale);
            }
        };
    }

    public static StackPane createControlsBar(Region content) {
        StackPane controlsBar = createNineSlicePanel(
                "/media/image/ui/panel_dialog.png", content, 8, 2);
        if (content instanceof ControlsBarText text) {
            text.setMaxWidth(Double.MAX_VALUE);
            text.setTextAlignment(TextAlignment.RIGHT);
            text.setPadding(new Insets(0, 20, 0, 12));
        } else if (content instanceof Label label) {
            label.getStyleClass().add("controls-bar-text");
            label.setMaxWidth(Double.MAX_VALUE);
            label.setAlignment(Pos.CENTER_RIGHT);
            label.setTextAlignment(TextAlignment.RIGHT);
            label.setPadding(new Insets(0, 20, 0, 12));
        }
        configureControlsBar(controlsBar);
        return controlsBar;
    }

    public static void configureControlsBar(Region controlsBar) {
        controlsBar.setPrefHeight(40);
        controlsBar.setMinHeight(40);
        controlsBar.setMaxHeight(40);
        controlsBar.setMinWidth(0);
        controlsBar.setMaxWidth(Double.MAX_VALUE);
        controlsBar.setMouseTransparent(true);
        StackPane.setAlignment(controlsBar, Pos.BOTTOM_CENTER);
        StackPane.setMargin(controlsBar, Insets.EMPTY);
    }

    /**
     * Creates a lively 16-bit Red RPG Ribbon Header Banner with crisp Pixelcraft title text.
     */
    public static StackPane createRibbonBanner(String titleText, double width) {
        ImageView ribbon = createPixelSprite("/media/image/ui/banner_ribbon.png", width, 0);
        Node label = createSharpPixelLabel(17.0, 2.2, titleText);
        label.setTranslateY(-2);
        StackPane sp = new StackPane(ribbon, label);
        sp.setAlignment(Pos.CENTER);
        return sp;
    }

    private static void drawNineSlice(
            GraphicsContext gc, Image img, double x, double y, double dstW, double dstH, int sliceSrc, int scale
    ) {
        double sw = img.getWidth();
        double sh = img.getHeight();
        double s = sliceSrc;
        double d = Math.min(s * scale, Math.min(dstW * 0.45, dstH * 0.45));
        double srcCW = sw - 2 * s;
        double srcCH = sh - 2 * s;
        double dstCW = Math.max(0, dstW - 2 * d);
        double dstCH = Math.max(0, dstH - 2 * d);

        gc.drawImage(img, 0, 0, s, s, x, y, d, d);
        gc.drawImage(img, sw - s, 0, s, s, x + dstW - d, y, d, d);
        gc.drawImage(img, 0, sh - s, s, s, x, y + dstH - d, d, d);
        gc.drawImage(img, sw - s, sh - s, s, s, x + dstW - d, y + dstH - d, d, d);

        if (dstCW > 0) {
            gc.drawImage(img, s, 0, srcCW, s, x + d, y, dstCW, d);
            gc.drawImage(img, s, sh - s, srcCW, s, x + d, y + dstH - d, dstCW, d);
        }
        if (dstCH > 0) {
            gc.drawImage(img, 0, s, s, srcCH, x, y + d, d, dstCH);
            gc.drawImage(img, sw - s, s, s, srcCH, x + dstW - d, y + d, d, dstCH);
        }
        if (dstCW > 0 && dstCH > 0) {
            gc.drawImage(img, s, s, srcCW, srcCH, x + d, y + d, dstCW, dstCH);
        }
    }

    /**
     * Creates razor-sharp blocky pixel text ("Pixelcraft" Bold) in warm sunset gold (#FFD866)
     * with a crisp hard mitered dark pixel outline (#1C120B) — supports 1 or 2 centered lines.
     */
    public static Node createSharpPixelLabel(double fontSize, double strokeWidth, String... lines) {
        VBox box = new VBox(2);
        box.setAlignment(Pos.CENTER);
        box.setMouseTransparent(true);

        for (String line : lines) {
            Text t = new Text(line);
            t.setFont(Font.font("Pixelcraft", FontWeight.BOLD, fontSize));
            t.setFill(Color.web("#FFD866"));
            t.setStroke(Color.web("#1C120B"));
            t.setStrokeWidth(strokeWidth);
            t.setStrokeType(StrokeType.OUTSIDE);
            t.setStrokeLineJoin(StrokeLineJoin.MITER);

            DropShadow hardStep = new DropShadow();
            hardStep.setRadius(0.0);
            hardStep.setSpread(1.0);
            hardStep.setOffsetX(0.0);
            hardStep.setOffsetY(2.0);
            hardStep.setColor(Color.web("#1C120B"));
            t.setEffect(hardStep);

            box.getChildren().add(t);
        }
        return box;
    }
}
