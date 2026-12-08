package com.monsterra.ui.controller;

import com.monsterra.common.settings.GameSettings;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.MenuMotion;
import com.monsterra.ui.navigation.SceneNavigator;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

/**
 * Main Menu controller following the Sunset Mountain Valley pixel-art reference:
 * - Nearest-neighbor sunset valley PNG background
 * - Carved wooden MONSTERRA logo signboard with tropical flowers & vines
 * - Visible carved wood & stone PNG plaques behind all buttons (CHƠI NGAY, TIẾP TỤC, BỘ SƯU TẬP, CÀI ĐẶT)
 * - 4 corner square wooden icon buttons (Gear, Bag, Trophy, Mail)
 * - Lively scale + lift + golden rim hover feedback & smooth transitions
 */
public class MainMenuController {

    private static final Interpolator EASE_OUT = Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);
    private static final double LAYOUT_WIDTH = 1080;
    private static final double LAYOUT_HEIGHT = 680;

    @FXML private StackPane rootPane;
    @FXML private Canvas backdropCanvas;
    @FXML private BorderPane menuLayout;
    @FXML private StackPane logoHost;
    @FXML private VBox menuStack;
    @FXML private Button playButton;
    @FXML private Button continueButton;
    @FXML private Button collectionButton;
    @FXML private Button settingsButton;
    @FXML private Button topSettingsBtn;
    @FXML private Button topBagBtn;
    @FXML private Button topTrophyBtn;
    @FXML private Button topMailBtn;

    private SceneNavigator navigator;
    private Image bgImage;
    private List<Button> navOrder;
    private boolean menuResizeScheduled;

    public void init(SceneNavigator navigator, GameSettings settings) {
        this.navigator = navigator;
        this.bgImage = IconFactory.load("/media/image/main-menu-bg.png");

        setupBackdrop();
        setupControlsFooter();
        setupLogoAndPlaques();
        setupHoverEffects();
        setupKeyboardNavigation();

        MenuMotion.playGentleReveal(menuStack, navigator.isReducedMotion());
        Platform.runLater(playButton::requestFocus);
    }

    private void setupBackdrop() {
        configureMenuSizing(rootPane, menuLayout);
        rootPane.widthProperty().addListener((obs, o, n) -> scheduleMenuResize());
        rootPane.heightProperty().addListener((obs, o, n) -> scheduleMenuResize());
        rootPane.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.widthProperty().addListener((sceneObs, oldWidth, newWidth) -> scheduleMenuResize());
                newScene.heightProperty().addListener((sceneObs, oldHeight, newHeight) -> scheduleMenuResize());
                scheduleMenuResize();
            }
        });
        resizeMenu();
    }

    private void setupControlsFooter() {
        ControlsBarText text = new ControlsBarText("↑↓ Chọn  ·  Enter Xác nhận  ·  M Âm thanh  ·  F1 Trợ giúp  ·  Esc Thoát");
        StackPane footer = IconFactory.createControlsBar(text);
        rootPane.getChildren().add(footer);
    }

    static void configureMenuSizing(StackPane rootPane, BorderPane menuLayout) {
        rootPane.setMinSize(0, 0);
        menuLayout.setMinSize(LAYOUT_WIDTH, LAYOUT_HEIGHT);
        menuLayout.setPrefSize(LAYOUT_WIDTH, LAYOUT_HEIGHT);
        menuLayout.setMaxSize(LAYOUT_WIDTH, LAYOUT_HEIGHT);
    }

    private void resizeMenu() {
        drawBackdrop();
        double scale = menuScale(rootPane.getWidth(), rootPane.getHeight());
        menuLayout.setScaleX(scale);
        menuLayout.setScaleY(scale);
    }

    private void scheduleMenuResize() {
        if (menuResizeScheduled) {
            return;
        }
        menuResizeScheduled = true;
        Platform.runLater(() -> {
            menuResizeScheduled = false;
            resizeMenu();
        });
    }

    static double menuScale(double width, double height) {
        if (width <= 0 || height <= 0) {
            return 1;
        }
        return Math.min(width / LAYOUT_WIDTH, height / LAYOUT_HEIGHT);
    }

    private void drawBackdrop() {
        double w = Math.max(1, rootPane.getWidth());
        double h = Math.max(1, rootPane.getHeight());
        backdropCanvas.setWidth(w);
        backdropCanvas.setHeight(h);

        GraphicsContext gc = backdropCanvas.getGraphicsContext2D();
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
    }

    private void setupLogoAndPlaques() {
        // Classic 16-bit JRPG pixel MONSTERRA logo with minimalist peaks & mossy stone bar (1:1 exact 490px)
        logoHost.getChildren().setAll(IconFactory.createLogoEmblem(490));

        if (!navigator.isReducedMotion()) {
            TranslateTransition logoBob = new TranslateTransition(Duration.seconds(2.6), logoHost);
            logoBob.setFromY(-2.0);
            logoBob.setToY(4.0);
            logoBob.setInterpolator(Interpolator.EASE_BOTH);
            logoBob.setAutoReverse(true);
            logoBob.setCycleCount(Animation.INDEFINITE);
            logoBob.play();
            logoHost.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene == null) {
                    logoBob.stop();
                }
            });
        }

        // Row 1: CHƠI NGAY (wide carved wood plaque with vines + purple/red mushrooms)
        IconFactory.buildPlaqueButton(
                playButton,
                "/media/image/ui/btn_play_wood.png",
                288, 82,
                IconFactory.createSharpPixelLabel(23.0, 2.8, "CHƠI NGAY"),
                "Chơi ngay"
        );

        // Row 2: TIẾP TỤC (wide weathered stone plaque)
        IconFactory.buildPlaqueButton(
                continueButton,
                "/media/image/ui/btn_stone_wide.png",
                244, 62,
                IconFactory.createSharpPixelLabel(19.0, 2.5, "TIẾP TỤC"),
                "Tiếp tục"
        );

        // Row 3: BỘ SƯU TẬP (wide weathered stone plaque)
        IconFactory.buildPlaqueButton(
                collectionButton,
                "/media/image/ui/btn_stone_wide.png",
                244, 62,
                IconFactory.createSharpPixelLabel(19.0, 2.5, "BỘ SƯU TẬP"),
                "Bộ sưu tập"
        );

        // Row 4: CÀI ĐẶT (wide weathered stone plaque)
        IconFactory.buildPlaqueButton(
                settingsButton,
                "/media/image/ui/btn_stone_wide.png",
                244, 62,
                IconFactory.createSharpPixelLabel(19.0, 2.5, "CÀI ĐẶT"),
                "Cài đặt"
        );

        // 4 Detailed Colorful Corner Wooden Icon Buttons (58 x 58 px)
        IconFactory.buildSpriteOnlyButton(
                topSettingsBtn,
                "/media/image/ui/corner_gear_btn.png",
                58, 58,
                "Cài đặt hệ thống"
        );
        topSettingsBtn.setTooltip(new Tooltip("Cài đặt hệ thống"));

        IconFactory.buildSpriteOnlyButton(
                topBagBtn,
                "/media/image/ui/corner_bag_btn.png",
                58, 58,
                "Hành trang và Tiếp tục"
        );
        topBagBtn.setTooltip(new Tooltip("Hành trang & Tiếp tục"));

        IconFactory.buildSpriteOnlyButton(
                topTrophyBtn,
                "/media/image/ui/corner_trophy_btn.png",
                58, 58,
                "Bộ sưu tập và Thành tựu"
        );
        topTrophyBtn.setTooltip(new Tooltip("Bộ sưu tập & Thành tựu"));

        IconFactory.buildSpriteOnlyButton(
                topMailBtn,
                "/media/image/ui/corner_mail_btn.png",
                58, 58,
                "Hộp thư và Hướng dẫn"
        );
        topMailBtn.setTooltip(new Tooltip("Hộp thư & Hướng dẫn [H]"));

        navOrder = List.of(playButton, continueButton, collectionButton, settingsButton);
    }

    private void setupHoverEffects() {
        for (Button btn : List.of(playButton, continueButton, collectionButton, settingsButton)) {
            attachSmoothHover(btn, 1.06, -3.0);
        }
        for (Button btn : List.of(topSettingsBtn, topBagBtn, topTrophyBtn, topMailBtn)) {
            attachSmoothHover(btn, 1.10, -2.5);
        }
    }

    private void attachSmoothHover(Button btn, double hoverScale, double hoverLiftY) {
        btn.hoverProperty().addListener((obs, o, hovered) -> {
            if (hovered) {
                animateTransform(btn, hoverScale, hoverLiftY, 150);
            } else if (!btn.isFocused()) {
                animateTransform(btn, 1.0, 0.0, 140);
            }
        });
        btn.focusedProperty().addListener((obs, o, focused) -> {
            if (focused) {
                animateTransform(btn, hoverScale, hoverLiftY, 150);
            } else if (!btn.isHover()) {
                animateTransform(btn, 1.0, 0.0, 140);
            }
        });
        btn.armedProperty().addListener((obs, o, armed) -> {
            if (armed) {
                animateTransform(btn, 0.96, 2.0, 75);
            } else if (btn.isHover() || btn.isFocused()) {
                animateTransform(btn, hoverScale, hoverLiftY, 120);
            } else {
                animateTransform(btn, 1.0, 0.0, 120);
            }
        });
    }

    private void animateTransform(Node node, double scaleTarget, double yTarget, double millis) {
        if (navigator.isReducedMotion()) {
            node.setScaleX(scaleTarget);
            node.setScaleY(scaleTarget);
            node.setTranslateY(yTarget);
            return;
        }
        Duration d = Duration.millis(millis);
        ScaleTransition st = new ScaleTransition(d, node);
        st.setToX(scaleTarget);
        st.setToY(scaleTarget);
        st.setInterpolator(EASE_OUT);

        TranslateTransition tt = new TranslateTransition(d, node);
        tt.setToY(yTarget);
        tt.setInterpolator(EASE_OUT);

        new ParallelTransition(st, tt).play();
    }

    private void setupKeyboardNavigation() {
        rootPane.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.DOWN || event.getCode() == KeyCode.S) {
                moveFocus(1);
                event.consume();
            } else if (event.getCode() == KeyCode.UP || event.getCode() == KeyCode.W) {
                moveFocus(-1);
                event.consume();
            } else if (event.getCode() == KeyCode.M) {
                navigator.toggleAudioMute();
                event.consume();
            } else if (event.getCode() == KeyCode.H || event.getCode() == KeyCode.F1) {
                navigator.openHelpDialog();
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                navigator.openExitConfirmationDialog();
                event.consume();
            }
        });
    }

    private void moveFocus(int delta) {
        int current = 0;
        for (int i = 0; i < navOrder.size(); i++) {
            if (navOrder.get(i).isFocused()) {
                current = i;
                break;
            }
        }
        navOrder.get((current + delta + navOrder.size()) % navOrder.size()).requestFocus();
    }

    @FXML
    private void handlePlay() {
        navigator.navigateToNewGame();
    }

    @FXML
    private void handleContinue() {
        navigator.navigateToContinue();
    }

    @FXML
    private void handleCollection() {
        navigator.navigateToCollection();
    }

    @FXML
    private void handleShop() {
        navigator.navigateToShop();
    }

    @FXML
    private void handleSettings() {
        navigator.navigateToSettings();
    }

    @FXML
    private void handleMail() {
        navigator.openHelpDialog();
    }
}
