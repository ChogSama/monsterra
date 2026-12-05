package com.monsterra.ui.screen;

import com.monsterra.application.usecase.BattleUseCase;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.UiComponents;
import com.monsterra.ui.navigation.SceneNavigator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.Random;

/**
 * 16-bit Gen-3 GBA style Turn-Based Battle UI/UX Screen for MONSTERRA:
 * - Crisp nearest-neighbor tropical valley battle arena (battle_bg_grass.png, 384x216)
 * - 64x64 front.png (enemy) & back.png (player) sprites scaled at integer 3x (192x192, setSmooth(false))
 * - 9-sliced panel_dialog.png (8px corners, 3x scale) for Enemy HUD, Player HUD, Message Box & Command/Move Panels
 * - Animated HP bar (Green -> Amber -> Red), EXP bar, attack lunge, defender flash/shake & typewriter battle log
 * - Uses application battle commands while retaining JavaFX presentation and input handling
 */
public final class BattleScreen {

    private static final double CHARS_PER_SEC = 55.0;
    private static final Random RNG = new Random();

    public record MoveSpec(String name, String element, String pillClass, int power, int maxPp) {}

    public static final class CombatantVm {
        public final String speciesKey;
        public final String name;
        public final String element;
        public final String pillClass;
        public int level;
        public int maxHp;
        public int hp;
        public double expRatio;
        public final List<MoveSpec> moves;
        public final int[] currentPp;

        public CombatantVm(
                String speciesKey,
                String name,
                String element,
                String pillClass,
                int level,
                int maxHp,
                double expRatio,
                List<MoveSpec> moves
        ) {
            this.speciesKey = speciesKey;
            this.name = name;
            this.element = element;
            this.pillClass = pillClass;
            this.level = level;
            this.maxHp = maxHp;
            this.hp = maxHp;
            this.expRatio = expRatio;
            this.moves = moves;
            this.currentPp = new int[moves.size()];
            for (int i = 0; i < moves.size(); i++) {
                this.currentPp[i] = moves.get(i).maxPp();
            }
        }
    }

    private enum UiMode {
        MESSAGE_WAIT,
        COMMAND_MENU,
        MOVE_MENU,
        ANIMATING,
        BATTLE_OVER
    }

    private BattleScreen() {
    }

    public static Node createWildBattle(
            SceneNavigator navigator,
            BattleUseCase battleUseCase,
            String saveId,
            String trainerName,
            String playerStarterName,
            String playerStarterElement,
            String areaId,
            Runnable onReturnToOverworld
    ) {
        CombatantVm player = buildStarterVm(playerStarterName, playerStarterElement, 5);
        CombatantVm enemy = buildWildOpponentVm(player.speciesKey, areaId);
        return create(navigator, battleUseCase, saveId, trainerName, player, enemy, onReturnToOverworld);
    }

    public static Node create(
            SceneNavigator navigator,
            BattleUseCase battleUseCase,
            String saveId,
            String trainerName,
            CombatantVm player,
            CombatantVm enemy,
            Runnable onReturnToOverworld
    ) {
        BattleUseCase.BattleView initialBattle = battleUseCase.startWildBattle(
                saveId, trainerName, toSetup(player), toSetup(enemy));
        syncCombatant(player, initialBattle.player());
        syncCombatant(enemy, initialBattle.opponent());

        Image arenaBg = IconFactory.load("/media/image/battle/battle_bg_grass.png");
        Image enemyImg = IconFactory.load("/media/image/monsters/" + enemy.speciesKey + "/front.png");
        Image playerImg = IconFactory.load("/media/image/monsters/" + player.speciesKey + "/back.png");

        StackPane root = new StackPane();
        root.getStyleClass().add("battle-root");
        root.setFocusTraversable(true);

        /* ==================================================================
           TOP 70%: 16-BIT BATTLE ARENA + SPRITES + ENEMY & PLAYER STAT HUDS
           ================================================================== */
        Canvas arenaCanvas = new Canvas();
        arenaCanvas.setMouseTransparent(true);

        ImageView enemyView = new ImageView(enemyImg);
        enemyView.setSmooth(false);
        enemyView.setPreserveRatio(true);
        enemyView.setFitWidth(192);
        enemyView.setFitHeight(192);

        ImageView playerView = new ImageView(playerImg);
        playerView.setSmooth(false);
        playerView.setPreserveRatio(true);
        playerView.setFitWidth(192);
        playerView.setFitHeight(192);

        Pane spriteStage = new Pane(enemyView, playerView);
        spriteStage.setMouseTransparent(true);

        // Enemy Stat HUD (Top-Left) — Sleek DS metallic stat plate + dark HP capsule
        Label enemyNameLbl = new Label(enemy.name);
        enemyNameLbl.getStyleClass().add("battle-hud-name");
        ImageView enemyElemIcon = IconFactory.createPixelSprite(elementIconPath(enemy.element), 18, 18);
        Label enemyLvLbl = new Label("Lv." + enemy.level);
        enemyLvLbl.getStyleClass().add("battle-hud-lv");
        HBox enemyTopRow = new HBox(8, enemyNameLbl, enemyElemIcon, createSpacer(), enemyLvLbl);
        enemyTopRow.setAlignment(Pos.CENTER_LEFT);

        ProgressBar enemyHpBar = new ProgressBar(1.0);
        enemyHpBar.getStyleClass().addAll("battle-hp-bar", "battle-hp-high");
        enemyHpBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(enemyHpBar, Priority.ALWAYS);
        Label enemyHpTag = new Label("HP");
        enemyHpTag.getStyleClass().add("battle-hp-tag");
        HBox enemyCapsuleContent = new HBox(8, enemyHpTag, enemyHpBar);
        enemyCapsuleContent.setAlignment(Pos.CENTER_LEFT);
        enemyCapsuleContent.setPadding(new Insets(4, 10, 4, 10));
        StackPane enemyHpCapsule = IconFactory.createNineSlicePanel(
                "/media/image/battle/battle_hp_capsule.png", enemyCapsuleContent, 5, 2);

        Label enemyHpNum = new Label(enemy.hp + " / " + enemy.maxHp);
        enemyHpNum.getStyleClass().add("battle-hud-hp-num");
        HBox enemyHpNumRow = new HBox(createSpacer(), enemyHpNum);

        VBox enemyHudInner = new VBox(5, enemyTopRow, enemyHpCapsule, enemyHpNumRow);
        enemyHudInner.setPadding(new Insets(12, 18, 10, 18));
        StackPane enemyHud = IconFactory.createNineSlicePanel("/media/image/battle/battle_stat_plate.png", enemyHudInner, 8, 2);
        enemyHud.setPrefWidth(346);
        enemyHud.setMaxWidth(346);
        enemyHud.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(enemyHud, Pos.TOP_LEFT);
        StackPane.setMargin(enemyHud, new Insets(22, 0, 0, 26));

        // Player Stat HUD (Bottom-Right of Battle Stage) — Sleek DS metallic plate + dark HP capsule + EXP
        Label playerNameLbl = new Label(player.name);
        playerNameLbl.getStyleClass().add("battle-hud-name");
        ImageView playerElemIcon = IconFactory.createPixelSprite(elementIconPath(player.element), 18, 18);
        Label playerLvLbl = new Label("Lv." + player.level);
        playerLvLbl.getStyleClass().add("battle-hud-lv");
        HBox playerTopRow = new HBox(8, playerNameLbl, playerElemIcon, createSpacer(), playerLvLbl);
        playerTopRow.setAlignment(Pos.CENTER_LEFT);

        ProgressBar playerHpBar = new ProgressBar(1.0);
        playerHpBar.getStyleClass().addAll("battle-hp-bar", "battle-hp-high");
        playerHpBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(playerHpBar, Priority.ALWAYS);
        Label playerHpTag = new Label("HP");
        playerHpTag.getStyleClass().add("battle-hp-tag");
        HBox playerCapsuleContent = new HBox(8, playerHpTag, playerHpBar);
        playerCapsuleContent.setAlignment(Pos.CENTER_LEFT);
        playerCapsuleContent.setPadding(new Insets(4, 10, 4, 10));
        StackPane playerHpCapsule = IconFactory.createNineSlicePanel(
                "/media/image/battle/battle_hp_capsule.png", playerCapsuleContent, 5, 2);

        Label playerHpNum = new Label(player.hp + " / " + player.maxHp);
        playerHpNum.getStyleClass().add("battle-hud-hp-num");
        HBox playerHpNumRow = new HBox(createSpacer(), playerHpNum);

        ProgressBar playerExpBar = new ProgressBar(player.expRatio);
        playerExpBar.getStyleClass().add("battle-exp-bar");
        playerExpBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(playerExpBar, Priority.ALWAYS);
        Label expTag = new Label("EXP");
        expTag.getStyleClass().add("battle-exp-tag");
        HBox expRow = new HBox(8, expTag, playerExpBar);
        expRow.setAlignment(Pos.CENTER_LEFT);

        VBox playerHudInner = new VBox(4, playerTopRow, playerHpCapsule, playerHpNumRow, expRow);
        playerHudInner.setPadding(new Insets(12, 18, 10, 18));
        StackPane playerHud = IconFactory.createNineSlicePanel("/media/image/battle/battle_stat_plate.png", playerHudInner, 8, 2);
        playerHud.setPrefWidth(368);
        playerHud.setMaxWidth(368);
        playerHud.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(playerHud, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(playerHud, new Insets(0, 26, 18, 0));

        StackPane arenaPane = new StackPane(arenaCanvas, spriteStage, enemyHud, playerHud);
        VBox.setVgrow(arenaPane, Priority.ALWAYS);

        // Keep arena background & monster pads crisply aligned on resize
        Runnable layoutArena = () -> {
            double w = Math.max(1, arenaPane.getWidth());
            double h = Math.max(1, arenaPane.getHeight());
            if (arenaCanvas.getWidth() != w || arenaCanvas.getHeight() != h) {
                arenaCanvas.setWidth(w);
                arenaCanvas.setHeight(h);
            }
            GraphicsContext gc = arenaCanvas.getGraphicsContext2D();
            gc.setImageSmoothing(false);
            gc.clearRect(0, 0, w, h);

            double scale = Math.max(w / arenaBg.getWidth(), h / arenaBg.getHeight());
            double drawW = Math.ceil(arenaBg.getWidth() * scale);
            double drawH = Math.ceil(arenaBg.getHeight() * scale);
            double dx = Math.floor((w - drawW) * 0.5);
            double dy = Math.floor((h - drawH) * 0.5);
            gc.drawImage(arenaBg, dx, dy, drawW, drawH);

            // Integer sprite scale (2x on smaller windows, 3x on desktop)
            double spritePx = h >= 420 ? 192.0 : 128.0;
            enemyView.setFitWidth(spritePx);
            enemyView.setFitHeight(spritePx);
            playerView.setFitWidth(spritePx);
            playerView.setFitHeight(spritePx);

            // Position enemy right on upper-right battle pad (73.5%, 60%)
            double enemyPadX = dx + drawW * 0.735;
            double enemyPadY = dy + drawH * 0.61;
            enemyView.setLayoutX(Math.round(enemyPadX - spritePx * 0.5));
            enemyView.setLayoutY(Math.round(enemyPadY - spritePx * 0.84));

            // Position player right on lower-left battle pad (27.5%, 87%)
            double playerPadX = dx + drawW * 0.275;
            double playerPadY = dy + drawH * 0.89;
            playerView.setLayoutX(Math.round(playerPadX - spritePx * 0.5));
            playerView.setLayoutY(Math.round(playerPadY - spritePx * 0.86));
        };
        arenaPane.widthProperty().addListener((o, a, b) -> layoutArena.run());
        arenaPane.heightProperty().addListener((o, a, b) -> layoutArena.run());

        // Gentle idle breathing bob for both monsters
        TranslateTransition enemyBob = createIdleBob(enemyView, -4.0, 1.4);
        TranslateTransition playerBob = createIdleBob(playerView, -3.0, 1.6);

        /* ==================================================================
           BOTTOM 30%: 16-BIT BATTLE DIALOGUE + 4-COMMAND / 4-MOVE DOCK
           ================================================================== */
        Label msgText = new Label();
        msgText.setWrapText(true);
        msgText.getStyleClass().add("gba-dialog-text");
        msgText.setMaxWidth(Double.MAX_VALUE);

        ImageView msgArrow = IconFactory.createPixelSprite("/media/image/ui/dialog_arrow.png", 18, 12);
        msgArrow.setVisible(false);
        StackPane.setAlignment(msgArrow, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(msgArrow, new Insets(0, 4, 2, 0));

        TranslateTransition arrowBounce = new TranslateTransition(Duration.millis(420), msgArrow);
        arrowBounce.setFromY(0);
        arrowBounce.setToY(4);
        arrowBounce.setAutoReverse(true);
        arrowBounce.setCycleCount(Animation.INDEFINITE);

        StackPane msgInner = new StackPane(msgText, msgArrow);
        StackPane.setAlignment(msgText, Pos.TOP_LEFT);
        msgInner.setPadding(new Insets(16, 22, 16, 22));
        StackPane messageBox = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", msgInner, 8, 3);
        HBox.setHgrow(messageBox, Priority.ALWAYS);

        /* ---------- Right Panel Host (Switches between Command Menu & Move Menu) ---------- */
        StackPane rightPanelHost = new StackPane();
        rightPanelHost.setPrefWidth(480);
        rightPanelHost.setMinWidth(440);
        rightPanelHost.setMaxWidth(520);

        // State refs
        final UiMode[] mode = {UiMode.MESSAGE_WAIT};
        final int[] cmdIndex = {0};
        final int[] moveIndex = {0};
        final int[] potionsLeft = {2};
        final int[] orbsLeft = {3};
        final String[] fullMessage = {""};
        final Timeline[] typewriterRef = {null};
        final Runnable[] afterMessage = {null};

        // Helper: typewriter message reveal
        final Runnable[] showCommandMenuRef = new Runnable[1];
        final Runnable[] showMoveMenuRef = new Runnable[1];

        java.util.function.BiConsumer<String, Runnable> say = (text, onDone) -> {
            if (typewriterRef[0] != null) {
                typewriterRef[0].stop();
            }
            fullMessage[0] = text;
            afterMessage[0] = onDone;
            msgArrow.setVisible(false);
            arrowBounce.stop();

            if (navigator.isReducedMotion()) {
                msgText.setText(text);
                if (onDone != null) {
                    mode[0] = UiMode.MESSAGE_WAIT;
                    msgArrow.setVisible(true);
                    arrowBounce.play();
                }
                return;
            }

            msgText.setText("");
            int len = Math.max(1, text.length());
            double ms = (len / CHARS_PER_SEC) * 1000.0;
            Timeline tl = new Timeline();
            for (int i = 1; i <= len; i++) {
                final int count = i;
                tl.getKeyFrames().add(new KeyFrame(Duration.millis(ms * i / len),
                        ev -> msgText.setText(text.substring(0, count))));
            }
            tl.setOnFinished(ev -> {
                if (onDone != null) {
                    msgArrow.setVisible(true);
                    arrowBounce.play();
                }
            });
            typewriterRef[0] = tl;
            tl.play();
        };

        /* ---------- Build 2x2 Color-Coded Command Boxes (Ref 1: Centered Text + Pixel Icons) ---------- */
        String[] cmdLabels = {"CHIẾN ĐẤU", "TÚI ĐỒ", "ĐỘI HÌNH", "CHẠY"};
        String[] cmdFrames = {
                "/media/image/battle/battle_btn_fight.png",
                "/media/image/battle/battle_btn_bag.png",
                "/media/image/battle/battle_btn_party.png",
                "/media/image/battle/battle_btn_run.png"
        };
        String[] cmdIcons = {
                "/media/image/battle/icon_cmd_fight.png",
                "/media/image/battle/icon_cmd_bag.png",
                "/media/image/battle/icon_cmd_party.png",
                "/media/image/battle/icon_cmd_run.png"
        };
        StackPane[] cmdSelectOverlays = new StackPane[4];
        GridPane cmdGrid = createTwoByTwoGrid();
        cmdGrid.setHgap(10);
        cmdGrid.setVgap(10);

        Runnable syncCmdCursors = () -> {
            for (int i = 0; i < 4; i++) {
                cmdSelectOverlays[i].setVisible(i == cmdIndex[0]);
            }
        };

        // Forward declaration for turn execution
        final java.util.function.IntConsumer[] executePlayerMoveRef = new java.util.function.IntConsumer[1];

        Runnable runCommandAction = () -> {
            if (mode[0] != UiMode.COMMAND_MENU) {
                return;
            }
            switch (cmdIndex[0]) {
                case 0 -> showMoveMenuRef[0].run();
                case 1 -> {
                    mode[0] = UiMode.ANIMATING;
                    BattleUseCase.BattleView turn;
                    if (player.hp < player.maxHp && potionsLeft[0] > 0) {
                        turn = battleUseCase.submit(BattleUseCase.BattleCommand.item("potion"));
                    } else if (orbsLeft[0] > 0) {
                        turn = battleUseCase.submit(BattleUseCase.BattleCommand.item("capture-orb"));
                    } else {
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept("Túi đồ hiện không còn vật phẩm dùng trong trận!", showCommandMenuRef[0]);
                        return;
                    }
                    syncCombatant(player, turn.player());
                    syncCombatant(enemy, turn.opponent());
                    potionsLeft[0] = turn.potions();
                    orbsLeft[0] = turn.captureOrbs();
                    if (!turn.actionAccepted()) {
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept(battleMessage(turn, "Không thể sử dụng vật phẩm này."), showCommandMenuRef[0]);
                        return;
                    }
                    say.accept(battleMessage(turn, "Hành động đã hoàn tất."), null);
                    playAttackSequence(playerView, enemyView, +20.0, navigator.isReducedMotion(), () ->
                            animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp, navigator.isReducedMotion(), () ->
                                    animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                                            navigator.isReducedMotion(), () -> {
                                                if (!showTerminalMessage(turn, player, enemy, mode, say,
                                                        onReturnToOverworld)) {
                                                    showCommandMenuRef[0].run();
                                                }
                                            })
                            )
                    );
                }
                case 2 -> {
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept("Đội hình hiện tại: " + player.name + " (Lv." + player.level + ", "
                            + player.hp + "/" + player.maxHp + " HP). Chưa có quái thú dự bị để đổi!", showCommandMenuRef[0]);
                }
                case 3 -> {
                    mode[0] = UiMode.ANIMATING;
                    BattleUseCase.BattleView turn = battleUseCase.submit(BattleUseCase.BattleCommand.run());
                    syncCombatant(player, turn.player());
                    syncCombatant(enemy, turn.opponent());
                    if (!turn.actionAccepted()) {
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept(battleMessage(turn, "Không thể chạy khỏi trận đấu."), showCommandMenuRef[0]);
                        return;
                    }
                    say.accept(battleMessage(turn, "Đang thử chạy trốn."), null);
                    playAttackSequence(enemyView, playerView, -20.0, navigator.isReducedMotion(), () ->
                            animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                                    navigator.isReducedMotion(), () ->
                                            animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp,
                                                    navigator.isReducedMotion(), () -> {
                                                        if (!showTerminalMessage(turn, player, enemy, mode, say,
                                                                onReturnToOverworld)) {
                                                            showCommandMenuRef[0].run();
                                                        }
                                                    })
                            )
                    );
                }
            }
        };

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            ImageView icon = IconFactory.createPixelSprite(cmdIcons[i], 24, 24);
            Label lbl = new Label(cmdLabels[i]);
            lbl.getStyleClass().add("battle-cmd-label");

            HBox content = new HBox(8, icon, lbl);
            content.setAlignment(Pos.CENTER);
            content.setPadding(new Insets(8, 12, 8, 12));

            StackPane frame = IconFactory.createNineSlicePanel(cmdFrames[i], content, 12, 1);
            frame.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

            Region emptyOverlay = new Region();
            emptyOverlay.setMouseTransparent(true);
            StackPane selectCorners = IconFactory.createNineSlicePanel(
                    "/media/image/battle/battle_select_corners.png", emptyOverlay, 8, 2);
            selectCorners.setMouseTransparent(true);
            selectCorners.setVisible(i == 0);
            cmdSelectOverlays[i] = selectCorners;

            StackPane graphic = new StackPane(frame, selectCorners);
            graphic.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

            Button b = new Button();
            b.setGraphic(graphic);
            b.getStyleClass().add("battle-cmd-btn");
            b.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            b.setOnMouseEntered(e -> {
                cmdIndex[0] = idx;
                syncCmdCursors.run();
            });
            b.setOnAction(e -> {
                cmdIndex[0] = idx;
                syncCmdCursors.run();
                runCommandAction.run();
            });
            cmdGrid.add(b, i % 2, i / 2);
        }
        StackPane cmdPanel = new StackPane(cmdGrid);

        /* ---------- Build 2x2 Element-Colored Move Cards (Ref 2: Type Frame + Icon + PP + Red Corners) ---------- */
        StackPane[] moveSelectOverlays = new StackPane[4];
        Label[] movePpLabels = new Label[4];
        GridPane moveGrid = createTwoByTwoGrid();
        moveGrid.setHgap(10);
        moveGrid.setVgap(10);

        Runnable syncMoveCursors = () -> {
            for (int i = 0; i < player.moves.size(); i++) {
                moveSelectOverlays[i].setVisible(i == moveIndex[0]);
                MoveSpec spec = player.moves.get(i);
                movePpLabels[i].setText("PP " + player.currentPp[i] + "/" + spec.maxPp());
            }
        };

        for (int i = 0; i < player.moves.size(); i++) {
            final int idx = i;
            MoveSpec m = player.moves.get(i);

            Label nameLbl = new Label(m.name());
            nameLbl.getStyleClass().add("battle-move-title");
            nameLbl.setAlignment(Pos.CENTER);

            ImageView elemIcon = IconFactory.createPixelSprite(elementIconPath(m.element()), 16, 16);
            Label typeChip = new Label(shortElementName(m.element()));
            typeChip.getStyleClass().addAll("battle-type-chip", elementChipClass(m.element()));
            Label ppLbl = new Label("PP " + player.currentPp[i] + "/" + m.maxPp());
            ppLbl.getStyleClass().add("battle-move-pp");
            movePpLabels[i] = ppLbl;

            HBox bottomRow = new HBox(6, elemIcon, typeChip, ppLbl);
            bottomRow.setAlignment(Pos.CENTER);

            VBox cardInner = new VBox(4, nameLbl, bottomRow);
            cardInner.setAlignment(Pos.CENTER);
            cardInner.setPadding(new Insets(8, 10, 8, 10));

            StackPane cardFrame = IconFactory.createNineSlicePanel(elementMoveFramePath(m.element()), cardInner, 10, 1);
            cardFrame.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

            Region emptyOverlay = new Region();
            emptyOverlay.setMouseTransparent(true);
            StackPane selectCorners = IconFactory.createNineSlicePanel(
                    "/media/image/battle/battle_select_corners.png", emptyOverlay, 8, 2);
            selectCorners.setMouseTransparent(true);
            selectCorners.setVisible(i == 0);
            moveSelectOverlays[i] = selectCorners;

            StackPane graphic = new StackPane(cardFrame, selectCorners);
            graphic.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

            Button b = new Button();
            b.setGraphic(graphic);
            b.getStyleClass().add("battle-cmd-btn");
            b.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            b.setOnMouseEntered(e -> {
                moveIndex[0] = idx;
                syncMoveCursors.run();
            });
            b.setOnAction(e -> {
                moveIndex[0] = idx;
                syncMoveCursors.run();
                executePlayerMoveRef[0].accept(idx);
            });
            moveGrid.add(b, i % 2, i / 2);
        }

        StackPane movePanel = new StackPane(moveGrid);

        showCommandMenuRef[0] = () -> {
            mode[0] = UiMode.COMMAND_MENU;
            syncCmdCursors.run();
            rightPanelHost.getChildren().setAll(cmdPanel);
            say.accept(player.name + " sẽ làm gì tiếp theo?", null);
            Platform.runLater(root::requestFocus);
        };

        showMoveMenuRef[0] = () -> {
            mode[0] = UiMode.MOVE_MENU;
            syncMoveCursors.run();
            rightPanelHost.getChildren().setAll(movePanel);
            say.accept("Chọn chiêu thức cho " + player.name + "!  ([ESC] để quay lại)", null);
            Platform.runLater(root::requestFocus);
        };

        /* ---------- Execute Player Move -> Animations -> Enemy Counter Turn ---------- */
        executePlayerMoveRef[0] = idx -> {
            if (mode[0] != UiMode.MOVE_MENU) {
                return;
            }
            BattleUseCase.BattleView turn = battleUseCase.submit(BattleUseCase.BattleCommand.skill(idx));
            syncCombatant(player, turn.player());
            syncCombatant(enemy, turn.opponent());
            syncMoveCursors.run();
            if (!turn.actionAccepted()) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept(battleMessage(turn, "Không thể sử dụng chiêu thức này."), showMoveMenuRef[0]);
                return;
            }
            mode[0] = UiMode.ANIMATING;
            rightPanelHost.getChildren().setAll(cmdPanel);
            say.accept(battleMessage(turn, "Lượt đấu đã được xử lý."), null);
            playAttackSequence(playerView, enemyView, +28.0, navigator.isReducedMotion(), () ->
                    animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp, navigator.isReducedMotion(), () ->
                            animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                                    navigator.isReducedMotion(), () -> {
                                        Runnable finishTurn = () -> {
                                            if (!showTerminalMessage(turn, player, enemy, mode, say,
                                                    onReturnToOverworld)) {
                                                showCommandMenuRef[0].run();
                                            }
                                        };
                                        if (turn.experienceAwarded() > 0) {
                                            if (navigator.isReducedMotion()) {
                                                playerExpBar.setProgress(player.expRatio);
                                                finishTurn.run();
                                            } else {
                                                Timeline experienceAnimation = new Timeline(new KeyFrame(
                                                        Duration.millis(420),
                                                        new KeyValue(playerExpBar.progressProperty(), player.expRatio)
                                                ));
                                                experienceAnimation.setOnFinished(event -> finishTurn.run());
                                                experienceAnimation.play();
                                            }
                                        } else {
                                            finishTurn.run();
                                        }
                                    })
                    )
            );
        };

        /* ---------- Advance Dialogue Helper ---------- */
        Runnable advanceMessage = () -> {
            if (mode[0] != UiMode.MESSAGE_WAIT) {
                return;
            }
            if (typewriterRef[0] != null && typewriterRef[0].getStatus() == Animation.Status.RUNNING) {
                typewriterRef[0].stop();
                msgText.setText(fullMessage[0]);
                if (afterMessage[0] != null) {
                    msgArrow.setVisible(true);
                    arrowBounce.play();
                }
                return;
            }
            Runnable next = afterMessage[0];
            afterMessage[0] = null;
            msgArrow.setVisible(false);
            arrowBounce.stop();
            if (next != null) {
                next.run();
            }
        };
        messageBox.setOnMouseClicked(e -> advanceMessage.run());

        /* ---------- Full Keyboard Control (2x2 Grid + Confirm + Back) ---------- */
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            KeyCode code = e.getCode();
            if (mode[0] == UiMode.MESSAGE_WAIT) {
                if (code == KeyCode.E || code == KeyCode.SPACE || code == KeyCode.ENTER) {
                    advanceMessage.run();
                    e.consume();
                }
                return;
            }
            if (mode[0] == UiMode.COMMAND_MENU) {
                if (code == KeyCode.RIGHT || code == KeyCode.D) {
                    cmdIndex[0] = (cmdIndex[0] % 2 == 0) ? cmdIndex[0] + 1 : cmdIndex[0] - 1;
                    syncCmdCursors.run();
                    e.consume();
                } else if (code == KeyCode.LEFT || code == KeyCode.A) {
                    cmdIndex[0] = (cmdIndex[0] % 2 == 1) ? cmdIndex[0] - 1 : cmdIndex[0] + 1;
                    syncCmdCursors.run();
                    e.consume();
                } else if (code == KeyCode.DOWN || code == KeyCode.S || code == KeyCode.UP || code == KeyCode.W) {
                    cmdIndex[0] = (cmdIndex[0] + 2) % 4;
                    syncCmdCursors.run();
                    e.consume();
                } else if (code == KeyCode.E || code == KeyCode.SPACE || code == KeyCode.ENTER) {
                    runCommandAction.run();
                    e.consume();
                }
                return;
            }
            if (mode[0] == UiMode.MOVE_MENU) {
                if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
                    showCommandMenuRef[0].run();
                    e.consume();
                } else if (code == KeyCode.RIGHT || code == KeyCode.D) {
                    moveIndex[0] = (moveIndex[0] % 2 == 0) ? moveIndex[0] + 1 : moveIndex[0] - 1;
                    syncMoveCursors.run();
                    e.consume();
                } else if (code == KeyCode.LEFT || code == KeyCode.A) {
                    moveIndex[0] = (moveIndex[0] % 2 == 1) ? moveIndex[0] - 1 : moveIndex[0] + 1;
                    syncMoveCursors.run();
                    e.consume();
                } else if (code == KeyCode.DOWN || code == KeyCode.S || code == KeyCode.UP || code == KeyCode.W) {
                    moveIndex[0] = (moveIndex[0] + 2) % 4;
                    syncMoveCursors.run();
                    e.consume();
                } else if (code == KeyCode.E || code == KeyCode.SPACE || code == KeyCode.ENTER) {
                    executePlayerMoveRef[0].accept(moveIndex[0]);
                    e.consume();
                }
            }
        });

        /* ---------- Assemble Full Battle Layout ---------- */
        HBox bottomDock = new HBox(12, messageBox, rightPanelHost);
        bottomDock.setPrefHeight(176);
        bottomDock.setMinHeight(168);
        bottomDock.setMaxHeight(188);
        bottomDock.setPadding(new Insets(12, 16, 14, 16));
        bottomDock.getStyleClass().add("battle-dock-bar");

        VBox shell = new VBox(arenaPane, bottomDock);
        root.getChildren().add(shell);

        // Initial battle intro
        rightPanelHost.getChildren().setAll(cmdPanel);
        syncCmdCursors.run();
        mode[0] = UiMode.MESSAGE_WAIT;

        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                Platform.runLater(() -> {
                    layoutArena.run();
                    root.requestFocus();
                    if (!navigator.isReducedMotion()) {
                        enemyBob.play();
                        playerBob.play();
                    }
                    say.accept("Một " + enemy.name + " hoang dã (Lv." + enemy.level + ") bất ngờ xuất hiện! Tiến lên, "
                            + player.name + "!", showCommandMenuRef[0]);
                });
            } else {
                enemyBob.stop();
                playerBob.stop();
                arrowBounce.stop();
                if (typewriterRef[0] != null) {
                    typewriterRef[0].stop();
                }
            }
        });

        return root;
    }


    /* ======================================================================
       Animations: Attack Lunge, Defender Flash/Shake, Smooth HP Drain
       ====================================================================== */
    private static void playAttackSequence(
            Node attacker,
            Node defender,
            double lungeDeltaX,
            boolean reducedMotion,
            Runnable onFinished
    ) {
        if (reducedMotion) {
            onFinished.run();
            return;
        }
        TranslateTransition lungeOut = new TranslateTransition(Duration.millis(110), attacker);
        lungeOut.setByX(lungeDeltaX);
        TranslateTransition lungeBack = new TranslateTransition(Duration.millis(110), attacker);
        lungeBack.setByX(-lungeDeltaX);

        Timeline hitFlashShake = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(defender.opacityProperty(), 0.2), new KeyValue(defender.translateXProperty(), 8)),
                new KeyFrame(Duration.millis(65), new KeyValue(defender.opacityProperty(), 1.0), new KeyValue(defender.translateXProperty(), -8)),
                new KeyFrame(Duration.millis(130), new KeyValue(defender.opacityProperty(), 0.2), new KeyValue(defender.translateXProperty(), 6)),
                new KeyFrame(Duration.millis(195), new KeyValue(defender.opacityProperty(), 1.0), new KeyValue(defender.translateXProperty(), -4)),
                new KeyFrame(Duration.millis(260), new KeyValue(defender.opacityProperty(), 1.0), new KeyValue(defender.translateXProperty(), 0))
        );

        SequentialTransition seq = new SequentialTransition(lungeOut, lungeBack, hitFlashShake);
        seq.setOnFinished(e -> onFinished.run());
        seq.play();
    }

    private static void animateHpBar(
            ProgressBar bar,
            Label numLabel,
            int targetHp,
            int maxHp,
            boolean reducedMotion,
            Runnable onFinished
    ) {
        double targetRatio = Math.max(0.0, Math.min(1.0, (double) targetHp / maxHp));
        numLabel.setText(targetHp + " / " + maxHp);

        if (reducedMotion) {
            bar.setProgress(targetRatio);
            applyHpBarColorClass(bar, targetRatio);
            onFinished.run();
            return;
        }
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(360), new KeyValue(bar.progressProperty(), targetRatio)));
        bar.progressProperty().addListener((obs, o, n) -> applyHpBarColorClass(bar, n.doubleValue()));
        tl.setOnFinished(e -> {
            applyHpBarColorClass(bar, targetRatio);
            onFinished.run();
        });
        tl.play();
    }

    private static void applyHpBarColorClass(ProgressBar bar, double ratio) {
        bar.getStyleClass().removeAll("battle-hp-high", "battle-hp-mid", "battle-hp-low");
        if (ratio > 0.5) {
            bar.getStyleClass().add("battle-hp-high");
        } else if (ratio > 0.2) {
            bar.getStyleClass().add("battle-hp-mid");
        } else {
            bar.getStyleClass().add("battle-hp-low");
        }
    }

    private static TranslateTransition createIdleBob(Node node, double deltaY, double seconds) {
        TranslateTransition tt = new TranslateTransition(Duration.seconds(seconds), node);
        tt.setFromY(0);
        tt.setToY(deltaY);
        tt.setAutoReverse(true);
        tt.setCycleCount(Animation.INDEFINITE);
        return tt;
    }

    /* ======================================================================
       UI Demo Combatants (Cleanly Swappable by Team)
       ====================================================================== */
    private static CombatantVm buildStarterVm(String name, String element, int level) {
        String key = resolveSpeciesKey(name, element);
        return switch (key) {
            case "aquafin" -> new CombatantVm(
                    "aquafin", "AQUAFIN", "HỆ NƯỚC", "pill-water", level, 50, 0.28,
                    List.of(
                            new MoveSpec("Tia Nước", "HỆ NƯỚC", "pill-water", 40, 25),
                            new MoveSpec("Sóng Xoáy", "HỆ NƯỚC", "pill-water", 55, 15),
                            new MoveSpec("Vây Bạc", "THƯỜNG", "pill-neutral", 45, 20),
                            new MoveSpec("Bọt Biển", "HỆ NƯỚC", "pill-water", 35, 30)
                    )
            );
            case "pyrodillo" -> new CombatantVm(
                    "pyrodillo", "PYRODILLO", "HỆ LỬA", "pill-fire", level, 48, 0.28,
                    List.of(
                            new MoveSpec("Tia Lửa", "HỆ LỬA", "pill-fire", 40, 25),
                            new MoveSpec("Lăn Giáp Nhiệt", "HỆ LỬA", "pill-fire", 60, 12),
                            new MoveSpec("Vuốt Sắt", "THƯỜNG", "pill-neutral", 45, 25),
                            new MoveSpec("Húc Mạnh", "THƯỜNG", "pill-neutral", 50, 20)
                    )
            );
            default -> new CombatantVm(
                    "leafelin", "LEAFELIN", "HỆ CỎ", "pill-leaf", level, 52, 0.28,
                    List.of(
                            new MoveSpec("Lá Sắc", "HỆ CỎ", "pill-leaf", 45, 25),
                            new MoveSpec("Quất Dây Leo", "HỆ CỎ", "pill-leaf", 55, 15),
                            new MoveSpec("Cào Nhanh", "THƯỜNG", "pill-neutral", 40, 30),
                            new MoveSpec("Hấp Thụ", "HỆ CỎ", "pill-leaf", 35, 20)
                    )
            );
        };
    }

    private static BattleUseCase.CombatantSetup toSetup(CombatantVm combatant) {
        List<BattleUseCase.MoveSetup> moves = java.util.stream.IntStream.range(0, combatant.moves.size())
                .mapToObj(index -> {
                    MoveSpec move = combatant.moves.get(index);
                    return new BattleUseCase.MoveSetup(
                            combatant.speciesKey + "-move-" + index,
                            move.name(),
                            battleElementCode(move.element()),
                            move.power(),
                            move.maxPp()
                    );
                })
                .toList();
        return new BattleUseCase.CombatantSetup(
                combatant.speciesKey,
                combatant.name,
                battleElementCode(combatant.element),
                combatant.level,
                combatant.maxHp,
                moves
        );
    }

    private static void syncCombatant(CombatantVm combatant, BattleUseCase.CombatantView state) {
        combatant.level = state.level();
        combatant.hp = state.hp();
        combatant.maxHp = state.maxHp();
        combatant.expRatio = state.experienceToNextLevel() == 0
                ? 1.0
                : (double) state.experience() / state.experienceToNextLevel();
        for (int i = 0; i < Math.min(combatant.currentPp.length, state.moves().size()); i++) {
            combatant.currentPp[i] = state.moves().get(i).pp();
        }
    }

    private static String battleElementCode(String element) {
        if (element.contains("LỬA")) return "FIRE";
        if (element.contains("NƯỚC")) return "WATER";
        if (element.contains("CỎ")) return "GRASS";
        return "NORMAL";
    }

    private static String battleMessage(BattleUseCase.BattleView result, String fallback) {
        String message = result.events().stream()
                .map(BattleUseCase.BattleEventView::description)
                .filter(description -> description != null && !description.isBlank())
                .reduce((first, second) -> first + " " + second)
                .orElse("");
        return message.isBlank() ? fallback : message;
    }

    private static boolean showTerminalMessage(
            BattleUseCase.BattleView result,
            CombatantVm player,
            CombatantVm enemy,
            UiMode[] mode,
            java.util.function.BiConsumer<String, Runnable> say,
            Runnable onReturnToOverworld
    ) {
        if (!result.finished()) {
            return false;
        }

        String message;
        if (result.captured()) {
            message = "Chúc mừng, bạn đã thu phục được " + enemy.name + "!";
        } else {
            message = switch (result.outcome()) {
                case "PLAYER_WIN" -> enemy.name + " đã gục ngã! " + player.name + " chiến thắng, nhận "
                        + result.experienceAwarded() + " EXP và " + result.moneyAwarded() + " tiền!";
                case "PLAYER_LOSE" -> player.name + " đã kiệt sức. Bạn được đưa về làng để hồi phục.";
                case "DRAW" -> "Bạn đã rút lui an toàn khỏi trận đấu!";
                default -> "Trận đấu đã kết thúc.";
            };
        }
        mode[0] = UiMode.MESSAGE_WAIT;
        say.accept(message, () -> {
            mode[0] = UiMode.BATTLE_OVER;
            onReturnToOverworld.run();
        });
        return true;
    }

    private static CombatantVm buildWildOpponentVm(String playerSpeciesKey, String areaId) {
        List<String> pool = List.of("leafelin", "pyrodillo", "aquafin");
        String picked = pool.get(RNG.nextInt(pool.size()));
        if (picked.equals(playerSpeciesKey)) {
            picked = pool.get((pool.indexOf(picked) + 1) % pool.size());
        }
        int wildLevel = "cave".equalsIgnoreCase(areaId) ? 6 : 4;
        return switch (picked) {
            case "aquafin" -> buildStarterVm("AQUAFIN", "HỆ NƯỚC", wildLevel);
            case "pyrodillo" -> buildStarterVm("PYRODILLO", "HỆ LỬA", wildLevel);
            default -> buildStarterVm("LEAFELIN", "HỆ CỎ", wildLevel);
        };
    }

    private static String resolveSpeciesKey(String name, String element) {
        String n = name == null ? "" : name.toLowerCase();
        String el = element == null ? "" : element.toLowerCase();
        if (n.contains("aqua") || el.contains("nước")) return "aquafin";
        if (n.contains("pyro") || el.contains("lửa")) return "pyrodillo";
        return "leafelin";
    }


    private static String elementIconPath(String element) {
        if ("HỆ LỬA".equals(element)) return "/media/image/battle/icon_elem_fire.png";
        if ("HỆ NƯỚC".equals(element)) return "/media/image/battle/icon_elem_water.png";
        if ("HỆ CỎ".equals(element)) return "/media/image/battle/icon_elem_grass.png";
        return "/media/image/battle/icon_elem_normal.png";
    }

    private static String elementMoveFramePath(String element) {
        if ("HỆ LỬA".equals(element)) return "/media/image/battle/battle_move_fire.png";
        if ("HỆ NƯỚC".equals(element)) return "/media/image/battle/battle_move_water.png";
        if ("HỆ CỎ".equals(element)) return "/media/image/battle/battle_move_grass.png";
        return "/media/image/battle/battle_move_normal.png";
    }

    private static String elementChipClass(String element) {
        if ("HỆ LỬA".equals(element)) return "chip-fire";
        if ("HỆ NƯỚC".equals(element)) return "chip-water";
        if ("HỆ CỎ".equals(element)) return "chip-grass";
        return "chip-normal";
    }

    private static String shortElementName(String element) {
        if ("HỆ LỬA".equals(element)) return "LỬA";
        if ("HỆ NƯỚC".equals(element)) return "NƯỚC";
        if ("HỆ CỎ".equals(element)) return "CỎ";
        return "THƯỜNG";
    }

    private static GridPane createTwoByTwoGrid() {
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(50);
            cc.setHgrow(Priority.ALWAYS);
            g.getColumnConstraints().add(cc);

            RowConstraints rc = new RowConstraints();
            rc.setPercentHeight(50);
            rc.setVgrow(Priority.ALWAYS);
            g.getRowConstraints().add(rc);
        }
        return g;
    }

    private static Region createSpacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }
}
