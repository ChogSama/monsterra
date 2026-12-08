package com.monsterra.ui.screen;

import com.monsterra.ui.overworld.Direction;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.overworld.DialoguePager;
import com.monsterra.ui.overworld.OverworldEvents;
import com.monsterra.ui.overworld.OverworldMap;
import com.monsterra.ui.overworld.OverworldRenderer;
import com.monsterra.ui.overworld.OverworldWorld;
import com.monsterra.ui.overworld.OverworldWorld.Interaction;
import com.monsterra.ui.overworld.OverworldWorld.WorldEvent;
import com.monsterra.ui.overworld.WorldEntity;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Overworld exploration screen: "Thung Lũng MONSTERRA".
 *
 * <ul>
 *   <li>Map data: layered {@code data/map/valley.map} (plus {@code lab_inner} and {@code cave_floor_1}, reached
 *       through warps); art: the {@code monstera_valley.png} tile atlas and sprites in
 *       {@code media/image/overworld/monstera/}.</li>
 *   <li>Tile-by-tile movement (WASD / arrows, Shift to run) or click-to-walk with the mouse.</li>
 *   <li>Obstacles: water, cliffs (stairs link elevations), one-way ledges, jungle, fences, buildings.</li>
 *   <li>Interactions ([E] / Space / Enter or click): signs, NPCs, doors, chests, berry bushes,
 *       cuttable bushes, pushable boulders, cave and ruins altar, tall-grass encounters.</li>
 *   <li>Gameplay hooks are reported through {@link OverworldEvents}.</li>
 * </ul>
 */
public final class OverworldScreen {

    private static final String MAP_RESOURCE = "/data/map/valley.map";
    private static final int TARGET_VISIBLE_ROWS = 18;
    private static final double DIALOGUE_MAX_WIDTH = 820;
    /** Horizontal padding (28 + 28) plus the 9-slice frame drawn inside the box. */
    private static final double DIALOGUE_TEXT_INSET = 56 + 24;
    private static final int DIALOGUE_LINES_PER_PAGE = 2;
    /** VT323 is crisp at 12.5 px per em multiples; 25 px = 2x (ART_SPEC 3.3). */
    private static final javafx.scene.text.Font DIALOGUE_FONT = javafx.scene.text.Font.font("VT323", 25);

    /** Worlds kept per save slot so chests, bushes and position survive menu trips. */
    private static final Map<String, OverworldWorld> SESSIONS = new HashMap<>();
    private static OverworldMap cachedMap;

    private OverworldScreen() {
    }

    public static Node create(
            SceneNavigator navigator,
            String slotId,
            String slotTitle,
            String trainerName,
            String starterName,
            String starterElement,
            String starterSpritePath
    ) {
        return create(navigator, slotId, slotTitle, trainerName, starterName, starterElement,
                starterSpritePath, navigator.getOverworldEvents());
    }

    public static Node create(
            SceneNavigator navigator,
            String slotId,
            String slotTitle,
            String trainerName,
            String starterName,
            String starterElement,
            String starterSpritePath,
            OverworldEvents events
    ) {
        OverworldEvents hooks = events == null ? OverworldEvents.NONE : events;
        if (cachedMap == null) {
            cachedMap = OverworldMap.loadResource(MAP_RESOURCE);
        }
        OverworldWorld world = SESSIONS.computeIfAbsent(slotId == null ? "default" : slotId,
                k -> new OverworldWorld(cachedMap, new Random()));
        OverworldRenderer renderer = new OverworldRenderer(world);

        Canvas worldCanvas = new Canvas();
        StackPane root = new StackPane();
        configureResizableRoot(root);
        root.getStyleClass().addAll("app-shell", "overworld-root");
        root.setFocusTraversable(true);

        final boolean[] dialogueOpen = {false};
        final boolean[] pauseOpen = {false};
        final boolean[] warping = {false};
        final double[] alertTimer = {0};
        final String[] pendingEncounter = {null};
        final List<Direction> heldDirs = new ArrayList<>();
        final boolean[] running = {false};
        final Runnable[] afterDialogue = {null};
        final boolean[] pickerOpen = {false};
        final Runnable[] openPicker = {null};

        /* ---------- Top-left HUD ---------- */
        com.monsterra.ui.overworld.PlayerHud playerHud = new com.monsterra.ui.overworld.PlayerHud(trainerName, heroHead());
        Region topLeftHud = playerHud;

        /* ---------- Top-right quick buttons ---------- */
        Button trophyBtn = cornerButton("/media/image/ui/hud_trophy.png", "Bộ sưu tập", "Bộ sưu tập quái thú");
        trophyBtn.setOnAction(e -> navigator.navigateToCollection());
        Button bagBtn = cornerButton("/media/image/ui/hud_bag.png", "Hành trang", "Hành trang");
        bagBtn.setOnAction(e -> navigator.navigateToBag());
        Button partyBtn = cornerButton("/media/image/battle/icon_cmd_party.png", "Đội hình", "Đội hình quái thú");
        partyBtn.setOnAction(e -> navigator.navigateToParty());
        Button monstersBtn = cornerButton("/media/image/ui/monster_sprout.png", "Quái vật", "Quái thú đang sở hữu");
        monstersBtn.setOnAction(e -> navigator.navigateToOwnedMonsters());
        Button gearBtn = cornerButton("/media/image/ui/hud_gear.png", "Tạm dừng / Cài đặt", "Menu Tạm dừng [ESC]");
        HBox topRightIcons = new HBox(8, trophyBtn, bagBtn, partyBtn, monstersBtn, gearBtn);
        topRightIcons.setAlignment(Pos.TOP_RIGHT);

        HBox topBar = new HBox(12, topLeftHud, spacer(), topRightIcons);
        topBar.setAlignment(Pos.TOP_CENTER);
        topBar.setPadding(new Insets(14, 16, 0, 16));
        topBar.setPickOnBounds(false);

        /* ---------- Zone banner, toast, prompt, legend ---------- */
        Label toast = new Label();
        toast.getStyleClass().add("overworld-interact-pill");
        toast.setOpacity(0);

        Label interactPrompt = new Label();
        interactPrompt.getStyleClass().add("overworld-interact-pill");
        interactPrompt.setVisible(false);
        interactPrompt.setManaged(false);

        ControlsBarText controlsText = new ControlsBarText("WASD / ↑↓←→ Di chuyển  ·  Nhấp bản đồ: Đi  ·  Shift: Chạy  ·  Esc: Tạm dừng");
        StackPane controlsBar = IconFactory.createControlsBar(controlsText);

        VBox bottomOverlay = new VBox(8, toast, interactPrompt, controlsBar);
        bottomOverlay.setAlignment(Pos.BOTTOM_CENTER);
        bottomOverlay.setMouseTransparent(true);

        BorderPane hudLayer = new BorderPane();
        hudLayer.setTop(topBar);
        hudLayer.setBottom(bottomOverlay);
        hudLayer.setPickOnBounds(false);

        /* ---------- Dialogue box (handheld style: white panel, blue frame, red arrow) ---------- */
        Label dlgSpeaker = new Label();
        dlgSpeaker.getStyleClass().add("gba-dialog-speaker");
        Label dlgBody = new Label();
        dlgBody.setWrapText(true);
        dlgBody.getStyleClass().add("gba-dialog-text");
        dlgBody.setMinHeight(Region.USE_PREF_SIZE);
        ImageView dlgArrow = IconFactory.createPixelSprite("/media/image/ui/dialog_arrow.png", 18, 12);
        dlgArrow.setAccessibleText("Nhấn E, Space hoặc nhấp chuột để tiếp tục");
        HBox arrowRow = new HBox(dlgArrow);
        arrowRow.setAlignment(Pos.BOTTOM_RIGHT);
        VBox dlgRow = new VBox(2, dlgSpeaker, dlgBody, arrowRow);
        dlgRow.setPadding(new Insets(16, 28, 12, 28));
        StackPane dialogueBox = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", dlgRow, 8, 3);
        dialogueBox.setMaxWidth(DIALOGUE_MAX_WIDTH);
        dialogueBox.setMaxHeight(Region.USE_PREF_SIZE);
        dialogueBox.setVisible(false);
        dialogueBox.setManaged(false);
        StackPane.setAlignment(dialogueBox, Pos.BOTTOM_CENTER);
        StackPane.setMargin(dialogueBox, new Insets(0, 24, 68, 24));
        final String[] fullText = {""};
        final double[] revealed = {0};
        final List<String> pages = new ArrayList<>();
        final int[] pageIndex = {0};

        Runnable closeDialogue = () -> {
            dialogueOpen[0] = false;
            dialogueBox.setVisible(false);
            dialogueBox.setManaged(false);
            controlsText.setText("WASD / ↑↓←→ Di chuyển  ·  Nhấp bản đồ: Đi  ·  Shift: Chạy  ·  Esc: Tạm dừng");
            Runnable next = afterDialogue[0];
            afterDialogue[0] = null;
            if (next != null) {
                next.run();
            }
            Platform.runLater(root::requestFocus);
        };
        Runnable showPage = () -> {
            fullText[0] = pages.get(pageIndex[0]);
            revealed[0] = navigator.isReducedMotion() ? fullText[0].length() : 0;
            dlgBody.setText(navigator.isReducedMotion() ? fullText[0] : "");
        };
        Runnable advanceDialogue = () -> {
            if (revealed[0] < fullText[0].length()) {
                revealed[0] = fullText[0].length();
                dlgBody.setText(fullText[0]);
            } else if (pageIndex[0] + 1 < pages.size()) {
                pageIndex[0]++;
                showPage.run();
            } else {
                closeDialogue.run();
            }
        };
        dialogueBox.setOnMouseClicked(e -> advanceDialogue.run());

        // speaker portrait: NPC sprite for people, starter for everything else
        java.util.function.BiConsumer<String, String> openDialogue = (title, text) -> {
            heldDirs.clear();
            dlgSpeaker.setText(title == null || title.isBlank() ? "" : title);
            dlgSpeaker.setVisible(title != null && !title.isBlank());
            dlgSpeaker.setManaged(dlgSpeaker.isVisible());
            double boxWidth = Math.min(DIALOGUE_MAX_WIDTH, Math.max(320, root.getWidth() - 48));
            pages.clear();
            pages.addAll(DialoguePager.paginate(text == null ? "" : text,
                    boxWidth - DIALOGUE_TEXT_INSET, DIALOGUE_FONT, DIALOGUE_LINES_PER_PAGE));
            pageIndex[0] = 0;
            showPage.run();
            dialogueOpen[0] = true;
            dialogueBox.setVisible(true);
            dialogueBox.setManaged(true);
            controlsText.setText("E / Space / Enter / Nhấp chuột: Tiếp tục hội thoại");
        };


        /* ---------- Starter picker (opened by the professor's dialogue) ---------- */
        StackPane pickerOverlay = new StackPane();
        pickerOverlay.getStyleClass().add("gba-menu-overlay");
        pickerOverlay.setVisible(false);
        pickerOverlay.setManaged(false);
        String[][] starterOptions = {
                {"sp_lototter", "LOTOTTER", "HỆ NƯỚC", "/media/image/monsters/lototter/front.png"},
                {"sp_embernewt", "EMBERNEWT", "HỆ LỬA", "/media/image/monsters/embernewt/front.png"},
                {"sp_chameleaf", "CHAMELEAF", "HỆ CỎ", "/media/image/monsters/chameleaf/front.png"}
        };
        HBox pickerRow = new HBox(14);
        pickerRow.setAlignment(Pos.CENTER);
        for (String[] opt : starterOptions) {
            Label nm = new Label(opt[1]);
            nm.getStyleClass().add("rpg-card-title");
            Label el = new Label(opt[2]);
            el.getStyleClass().add("body-text");
            VBox card = new VBox(6, IconFactory.createPixelSprite(opt[3], 0, 0), nm, el);
            card.setAlignment(Pos.CENTER);
            Button pick = new Button();
            pick.setGraphic(card);
            pick.getStyleClass().add("selectable-card");
            pick.setOnAction(e -> {
                try {
                    navigator.getSessionService().chooseStarter(opt[0]);
                } catch (RuntimeException ex) {
                    openDialogue.accept("", ex.getMessage());
                    return;
                }
                pickerOpen[0] = false;
                pickerOverlay.setVisible(false);
                pickerOverlay.setManaged(false);
                playerHud.refresh();
                openDialogue.accept("GIÁO SƯ", "Giáo sư: Lựa chọn tuyệt vời! " + opt[1] + " (" + opt[2].toLowerCase()
                        + ") sẽ là người bạn đồng hành đầu tiên của cháu. Hãy chăm sóc nó thật tốt nhé!");
                Platform.runLater(root::requestFocus);
            });
            pickerRow.getChildren().add(pick);
        }
        Label pickerTitle = new Label("CHỌN QUÁI THÚ ĐẦU TIÊN CỦA BẠN");
        pickerTitle.getStyleClass().add("rpg-card-title");
        VBox pickerInner = new VBox(12, pickerTitle, pickerRow);
        pickerInner.setAlignment(Pos.CENTER);
        pickerInner.setPadding(new Insets(18, 22, 18, 22));
        StackPane pickerWindow = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", pickerInner, 8, 3);
        pickerWindow.setMaxWidth(Region.USE_PREF_SIZE);
        pickerWindow.setMaxHeight(Region.USE_PREF_SIZE);
        pickerOverlay.getChildren().add(pickerWindow);
        openPicker[0] = () -> {
            heldDirs.clear();
            pickerOpen[0] = true;
            pickerOverlay.setVisible(true);
            pickerOverlay.setManaged(true);
            controlsText.setText("←→ Chọn quái thú  ·  Enter Xác nhận");
            Platform.runLater(() -> pickerRow.getChildren().get(0).requestFocus());
        };

        /* ---------- Pause menu (handheld start-menu style: white list with a cursor) ---------- */
        StackPane pauseOverlay = new StackPane();
        pauseOverlay.getStyleClass().add("gba-menu-overlay");
        pauseOverlay.setVisible(false);
        pauseOverlay.setManaged(false);
        Runnable closePause = () -> {
            pauseOpen[0] = false;
            pauseOverlay.setVisible(false);
            pauseOverlay.setManaged(false);
            controlsText.setText("WASD / ↑↓←→ Di chuyển  ·  Nhấp bản đồ: Đi  ·  Shift: Chạy  ·  Esc: Tạm dừng");
            Platform.runLater(root::requestFocus);
        };
        Button resumeBtn = menuItem("TIẾP TỤC", closePause);
        Button pauseSavesBtn = menuItem("HỒ SƠ LƯU", navigator::navigateToContinue);
        Button pauseSettingsBtn = menuItem("CÀI ĐẶT", navigator::navigateToSettingsFromOverworld);
        Button pauseMenuBtn = menuItem("VỀ MENU CHÍNH", navigator::navigateToMainMenu);
        Label slotInfoLabel = new Label(slotTitle);
        slotInfoLabel.getStyleClass().add("gba-menu-meta");
        VBox pauseInner = new VBox(2, resumeBtn, pauseSavesBtn,
                pauseSettingsBtn, pauseMenuBtn, slotInfoLabel);
        pauseInner.setPadding(new Insets(14, 22, 12, 14));
        pauseInner.setFillWidth(true);
        StackPane pauseWindow = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", pauseInner, 8, 3);
        pauseWindow.setMaxWidth(Region.USE_PREF_SIZE);
        pauseWindow.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(pauseWindow, Pos.TOP_RIGHT);
        StackPane.setMargin(pauseWindow, new Insets(72, 16, 0, 0));
        pauseOverlay.getChildren().add(pauseWindow);
        pauseOverlay.setOnMouseClicked(e -> {
            if (e.getTarget() == pauseOverlay) {
                closePause.run();
            }
        });
        Runnable togglePause = () -> {
            if (dialogueOpen[0]) {
                closeDialogue.run();
                return;
            }
            if (pauseOpen[0]) {
                closePause.run();
            } else {
                heldDirs.clear();
                pauseOpen[0] = true;
                pauseOverlay.setVisible(true);
                pauseOverlay.setManaged(true);
                controlsText.setText("↑↓ Chọn mục  ·  Enter Xác nhận  ·  Esc Đóng");
                Platform.runLater(resumeBtn::requestFocus);
            }
        };
        gearBtn.setOnAction(e -> togglePause.run());

        /* ---------- Feedback helpers ---------- */
        java.util.function.Consumer<String> showToast = msg -> {
            toast.setText(msg);
            FadeTransition in = new FadeTransition(Duration.millis(120), toast);
            in.setToValue(1);
            PauseTransition hold = new PauseTransition(Duration.millis(1300));
            FadeTransition out = new FadeTransition(Duration.millis(260), toast);
            out.setToValue(0);
            new SequentialTransition(in, hold, out).play();
        };
        /* ---------- Map transitions (doors, cave mouth): fade out, swap map, fade in ---------- */
        Region fade = new Region();
        fade.setStyle("-fx-background-color: black;");
        fade.setOpacity(0);
        fade.setMouseTransparent(true);
        java.util.function.Consumer<String> startWarp = spec -> {
            if (warping[0]) {
                return;
            }
            warping[0] = true;
            heldDirs.clear();
            double ms = navigator.isReducedMotion() ? 1 : 180;
            FadeTransition out = new FadeTransition(Duration.millis(ms), fade);
            out.setToValue(1);
            out.setOnFinished(ev -> {
                world.warpTo(spec);
                FadeTransition in = new FadeTransition(Duration.millis(ms), fade);
                in.setToValue(0);
                in.setOnFinished(done -> warping[0] = false);
                in.play();
            });
            out.play();
        };

        /* ---------- Interaction ---------- */
        Runnable triggerInteraction = () -> {
            if (pauseOpen[0] || alertTimer[0] > 0 || warping[0]) {
                return;
            }
            if (dialogueOpen[0]) {
                advanceDialogue.run();
                return;
            }
            Interaction it = world.interact();
            if (it == null) {
                return;
            }
            String action = it.action();
            if (action.startsWith("warp:")) {
                startWarp.accept(action);
                return;
            }
            if (it.toastOnly()) {
                showToast.accept(it.text());
                return;
            }
            if ("starter".equals(action) && navigator.getSessionService() != null
                    && navigator.getSessionService().isStarterPending()) {
                openDialogue.accept(it.title(), it.text());
                afterDialogue[0] = openPicker[0];
                return;
            }
            openDialogue.accept(it.title(), "starter".equals(action)
                    ? "Giáo sư: Cháu đến rồi! Đây là " + starterName + " (hệ " + starterElement
                    + "), người bạn đồng hành đầu tiên của cháu. Hãy chăm sóc nó thật tốt nhé!"
                    : it.text());
            if ("starter".equals(action)) {
                hooks.onStarterReceived();
            } else if ("item".equals(action)) {
                hooks.onItemObtained(it.itemId(), it.quantity());
            } else if ("heal".equals(action)) {
                playerHud.refresh();
                hooks.onHeal();
            } else if ("shop".equals(action)) {
                afterDialogue[0] = hooks::onOpenShop;
            } else if (action.startsWith("location:")) {
                String loc = action.substring("location:".length());
                afterDialogue[0] = () -> hooks.onLocationTriggered(loc);
            }
        };

        /* ---------- Keyboard ---------- */
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            KeyCode code = e.getCode();
            if (pickerOpen[0]) {
                return; // the starter picker handles its own keys (arrows move focus, Enter picks)
            }
            if (code == KeyCode.ESCAPE) {
                togglePause.run();
                e.consume();
                return;
            }
            if (pauseOpen[0]) {
                return;
            }
            if (code == KeyCode.SHIFT) {
                running[0] = true;
            }
            if (code == KeyCode.E || code == KeyCode.SPACE || code == KeyCode.ENTER) {
                triggerInteraction.run();
                e.consume();
                return;
            }
            Direction d = keyToDir(code);
            if (d != null) {
                if (!dialogueOpen[0]) {
                    heldDirs.remove(d);
                    heldDirs.add(d);
                }
                e.consume();
            }
        });
        root.addEventFilter(KeyEvent.KEY_RELEASED, e -> {
            if (e.getCode() == KeyCode.SHIFT) {
                running[0] = false;
            }
            Direction d = keyToDir(e.getCode());
            if (d != null) {
                heldDirs.remove(d);
            }
        });
        root.focusedProperty().addListener((obs, was, now) -> {
            if (!now) {
                heldDirs.clear();
                running[0] = false;
            }
        });

        /* ---------- Mouse: click to walk / interact ---------- */
        worldCanvas.setOnMouseClicked(e -> {
            root.requestFocus();
            if (e.getButton() != MouseButton.PRIMARY || pauseOpen[0] || alertTimer[0] > 0 || warping[0]) {
                return;
            }
            if (dialogueOpen[0]) {
                advanceDialogue.run();
                return;
            }
            int[] tile = renderer.screenToTile(e.getX(), e.getY());
            WorldEntity p = world.player();
            boolean adjacent = Math.abs(tile[0] - p.col()) + Math.abs(tile[1] - p.row()) == 1;
            if (adjacent && !p.isMoving() && world.interactiveEntityAt(tile[0], tile[1]) != null) {
                world.travelTo(tile[0], tile[1]);
                return;
            }
            if (!world.travelTo(tile[0], tile[1])) {
                showToast.accept("Không có đường đi tới đó");
            }
        });
        worldCanvas.setOnMouseMoved(e -> {
            int[] tile = renderer.screenToTile(e.getX(), e.getY());
            boolean hot = world.map().inBounds(tile[0], tile[1])
                    && world.interactiveEntityAt(tile[0], tile[1]) != null;
            worldCanvas.setCursor(hot ? Cursor.HAND : Cursor.DEFAULT);
        });

        /* ---------- Game loop ---------- */
        AnimationTimer loop = new AnimationTimer() {
            private long last = -1;
            private double time;

            @Override
            public void handle(long now) {
                if (last < 0) {
                    last = now;
                    return;
                }
                double dt = Math.min(0.05, (now - last) / 1_000_000_000.0);
                last = now;
                time += dt;

                double viewW = Math.max(1, root.getWidth());
                double viewH = Math.max(1, root.getHeight());
                if (worldCanvas.getWidth() != viewW || worldCanvas.getHeight() != viewH) {
                    worldCanvas.setWidth(viewW);
                    worldCanvas.setHeight(viewH);
                }
                renderer.setZoom(Math.max(2, (int) Math.round(viewH / (OverworldMap.TILE * TARGET_VISIBLE_ROWS))));

                boolean frozen = dialogueOpen[0] || pauseOpen[0] || alertTimer[0] > 0 || warping[0];
                Direction held = heldDirs.isEmpty() ? null : heldDirs.get(heldDirs.size() - 1);
                world.update(dt, held, running[0], frozen);

                for (WorldEvent ev : world.drainEvents()) {
                    switch (ev.type()) {
                        case GRASS_RUSTLE -> renderer.markRustle(ev.col(), ev.row());
                        case ZONE_CHANGED -> { }
                        case WARP -> startWarp.accept(ev.value());
                        case ENCOUNTER -> {
                            heldDirs.clear();
                            alertTimer[0] = 0.7;
                            pendingEncounter[0] = ev.value();
                        }
                        default -> {
                        }
                    }
                }
                if (alertTimer[0] > 0) {
                    alertTimer[0] -= dt;
                    if (alertTimer[0] <= 0 && pendingEncounter[0] != null) {
                        String area = pendingEncounter[0];
                        pendingEncounter[0] = null;
                        WorldEntity p = world.player();
                        openDialogue.accept("QUÁI THÚ HOANG!",
                                "Bụi cỏ rung lên dữ dội... Một quái thú hoang lao ra trước mặt "
                                        + trainerName + "! " + starterName + ", chuẩn bị chiến đấu!");
                        afterDialogue[0] = () -> {
                            hooks.onWildEncounter(area, p.col(), p.row());
                            navigator.navigateToWildBattle(
                                    slotId, slotTitle, trainerName, starterName, starterElement, starterSpritePath, area);
                        };
                    }
                }
                if (!dialogueOpen[0] && world.consumeAutoInteract()) {
                    triggerInteraction.run();
                }

                // typewriter reveal; the red arrow blinks once the page is complete
                dlgArrow.setOpacity(revealed[0] >= fullText[0].length()
                        && (navigator.isReducedMotion() || ((int) (time * 2.5)) % 2 == 0) ? 1 : 0);
                if (dialogueOpen[0] && revealed[0] < fullText[0].length()) {
                    revealed[0] = Math.min(fullText[0].length(), revealed[0] + dt * 55);
                    dlgBody.setText(fullText[0].substring(0, (int) revealed[0]));
                }

                String prompt = (dialogueOpen[0] || pauseOpen[0]) ? null : world.promptForFacing();
                interactPrompt.setVisible(prompt != null);
                interactPrompt.setManaged(prompt != null);
                if (prompt != null && !prompt.equals(interactPrompt.getText())) {
                    interactPrompt.setText(prompt);
                }

                playerHud.refresh();
                renderer.render(worldCanvas.getGraphicsContext2D(), viewW, viewH, time, dt,
                        !navigator.isReducedMotion(), alertTimer[0]);
            }
        };

        root.getChildren().addAll(worldCanvas, hudLayer, dialogueBox, pickerOverlay, pauseOverlay, fade);
        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                playerHud.refresh();
                loop.start();
                Platform.runLater(root::requestFocus);
            } else {
                loop.stop();
                heldDirs.clear();
            }
        });
        return root;
    }

    static void configureResizableRoot(StackPane root) {
        root.setMinSize(0, 0);
    }

    /** Forget saved overworld state (e.g. when a slot is overwritten by a new game). */
    public static void resetSession(String slotId) {
        SESSIONS.remove(slotId);
    }

    private static Direction keyToDir(KeyCode code) {
        return switch (code) {
            case W, UP -> Direction.UP;
            case S, DOWN -> Direction.DOWN;
            case A, LEFT -> Direction.LEFT;
            case D, RIGHT -> Direction.RIGHT;
            default -> null;
        };
    }

    private static Button cornerButton(String sprite, String label, String tooltip) {
        Button b = new Button();
        b.getStyleClass().add("sprite-btn");
        IconFactory.buildSpriteOnlyButton(b, sprite, 48, 48, label);
        Tooltip hint = new Tooltip(tooltip);
        hint.setShowDelay(Duration.millis(150));
        b.setTooltip(hint);
        b.setFocusTraversable(false);
        return b;
    }

    /** One row of the pause list: a ▶ cursor appears on the focused or hovered row. */
    private static Button menuItem(String text, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add("gba-menu-item");
        b.setMaxWidth(Double.MAX_VALUE);
        ImageView cursor = IconFactory.createPixelSprite("/media/image/ui/menu_cursor.png", 12, 18);
        cursor.setOpacity(0);
        b.setGraphic(cursor);
        b.setGraphicTextGap(10);
        Runnable sync = () -> cursor.setOpacity(b.isFocused() || b.isHover() ? 1 : 0);
        b.focusedProperty().addListener((o, was, now) -> sync.run());
        b.hoverProperty().addListener((o, was, now) -> sync.run());
        b.setOnAction(e -> action.run());
        return b;
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Head of the hero sprite (front view) for the HUD avatar, kept as crisp pixels. */
    private static javafx.scene.image.Image heroHead() {
        try (java.io.InputStream in = OverworldScreen.class.getResourceAsStream(
                "/media/image/overworld/monstera/chars/hero_down_0.png")) {
            javafx.scene.image.Image src = new javafx.scene.image.Image(in);
            return new javafx.scene.image.WritableImage(src.getPixelReader(), 0, 4, 16, 16);
        } catch (java.io.IOException | RuntimeException e) {
            return new javafx.scene.image.WritableImage(16, 16);
        }
    }
}
