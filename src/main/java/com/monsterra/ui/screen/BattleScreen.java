package com.monsterra.ui.screen;

import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.UiComponents;
import com.monsterra.ui.board.BattlePlate;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.navigation.SceneNavigator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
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
import javafx.scene.control.ScrollPane;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 16-bit Gen-3 GBA style Turn-Based Battle UI/UX Screen for MONSTERRA:
 * - Crisp nearest-neighbor tropical valley battle arena (battle_bg_grass.png, 384x216)
 * - 64x64 front.png (enemy) & back.png (player) sprites scaled at integer 3x (192x192, setSmooth(false))
 * - 9-sliced panel_dialog.png (8px corners, 3x scale) for Enemy HUD, Player HUD, Message Box & Command/Move Panels
 * - Animated HP bar (Green -> Amber -> Red), EXP bar, attack lunge, defender flash/shake & typewriter battle log
 * - Clean UI/UX architecture ready to bind to BattleEngine via BattleCallbacks
 */
public final class BattleScreen {

    private static final double CHARS_PER_SEC = 55.0;
    private static final Random RNG = new Random();

    public record MoveSpec(
            String name,
            String element,
            String pillClass,
            int power,
            int cooldown,
            int initialCooldown
    ) {
        public MoveSpec(String name, String element, String pillClass, int power, int initialCooldown) {
            this(name, element, pillClass, power, 0, initialCooldown);
        }
    }

    public static final class CombatantVm {
        public String speciesKey;
        public String name;
        public String element;
        public String pillClass;
        public int level;
        public int maxHp;
        public int hp;
        public double expRatio;
        public String statusLabel = "";
        public List<MoveSpec> moves;
        public int[] currentCooldown;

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
            this.currentCooldown = new int[moves.size()];
            for (int i = 0; i < moves.size(); i++) {
                this.currentCooldown[i] = moves.get(i).cooldown();
            }
        }
    }

    private enum UiMode {
        MESSAGE_WAIT,
        COMMAND_MENU,
        MOVE_MENU,
        BAG_MENU,
        PARTY_MENU,
        FORCED_SWITCH_MENU,
        ANIMATING,
        BATTLE_OVER
    }

    private BattleScreen() {
    }

    public static Node createWildBattle(
            SceneNavigator navigator,
            String trainerName,
            String playerStarterName,
            String playerStarterElement,
            String areaId,
            Runnable onReturnToOverworld
    ) {
        CombatantVm player = buildStarterVm(playerStarterName, playerStarterElement, 5);
        CombatantVm enemy = buildWildOpponentVm(player.speciesKey, areaId);
        return create(navigator, trainerName, player, enemy, onReturnToOverworld, null);
    }

    /**
     * Creates a battle screen driven by the authoritative {@link GameSessionUseCase}
     * battle engine. The UI only renders state and forwards player choices; damage,
     * capture, rewards, AI turns, and save handling remain owned by the domain layer.
     */
    public static Node createActiveBattle(
            SceneNavigator navigator,
            GameSessionUseCase sessionService,
            Runnable onReturnToOverworld
    ) {
        Battle battle = sessionService.getActiveBattle();
        if (battle == null) {
            throw new IllegalStateException("No active battle to render.");
        }
        CombatantVm player = buildCombatantVm(battle.getPlayerActiveMonster());
        CombatantVm enemy = buildCombatantVm(battle.getEnemyActiveMonster());
        syncCombatantVm(player, battle.getPlayerActiveMonster(), sessionService);
        syncCombatantVm(enemy, battle.getEnemyActiveMonster(), sessionService);
        return create(
                navigator,
                battle.getPlayerTrainer().getName(),
                player,
                enemy,
                onReturnToOverworld,
                sessionService
        );
    }

    public static Node create(
            SceneNavigator navigator,
            String trainerName,
            CombatantVm player,
            CombatantVm enemy,
            Runnable onReturnToOverworld
    ) {
        return create(navigator, trainerName, player, enemy, onReturnToOverworld, null);
    }

    private static Node create(
            SceneNavigator navigator,
            String trainerName,
            CombatantVm player,
            CombatantVm enemy,
            Runnable onReturnToOverworld,
            GameSessionUseCase liveSession
    ) {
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
        ImageView enemyElemIcon = IconFactory.createPixelSprite(elementIconPath(enemy.element), 14, 14);
        Label enemyStatusLbl = new Label(enemy.statusLabel);
        enemyStatusLbl.getStyleClass().addAll("battle-type-chip", "pill-neutral");
        enemyStatusLbl.setVisible(!enemy.statusLabel.isBlank());
        enemyStatusLbl.setManaged(!enemy.statusLabel.isBlank());
        Label enemyLvLbl = new Label("Lv." + enemy.level);
        enemyLvLbl.getStyleClass().add("battle-hud-lv");
        HBox enemyTopRow = new HBox(6, enemyNameLbl, enemyElemIcon, enemyStatusLbl, createSpacer(), enemyLvLbl);
        enemyTopRow.setAlignment(Pos.CENTER_LEFT);

        double initialEnemyRatio = enemy.maxHp > 0 ? Math.clamp((double) enemy.hp / enemy.maxHp, 0.0, 1.0) : 1.0;
        ProgressBar enemyHpBar = new ProgressBar(initialEnemyRatio);
        enemyHpBar.getStyleClass().add("battle-hp-bar");
        applyHpBarColorClass(enemyHpBar, initialEnemyRatio);
        enemyHpBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(enemyHpBar, Priority.ALWAYS);
        Label enemyHpTag = new Label("HP");
        enemyHpTag.getStyleClass().add("battle-hp-tag");
        HBox enemyCapsuleContent = new HBox(8, enemyHpTag, enemyHpBar);
        enemyCapsuleContent.setAlignment(Pos.CENTER_LEFT);
        enemyCapsuleContent.setPadding(new Insets(3, 8, 3, 8));
        StackPane enemyHpCapsule = IconFactory.createNineSlicePanel(
                "/media/image/battle/battle_hp_capsule.png", enemyCapsuleContent, 5, 2);

        Label enemyHpNum = new Label(enemy.hp + " / " + enemy.maxHp);
        enemyHpNum.getStyleClass().add("battle-hud-hp-num");
        HBox enemyHpNumRow = new HBox(createSpacer(), enemyHpNum);

        VBox enemyHudInner = new VBox(3, enemyTopRow, enemyHpCapsule, enemyHpNumRow);
        enemyHudInner.setPadding(new Insets(8, 14, 6, 14));
        StackPane enemyHud = IconFactory.createNineSlicePanel("/media/image/battle/battle_stat_plate.png", enemyHudInner, 8, 2);
        enemyHud.setPrefWidth(280);
        enemyHud.setMaxWidth(280);
        enemyHud.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(enemyHud, Pos.TOP_LEFT);
        StackPane.setMargin(enemyHud, new Insets(22, 0, 0, 26));

        // Player Stat HUD (Bottom-Right of Battle Stage) — Sleek DS metallic plate + dark HP capsule + EXP
        Label playerNameLbl = new Label(player.name);
        playerNameLbl.getStyleClass().add("battle-hud-name");
        ImageView playerElemIcon = IconFactory.createPixelSprite(elementIconPath(player.element), 14, 14);
        Label playerStatusLbl = new Label(player.statusLabel);
        playerStatusLbl.getStyleClass().addAll("battle-type-chip", "pill-neutral");
        playerStatusLbl.setVisible(!player.statusLabel.isBlank());
        playerStatusLbl.setManaged(!player.statusLabel.isBlank());
        Label playerLvLbl = new Label("Lv." + player.level);
        playerLvLbl.getStyleClass().add("battle-hud-lv");
        HBox playerTopRow = new HBox(6, playerNameLbl, playerElemIcon, playerStatusLbl, createSpacer(), playerLvLbl);
        playerTopRow.setAlignment(Pos.CENTER_LEFT);

        double initialPlayerRatio = player.maxHp > 0 ? Math.clamp((double) player.hp / player.maxHp, 0.0, 1.0) : 1.0;
        ProgressBar playerHpBar = new ProgressBar(initialPlayerRatio);
        playerHpBar.getStyleClass().add("battle-hp-bar");
        applyHpBarColorClass(playerHpBar, initialPlayerRatio);
        playerHpBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(playerHpBar, Priority.ALWAYS);
        Label playerHpTag = new Label("HP");
        playerHpTag.getStyleClass().add("battle-hp-tag");
        HBox playerCapsuleContent = new HBox(8, playerHpTag, playerHpBar);
        playerCapsuleContent.setAlignment(Pos.CENTER_LEFT);
        playerCapsuleContent.setPadding(new Insets(3, 8, 3, 8));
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

        VBox playerHudInner = new VBox(3, playerTopRow, playerHpCapsule, playerHpNumRow, expRow);
        playerHudInner.setPadding(new Insets(8, 14, 6, 14));
        StackPane playerHud = IconFactory.createNineSlicePanel("/media/image/battle/battle_stat_plate.png", playerHudInner, 8, 2);
        playerHud.setPrefWidth(296);
        playerHud.setMaxWidth(296);
        playerHud.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(playerHud, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(playerHud, new Insets(0, 26, 18, 0));

        // Compact pixel plates (the original UI design) replace the CSS stat plates; the old controls stay
        // in the scene (hidden) because the fight logic keeps them up to date and the plates mirror them.
        enemyHud.setVisible(false);
        enemyHud.setManaged(false);
        playerHud.setVisible(false);
        playerHud.setManaged(false);
        BattlePlate enemyPlate = new BattlePlate(false, () -> enemy.element, () -> enemy.statusLabel);
        enemyPlate.follow(enemyNameLbl, enemyLvLbl, enemyStatusLbl, enemyHpBar, enemyHpNum);
        BattlePlate playerPlate = new BattlePlate(true, () -> player.element, () -> player.statusLabel);
        playerPlate.follow(playerNameLbl, playerLvLbl, playerStatusLbl, playerHpBar, playerHpNum);
        StackPane.setAlignment(enemyPlate, Pos.TOP_LEFT);
        StackPane.setMargin(enemyPlate, new Insets(18, 0, 0, 22));
        StackPane.setAlignment(playerPlate, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(playerPlate, new Insets(0, 22, 16, 0));
        javafx.beans.binding.IntegerBinding plateScale = javafx.beans.binding.Bindings.createIntegerBinding(
                () -> LogicalBoard.fit(root.getWidth(), root.getHeight()), root.widthProperty(), root.heightProperty());
        enemyPlate.bindScale(plateScale);
        playerPlate.bindScale(plateScale);

        StackPane arenaPane = new StackPane(arenaCanvas, spriteStage, enemyHud, playerHud, enemyPlate, playerPlate);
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
        ControlsBarText controlsText = new ControlsBarText("Enter / Space / E: Tiếp tục");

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
        final boolean live = liveSession != null;
        final AtomicReference<Consumer<BattleAction>> resolveLiveTurnRef = new AtomicReference<>();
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
        final Runnable[] showBagMenuRef = new Runnable[1];
        final AtomicReference<Consumer<Boolean>> showPartyMenuRef = new AtomicReference<>();
        final Runnable[] syncLegalCommandStatesRef = new Runnable[1];

        java.util.function.BiConsumer<String, Runnable> say = (text, onDone) -> {
            if (typewriterRef[0] != null) {
                typewriterRef[0].stop();
            }
            fullMessage[0] = text;
            afterMessage[0] = onDone;
            controlsText.setText(onDone == null ? "Đang xử lý lượt đấu..." : "Enter / Space / E: Tiếp tục");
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
        String[] cmdLabels = {"CHIẾN ĐẤU", "TÚI ĐỒ", "ĐỘI HÌNH", "THOÁT"};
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
        Button[] cmdButtons = new Button[4];
        GridPane cmdGrid = createTwoByTwoGrid();
        cmdGrid.setHgap(10);
        cmdGrid.setVgap(10);

        syncLegalCommandStatesRef[0] = () -> {
            if (!live) {
                return;
            }
            boolean forcedSwitch = liveSession.isForcedSwitchPending();
            boolean hasSkill = liveSession.getLegalPlayerActions().stream()
                    .anyMatch(a -> a.getType() == ActionType.SKILL);
            cmdButtons[0].setDisable(forcedSwitch || !hasSkill);
            cmdButtons[1].setDisable(forcedSwitch || !liveSession.isBagLegal());
            cmdButtons[2].setDisable(!liveSession.isSwitchLegal());
            cmdButtons[3].setDisable(forcedSwitch || !liveSession.isEscapeLegal());
        };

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
            if (cmdButtons[cmdIndex[0]] != null && cmdButtons[cmdIndex[0]].isDisable()) {
                return;
            }
            switch (cmdIndex[0]) {
                case 0 -> showMoveMenuRef[0].run();
                case 1 -> {
                    if (live) {
                        showBagMenuRef[0].run();
                        return;
                    }
                    // Quick UI Bag action: heal with Potion or attempt Capture Orb
                    mode[0] = UiMode.ANIMATING;
                    if (player.hp < player.maxHp && potionsLeft[0] > 0) {
                        potionsLeft[0]--;
                        int healAmt = Math.min(player.maxHp - player.hp, 20);
                        player.hp += healAmt;
                        animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp, navigator.isReducedMotion(), () -> {
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept(trainerName + " dùng Bình Hồi Phục! " + player.name + " hồi " + healAmt
                                    + " HP (còn " + potionsLeft[0] + " bình).", () -> executeEnemyCounterTurn(
                                    navigator, player, enemy, playerView, enemyView, playerHpBar, playerHpNum,
                                    mode, say, showCommandMenuRef[0], onReturnToOverworld
                            ));
                        });
                    } else if (orbsLeft[0] > 0) {
                        orbsLeft[0]--;
                        double hpFactor = 1.0 - ((double) enemy.hp / enemy.maxHp);
                        boolean caught = hpFactor >= 0.45 || RNG.nextDouble() < 0.35;
                        mode[0] = UiMode.MESSAGE_WAIT;
                        if (caught) {
                            say.accept(trainerName + " ném Bóng MONSTERRA! Chúc mừng, bạn đã thu phục được "
                                    + enemy.name + "!", () -> {
                                mode[0] = UiMode.BATTLE_OVER;
                                onReturnToOverworld.run();
                            });
                        } else {
                            say.accept(trainerName + " ném Bóng MONSTERRA nhưng " + enemy.name
                                    + " đã thoát ra! (Hãy làm yếu nó thêm — còn " + orbsLeft[0] + " bóng).", () ->
                                    executeEnemyCounterTurn(
                                            navigator, player, enemy, playerView, enemyView, playerHpBar, playerHpNum,
                                            mode, say, showCommandMenuRef[0], onReturnToOverworld
                                    ));
                        }
                    } else {
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept("Túi đồ hiện không còn vật phẩm dùng trong trận!", showCommandMenuRef[0]);
                    }
                }
                case 2 -> {
                    if (live) {
                        showPartyMenuRef.get().accept(false);
                        return;
                    }
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept("Đội hình hiện tại: " + player.name + " (Lv." + player.level + ", "
                            + player.hp + "/" + player.maxHp + " HP). Chưa có quái thú dự bị để đổi!", showCommandMenuRef[0]);
                }
                case 3 -> {
                    if (live) {
                        Battle battle = liveSession.getActiveBattle();
                        Monster active = battle != null ? battle.getPlayerActiveMonster() : null;
                        if (active == null) {
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept("Không thể rút lui lúc này!", showCommandMenuRef[0]);
                        } else {
                            mode[0] = UiMode.ANIMATING;
                            resolveLiveTurnRef.get().accept(BattleAction.createEscapeAction(active.getId()));
                        }
                        return;
                    }
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept(trainerName + " và " + player.name + " đã rút lui an toàn khỏi trận đấu!", () -> {
                        mode[0] = UiMode.BATTLE_OVER;
                        onReturnToOverworld.run();
                    });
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
            cmdButtons[i] = b;
            b.setOnMouseEntered(e -> {
                cmdIndex[0] = idx;
                syncCmdCursors.run();
            });
            b.setOnAction(e -> {
                if (b.isDisable()) {
                    return;
                }
                cmdIndex[0] = idx;
                syncCmdCursors.run();
                runCommandAction.run();
            });
            cmdGrid.add(b, i % 2, i / 2);
        }
        StackPane cmdPanel = new StackPane(cmdGrid);
        syncLegalCommandStatesRef[0].run();

        /* ---------- Build 2x2 Element-Colored Move Cards (Type Frame + Icon + Cooldown + Red Corners) ---------- */
        StackPane[] moveSelectOverlays = new StackPane[4];
        Label[] moveCooldownLabels = new Label[4];
        GridPane moveGrid = createTwoByTwoGrid();
        moveGrid.setHgap(10);
        moveGrid.setVgap(10);

        Runnable syncMoveCursors = () -> {
            for (int i = 0; i < player.moves.size(); i++) {
                moveSelectOverlays[i].setVisible(i == moveIndex[0]);
                MoveSpec spec = player.moves.get(i);
                moveCooldownLabels[i].setText(spec.initialCooldown() == 0
                        ? "READY"
                        : player.currentCooldown[i] == 0 ? "READY" : "CD " + player.currentCooldown[i]);
            }
        };

        Runnable rebuildMoveCards = () -> {
            moveGrid.getChildren().clear();
            for (int i = 0; i < 4; i++) {
                moveSelectOverlays[i] = null;
                moveCooldownLabels[i] = null;
            }
            for (int i = 0; i < player.moves.size(); i++) {
                final int idx = i;
                MoveSpec m = player.moves.get(i);

                Label nameLbl = new Label(m.name());
                nameLbl.getStyleClass().add("battle-move-title");
                nameLbl.setAlignment(Pos.CENTER);

                ImageView elemIcon = IconFactory.createPixelSprite(elementIconPath(m.element()), 16, 16);
                Label typeChip = new Label(shortElementName(m.element()));
                typeChip.getStyleClass().addAll("battle-type-chip", elementChipClass(m.element()));
                Label cooldownLbl = new Label(m.initialCooldown() == 0
                        ? "READY" : player.currentCooldown[i] == 0 ? "READY" : "CD " + player.currentCooldown[i]);
                cooldownLbl.getStyleClass().add("battle-move-cooldown");
                moveCooldownLabels[i] = cooldownLbl;

                HBox bottomRow = new HBox(6, elemIcon, typeChip, cooldownLbl);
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
                b.setDisable(player.currentCooldown[i] > 0);
                b.setOnMouseEntered(e -> {
                    moveIndex[0] = idx;
                    syncMoveCursors.run();
                });
                b.setOnAction(e -> {
                    if (b.isDisable()) {
                        return;
                    }
                    moveIndex[0] = idx;
                    syncMoveCursors.run();
                    executePlayerMoveRef[0].accept(idx);
                });
                moveGrid.add(b, i % 2, i / 2);
            }
            if (!player.moves.isEmpty()) {
                moveIndex[0] = Math.min(moveIndex[0], player.moves.size() - 1);
            }
        };
        rebuildMoveCards.run();

        StackPane movePanel = new StackPane(moveGrid);

        showCommandMenuRef[0] = () -> {
            if (live && liveSession.isForcedSwitchPending()) {
                showPartyMenuRef.get().accept(true);
                return;
            }
            mode[0] = UiMode.COMMAND_MENU;
            syncLegalCommandStatesRef[0].run();
            syncCmdCursors.run();
            rightPanelHost.getChildren().setAll(cmdPanel);
            say.accept(player.name + " sẽ làm gì tiếp theo?", null);
            controlsText.setText("↑↓←→ Chọn  ·  Enter Xác nhận");
            Platform.runLater(root::requestFocus);
        };

        showMoveMenuRef[0] = () -> {
            mode[0] = UiMode.MOVE_MENU;
            syncMoveCursors.run();
            rightPanelHost.getChildren().setAll(movePanel);
            say.accept("Chọn chiêu thức cho " + player.name + "! ([ESC] để quay lại)", null);
            controlsText.setText("↑↓←→ Chọn chiêu  ·  Enter Dùng  ·  Esc Quay lại");
            Platform.runLater(root::requestFocus);
        };

        showBagMenuRef[0] = () -> {
            if (!live) {
                return;
            }
            Battle activeBattle = liveSession.getActiveBattle();
            Monster activeMonster = activeBattle != null ? activeBattle.getPlayerActiveMonster() : null;
            Monster enemyMonster = activeBattle != null ? activeBattle.getEnemyActiveMonster() : null;
            List<GameSessionUseCase.BattleItemOption> options = liveSession.getUsableBattleItems();
            if (activeMonster == null || options.isEmpty()) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Túi đồ không còn vật phẩm phù hợp để dùng lúc này!", showCommandMenuRef[0]);
                return;
            }
            mode[0] = UiMode.BAG_MENU;
            VBox listBox = new VBox(6);
            listBox.setPadding(new Insets(8, 12, 8, 12));
            for (GameSessionUseCase.BattleItemOption opt : options) {
                Button itemBtn = UiComponents.createButton(
                        opt.displayName() + " (x" + opt.quantity() + ")",
                        "btn-secondary",
                        () -> {
                            List<BattleAction> legal = liveSession.getLegalPlayerActions();
                            BattleAction chosen = legal.stream()
                                    .filter(a -> (a.getType() == ActionType.CATCH || a.getType() == ActionType.ITEM)
                                            && opt.itemId().equals(a.getItemId()))
                                    .findFirst()
                                    .orElseGet(() -> {
                                        String targetId = (opt.targetsOpponent() && enemyMonster != null)
                                                ? enemyMonster.getId()
                                                : activeMonster.getId();
                                        return opt.targetsOpponent()
                                                ? BattleAction.createCatchAction(
                                                        activeMonster.getId(), targetId, opt.itemId())
                                                : BattleAction.createItemAction(
                                                        activeMonster.getId(), targetId, opt.itemId());
                                    });
                            mode[0] = UiMode.ANIMATING;
                            rightPanelHost.getChildren().setAll(cmdPanel);
                            resolveLiveTurnRef.get().accept(chosen);
                        }
                );
                itemBtn.setMaxWidth(Double.MAX_VALUE);
                listBox.getChildren().add(itemBtn);
            }
            Button backBtn = UiComponents.createButton("QUAY LẠI [ESC]", "btn-utility", showCommandMenuRef[0]);
            backBtn.setMaxWidth(Double.MAX_VALUE);
            listBox.getChildren().add(backBtn);

            ScrollPane scroll = new ScrollPane(listBox);
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("transparent-scroll");
            StackPane bagPanel = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", scroll, 8, 2);
            rightPanelHost.getChildren().setAll(bagPanel);
            say.accept("Chọn vật phẩm trong túi đồ!  ([ESC] để quay lại)", null);
            controlsText.setText("Tab Chọn  ·  Enter Dùng  ·  Esc Quay lại");
            Platform.runLater(() -> listBox.getChildren().getFirst().requestFocus());
        };

        showPartyMenuRef.set(forced -> {
            if (!live) {
                return;
            }
            Battle activeBattle = liveSession.getActiveBattle();
            Monster activeMonster = activeBattle != null ? activeBattle.getPlayerActiveMonster() : null;
            List<GameSessionUseCase.PartyMemberOption> party = liveSession.getBattlePartyOptions();
            boolean anySwitchable = party.stream().anyMatch(GameSessionUseCase.PartyMemberOption::switchable);
            if (activeMonster == null || !anySwitchable) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Không có quái thú dự bị nào còn đủ sức chiến đấu!", showCommandMenuRef[0]);
                return;
            }
            mode[0] = forced ? UiMode.FORCED_SWITCH_MENU : UiMode.PARTY_MENU;
            VBox listBox = new VBox(6);
            listBox.setPadding(new Insets(8, 12, 8, 12));
            Button firstFocus = null;
            for (GameSessionUseCase.PartyMemberOption member : party) {
                String statusTag = member.fainted() ? " [NGẤT]"
                        : (member.active() ? " [ĐANG ĐẤU]"
                        : (member.statusEffect() != StatusEffect.NONE ? " [" + member.statusEffect().name() + "]" : ""));
                String label = member.name() + " Lv." + member.level()
                        + " (" + member.hp() + "/" + member.maxHp() + ")" + statusTag;
                Button switchBtn = UiComponents.createButton(label, "btn-secondary", () -> {
                    mode[0] = UiMode.ANIMATING;
                    rightPanelHost.getChildren().setAll(cmdPanel);
                    resolveLiveTurnRef.get().accept(BattleAction.createSwitchAction(
                            activeMonster.getId(), member.monsterId()));
                });
                switchBtn.setMaxWidth(Double.MAX_VALUE);
                switchBtn.setDisable(!member.switchable());
                if (firstFocus == null && member.switchable()) {
                    firstFocus = switchBtn;
                }
                listBox.getChildren().add(switchBtn);
            }
            if (!forced) {
                Button backBtn = UiComponents.createButton("QUAY LẠI [ESC]", "btn-utility", showCommandMenuRef[0]);
                backBtn.setMaxWidth(Double.MAX_VALUE);
                listBox.getChildren().add(backBtn);
            }

            ScrollPane scroll = new ScrollPane(listBox);
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("transparent-scroll");
            StackPane partyPanel = IconFactory.createNineSlicePanel("/media/image/ui/panel_dialog.png", scroll, 8, 2);
            rightPanelHost.getChildren().setAll(partyPanel);
            say.accept(forced
                    ? "Hãy chọn quái thú thay thế để tiếp tục chiến đấu!"
                    : "Chọn quái thú trong đội hình!  ([ESC] để quay lại)", null);
            controlsText.setText(forced
                    ? "Tab Chọn quái  ·  Enter Đổi ra trận"
                    : "Tab Chọn quái  ·  Enter Đổi  ·  Esc Quay lại");
            Button focusTarget = firstFocus;
            if (focusTarget != null) {
                Platform.runLater(focusTarget::requestFocus);
            }
        });

        /* ---------- Live Battle Bridge: the session engine owns turn outcomes ---------- */
        resolveLiveTurnRef.set(action -> {
            Battle activeBattle = liveSession.getActiveBattle();
            if (activeBattle == null) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Trận đấu đã kết thúc.", () -> {
                    mode[0] = UiMode.BATTLE_OVER;
                    onReturnToOverworld.run();
                });
                return;
            }

            Monster playerMonster = activeBattle.getPlayerActiveMonster();
            Monster enemyMonster = activeBattle.getEnemyActiveMonster();
            if (playerMonster == null || enemyMonster == null) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Không thể xác định quái thú trong trận.", showCommandMenuRef[0]);
                return;
            }
            int playerMaxHpBefore = playerMonster.getMaxHp();

            GameSessionUseCase.TurnOutcome outcome;
            try {
                outcome = liveSession.executeBattleTurn(action);
            } catch (RuntimeException ex) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Hành động không hợp lệ: " + ex.getMessage(), showCommandMenuRef[0]);
                return;
            }

            BattleResult result = outcome.battleResult();
            if (result.getOutcome() == BattleOutcome.PLAYER_LOSE) {
                // GameSessionUseCase restores the team immediately after a defeat;
                // keep the final fainted frame for the animation before returning.
                player.maxHp = playerMaxHpBefore;
                player.hp = 0;
                syncCombatantVm(enemy, enemyMonster, liveSession);
            } else {
                Battle current = liveSession.getActiveBattle() != null
                        ? liveSession.getActiveBattle() : activeBattle;
                Monster currentPlayer = current.getPlayerActiveMonster() != null
                        ? current.getPlayerActiveMonster() : playerMonster;
                Monster currentEnemy = current.getEnemyActiveMonster() != null
                        ? current.getEnemyActiveMonster() : enemyMonster;
                syncCombatantVm(player, currentPlayer, liveSession);
                syncCombatantVm(enemy, currentEnemy, liveSession);
            }

            String summary = describeEvents(result);
            if (summary.isBlank()) {
                summary = player.name + " đã thực hiện hành động.";
            }
            String turnSummary = summary;

            boolean playerAttacked = result.getEvents().stream()
                    .anyMatch(ev -> BattleEvent.TYPE_SKILL_USED.equals(ev.getEventType())
                            && playerMonster.getId().equals(ev.getSourceMonsterId()));
            boolean enemyAttacked = result.getEvents().stream()
                    .anyMatch(ev -> BattleEvent.TYPE_SKILL_USED.equals(ev.getEventType())
                            && enemyMonster.getId().equals(ev.getSourceMonsterId()));

            Runnable finishTurnVisuals = () -> {
                refreshLiveCombatantViews(playerView, enemyView, playerNameLbl,
                        playerLvLbl, playerStatusLbl, enemyNameLbl, enemyLvLbl, enemyStatusLbl,
                        playerHpNum, enemyHpNum, player, enemy);
                rebuildMoveCards.run();
                syncMoveCursors.run();
                syncLegalCommandStatesRef[0].run();

                Timeline expTl = new Timeline(new KeyFrame(
                        Duration.millis(320),
                        new KeyValue(playerExpBar.progressProperty(), player.expRatio)));
                expTl.play();

                if (result.isFinished()) {
                    String closing = liveOutcomeText(outcome);
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept(turnSummary + " " + closing, () -> promptAscensionsThenExit(
                            navigator, liveSession, outcome.ascensionEligibleMonsters(), mode, onReturnToOverworld));
                    return;
                }

                if (liveSession.isForcedSwitchPending()) {
                    String faintedName = liveSession.getActiveBattle() != null
                            && liveSession.getActiveBattle().getPlayerActiveMonster() != null
                            ? liveSession.getActiveBattle().getPlayerActiveMonster().getNickname()
                            : player.name;
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept(turnSummary + " " + faintedName + " đã kiệt sức!", () -> showPartyMenuRef.get().accept(true));
                    return;
                }

                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept(turnSummary, showCommandMenuRef[0]);
            };

            Runnable playEnemyPhase = () -> {
                if (enemyAttacked) {
                    playAttackSequence(enemyView, playerView, -24.0, navigator.isReducedMotion(), () ->
                            animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                                    navigator.isReducedMotion(), finishTurnVisuals));
                } else {
                    animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                            navigator.isReducedMotion(), finishTurnVisuals);
                }
            };

            if (playerAttacked) {
                playAttackSequence(playerView, enemyView, 24.0, navigator.isReducedMotion(), () ->
                        animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp,
                                navigator.isReducedMotion(), playEnemyPhase));
            } else {
                animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp,
                        navigator.isReducedMotion(), playEnemyPhase);
            }
        });

        /* ---------- Execute Player Move -> Animations -> Enemy Counter Turn ---------- */
        executePlayerMoveRef[0] = idx -> {
            if (mode[0] != UiMode.MOVE_MENU) {
                return;
            }
            if (live) {
                Battle battle = liveSession.getActiveBattle();
                Monster active = battle != null ? battle.getPlayerActiveMonster() : null;
                if (active == null || idx < 0 || idx >= active.getSkills().size()) {
                    return;
                }
                Skill skill = active.getSkills().get(idx);
                if (!skill.isUsable()) {
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept("Chiêu " + skill.getName() + " còn hồi chiêu " + skill.getCooldown() + " lượt!", showMoveMenuRef[0]);
                    return;
                }
                mode[0] = UiMode.ANIMATING;
                rightPanelHost.getChildren().setAll(cmdPanel);
                resolveLiveTurnRef.get().accept(BattleAction.createSkillAction(
                        active.getId(), battle.getEnemyActiveMonster().getId(), skill.getId()));
                return;
            }
            MoveSpec move = player.moves.get(idx);
            if (player.currentCooldown[idx] > 0) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Chiêu " + move.name() + " còn hồi chiêu " + player.currentCooldown[idx] + " lượt!", showMoveMenuRef[0]);
                return;
            }
            player.currentCooldown[idx] = move.initialCooldown();
            syncMoveCursors.run();
            mode[0] = UiMode.ANIMATING;
            rightPanelHost.getChildren().setAll(cmdPanel);

            double mult = typeMultiplier(move.element(), enemy.element);
            int baseDmg = Math.max(6, (int) Math.round((move.power() * 0.28 + 4) * mult));
            int dmg = Math.max(4, baseDmg + RNG.nextInt(4) - 1);
            enemy.hp = Math.max(0, enemy.hp - dmg);

            String effText = mult > 1.2 ? " Rất hiệu quả!" : (mult < 0.8 ? " Không hiệu quả lắm..." : "");
            say.accept(player.name + " dùng " + move.name() + "!" + effText, null);

            playAttackSequence(playerView, enemyView, +28.0, navigator.isReducedMotion(), () ->
                    animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp, navigator.isReducedMotion(), () -> {
                        if (enemy.hp <= 0) {
                            // Enemy fainted -> Victory + EXP gain!
                            enemyView.setOpacity(0.2);
                            double newExp = Math.min(1.0, player.expRatio + 0.35);
                            player.expRatio = newExp;
                            Timeline expTl = new Timeline(new KeyFrame(Duration.millis(420),
                                    new KeyValue(playerExpBar.progressProperty(), newExp)));
                            expTl.play();
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept(enemy.name + " hoang dã đã gục ngã! " + player.name
                                    + " nhận được +42 EXP và chiến thắng!", () -> {
                                mode[0] = UiMode.BATTLE_OVER;
                                onReturnToOverworld.run();
                            });
                        } else {
                            PauseTransition pause = new PauseTransition(Duration.millis(320));
                            pause.setOnFinished(ev -> executeEnemyCounterTurn(
                                    navigator, player, enemy, playerView, enemyView, playerHpBar, playerHpNum,
                                    mode, say, showCommandMenuRef[0], onReturnToOverworld
                            ));
                            pause.play();
                        }
                    })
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
            if (mode[0] == UiMode.BAG_MENU || mode[0] == UiMode.PARTY_MENU) {
                if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
                    showCommandMenuRef[0].run();
                    e.consume();
                }
                return;
            }
            if (mode[0] == UiMode.MOVE_MENU) {
                int moveCount = player.moves.size();
                if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
                    showCommandMenuRef[0].run();
                    e.consume();
                } else if (moveCount > 0 && (code == KeyCode.RIGHT || code == KeyCode.D)) {
                    int candidate = (moveIndex[0] % 2 == 0) ? moveIndex[0] + 1 : moveIndex[0] - 1;
                    if (candidate >= 0 && candidate < moveCount) {
                        moveIndex[0] = candidate;
                        syncMoveCursors.run();
                    }
                    e.consume();
                } else if (moveCount > 0 && (code == KeyCode.LEFT || code == KeyCode.A)) {
                    int candidate = (moveIndex[0] % 2 == 1) ? moveIndex[0] - 1 : moveIndex[0] + 1;
                    if (candidate >= 0 && candidate < moveCount) {
                        moveIndex[0] = candidate;
                        syncMoveCursors.run();
                    }
                    e.consume();
                } else if (moveCount > 0 && (code == KeyCode.DOWN || code == KeyCode.S || code == KeyCode.UP || code == KeyCode.W)) {
                    int candidate = (moveIndex[0] + 2) % 4;
                    if (candidate < moveCount) {
                        moveIndex[0] = candidate;
                        syncMoveCursors.run();
                    }
                    e.consume();
                } else if (moveCount > 0 && (code == KeyCode.E || code == KeyCode.SPACE || code == KeyCode.ENTER)) {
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

        StackPane controlsBar = IconFactory.createControlsBar(controlsText);

        VBox shell = new VBox(arenaPane, bottomDock, controlsBar);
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

    private static void executeEnemyCounterTurn(
            SceneNavigator navigator,
            CombatantVm player,
            CombatantVm enemy,
            ImageView playerView,
            ImageView enemyView,
            ProgressBar playerHpBar,
            Label playerHpNum,
            UiMode[] mode,
            java.util.function.BiConsumer<String, Runnable> say,
            Runnable returnToMenu,
            Runnable onReturnToOverworld
    ) {
        mode[0] = UiMode.ANIMATING;
        MoveSpec enemyMove = enemy.moves.get(RNG.nextInt(enemy.moves.size()));
        double mult = typeMultiplier(enemyMove.element(), player.element);
        int dmg = Math.max(4, (int) Math.round((enemyMove.power() * 0.22 + 3) * mult));
        player.hp = Math.max(0, player.hp - dmg);

        String effText = mult > 1.2 ? " Rất hiệu quả!" : (mult < 0.8 ? " Không hiệu quả lắm..." : "");
        say.accept(enemy.name + " hoang dã dùng " + enemyMove.name() + "!" + effText, null);

        playAttackSequence(enemyView, playerView, -28.0, navigator.isReducedMotion(), () ->
                animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp, navigator.isReducedMotion(), () -> {
                    reduceCooldowns(player);
                    if (player.hp <= 0) {
                        playerView.setOpacity(0.2);
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept(player.name + " đã kiệt sức! Bạn lập tức trở về Làng Thung Lũng để hồi phục...", () -> {
                            mode[0] = UiMode.BATTLE_OVER;
                            onReturnToOverworld.run();
                        });
                    } else {
                        PauseTransition pt = new PauseTransition(Duration.millis(220));
                        pt.setOnFinished(ev -> returnToMenu.run());
                        pt.play();
                    }
                })
        );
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
       Live Battle Adapters: map domain Monster/Battle state into UI view-models
       ====================================================================== */
    private static CombatantVm buildCombatantVm(Monster monster) {
        CombatantVm vm = new CombatantVm(
                speciesKeyForMonster(monster),
                monster.getNickname().toUpperCase(),
                elementLabelFor(monster.getTypes()),
                pillClassFor(monster.getTypes()),
                monster.getLevel(),
                monster.getMaxHp(),
                0.0,
                buildMoveSpecs(monster)
        );
        vm.hp = monster.getCurrentHp();
        vm.currentCooldown = readCooldowns(monster);
        vm.statusLabel = statusLabelFor(monster.getStatusEffect());
        return vm;
    }

    private static void syncCombatantVm(CombatantVm vm, Monster monster, GameSessionUseCase session) {
        vm.speciesKey = speciesKeyForMonster(monster);
        vm.name = monster.getNickname().toUpperCase();
        vm.element = elementLabelFor(monster.getTypes());
        vm.pillClass = pillClassFor(monster.getTypes());
        vm.level = monster.getLevel();
        vm.maxHp = monster.getMaxHp();
        vm.hp = monster.getCurrentHp();
        vm.statusLabel = statusLabelFor(monster.getStatusEffect());
        vm.moves = buildMoveSpecs(monster);
        vm.currentCooldown = readCooldowns(monster);
        int required = session.getExpToNextLevel(monster);
        vm.expRatio = required > 0 ? Math.min(1.0, (double) monster.getExperience() / required) : 1.0;
    }

    private static List<MoveSpec> buildMoveSpecs(Monster monster) {
        List<MoveSpec> specs = new java.util.ArrayList<>();
        for (Skill skill : monster.getSkills()) {
            specs.add(new MoveSpec(
                    skill.getName(),
                    elementLabelFor(skill.getType()),
                    pillClassFor(skill.getType()),
                    skill.getPower(),
                    skill.getCooldown(),
                    skill.getInitialCooldown()
            ));
        }
        return specs;
    }

    private static int[] readCooldowns(Monster monster) {
        List<Skill> skills = monster.getSkills();
        int[] cooldowns = new int[skills.size()];
        for (int i = 0; i < skills.size(); i++) {
            cooldowns[i] = skills.get(i).getCooldown();
        }
        return cooldowns;
    }

    private static void reduceCooldowns(CombatantVm combatant) {
        for (int i = 0; i < combatant.currentCooldown.length; i++) {
            combatant.currentCooldown[i] = Math.max(0, combatant.currentCooldown[i] - 1);
        }
    }

    private static void refreshLiveCombatantViews(
            ImageView playerView,
            ImageView enemyView,
            Label playerNameLbl,
            Label playerLvLbl,
            Label playerStatusLbl,
            Label enemyNameLbl,
            Label enemyLvLbl,
            Label enemyStatusLbl,
            Label playerHpNum,
            Label enemyHpNum,
            CombatantVm player,
            CombatantVm enemy
    ) {
        playerView.setImage(IconFactory.load("/media/image/monsters/" + player.speciesKey + "/back.png"));
        enemyView.setImage(IconFactory.load("/media/image/monsters/" + enemy.speciesKey + "/front.png"));
        playerView.setSmooth(false);
        enemyView.setSmooth(false);
        playerView.setOpacity(player.hp > 0 ? 1.0 : 0.2);
        enemyView.setOpacity(enemy.hp > 0 ? 1.0 : 0.2);
        playerNameLbl.setText(player.name);
        playerLvLbl.setText("Lv." + player.level);
        playerStatusLbl.setText(player.statusLabel);
        playerStatusLbl.setVisible(!player.statusLabel.isBlank());
        playerStatusLbl.setManaged(!player.statusLabel.isBlank());
        enemyNameLbl.setText(enemy.name);
        enemyLvLbl.setText("Lv." + enemy.level);
        enemyStatusLbl.setText(enemy.statusLabel);
        enemyStatusLbl.setVisible(!enemy.statusLabel.isBlank());
        enemyStatusLbl.setManaged(!enemy.statusLabel.isBlank());
        playerHpNum.setText(player.hp + " / " + player.maxHp);
        enemyHpNum.setText(enemy.hp + " / " + enemy.maxHp);
    }


    private static String statusLabelFor(StatusEffect status) {
        if (status == null || status == StatusEffect.NONE) {
            return "";
        }
        return switch (status) {
            case BURN -> "BỎNG";
            case POISON -> "ĐỘC";
            case PARALYSIS -> "TÊ";
            case STUN -> "CHOÁNG";
            case SLEEP -> "NGỦ";
            case FREEZE -> "BĂNG";
            case SILENCE -> "CÂM LẶNG";
            case REGENERATION -> "HỒI PHỤC";
            case PROTECTION -> "BẢO HỘ";
            case IMMUNITY -> "MIỄN DỊCH";
            case EVASION -> "NÉ TRÁNH";
            case NONE -> "";
        };
    }

    private static void promptAscensionsThenExit(
            SceneNavigator navigator,
            GameSessionUseCase session,
            List<Monster> ascensionEligible,
            UiMode[] mode,
            Runnable onReturnToOverworld
    ) {
        if (ascensionEligible == null || ascensionEligible.isEmpty()) {
            mode[0] = UiMode.BATTLE_OVER;
            onReturnToOverworld.run();
            return;
        }
        promptAscensionAt(navigator, session, ascensionEligible, 0, mode, onReturnToOverworld);
    }

    private static void promptAscensionAt(
            SceneNavigator navigator,
            GameSessionUseCase session,
            List<Monster> ascensionEligible,
            int index,
            UiMode[] mode,
            Runnable onReturnToOverworld
    ) {
        if (index >= ascensionEligible.size()) {
            mode[0] = UiMode.BATTLE_OVER;
            onReturnToOverworld.run();
            return;
        }
        Monster monster = ascensionEligible.get(index);
        Label body = new Label(monster.getNickname() + " đã đạt đủ điều kiện đột phá!\n"
                + "Bạn có muốn cho " + monster.getNickname() + " đột phá ngay bây giờ không?");
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        Button ascendBtn = UiComponents.createButton("ĐỘT PHÁ", "btn-primary", () -> {
            navigator.closeModal();
            session.ascendMonster(monster.getId());
            session.saveCurrentGame();
            promptAscensionAt(navigator, session, ascensionEligible, index + 1, mode, onReturnToOverworld);
        });
        Button cancelBtn = UiComponents.createButton("ĐỂ SAU [ESC]", "btn-secondary", () -> {
            navigator.closeModal();
            promptAscensionAt(navigator, session, ascensionEligible, index + 1, mode, onReturnToOverworld);
        });
        VBox dialog = UiComponents.createDialog("CẤP ĐỘT PHÁ QUÁI THÚ", "ASC", body, ascendBtn, cancelBtn);
        navigator.showModal(dialog, ascendBtn);
    }

    private static String describeEvents(BattleResult result) {
        StringBuilder text = new StringBuilder();
        for (BattleEvent event : result.getEvents()) {
            String description = event.getDescription();
            if (description != null && !description.isBlank()) {
                if (!text.isEmpty()) {
                    text.append(' ');
                }
                text.append(description);
            }
        }
        return text.toString();
    }

    private static String liveOutcomeText(GameSessionUseCase.TurnOutcome outcome) {
        String text = switch (outcome.battleResult().getOutcome()) {
            case PLAYER_WIN -> outcome.captured()
                    ? "Bạn đã thu phục được quái thú!" : "Bạn đã giành chiến thắng!";
            case CAPTURED -> "Bạn đã thu phục được quái thú!";
            case PLAYER_LOSE -> "Đội hình đã kiệt sức. Bạn được đưa về Trại Khởi Đầu.";
            case ESCAPED -> "Bạn đã rút lui an toàn.";
            case DRAW -> "Trận đấu kết thúc hòa.";
            default -> "";
        };
        if (outcome.rewardResult() != null) {
            if (outcome.rewardResult().getExperienceCandiesAwarded() > 0) {
                text += " +" + outcome.rewardResult().getExperienceCandiesAwarded() + " EXP Candy.";
            }
            if (outcome.rewardResult().getMoneyAwarded() > 0) {
                text += " +" + outcome.rewardResult().getMoneyAwarded() + " Gold.";
            }
            for (Type type : Type.values()) {
                Integer quantity = outcome.rewardResult().getTypeStonesAwarded().get(type);
                if (quantity != null && quantity > 0) {
                    text += " +" + quantity + " " + type.name() + " Stone.";
                }
            }
        }
        if (outcome.progressionOutcome() != null && outcome.progressionOutcome().message() != null) {
            text += " " + outcome.progressionOutcome().message();
        }
        return text;
    }

    public static String speciesKeyForMonster(Monster monster) {
        String key = monster.getSpecies().getId().toLowerCase();
        if (key.startsWith("sp_")) {
            key = key.substring(3);
        }
        // Species with their own art folder (all newer species) use it directly.
        if (BattleScreen.class.getResource("/media/image/monsters/" + key + "/front.png") != null
                && BattleScreen.class.getResource("/media/image/monsters/" + key + "/back.png") != null) {
            return key;
        }
        return switch (key) {
            case "aquafin", "crowkin", "gloomlet", "leafelin", "lunarach", "noctraven",
                 "nyxkit", "pyrodillo", "spindusk", "umbralynx", "wraithlux" -> key;
            case "tidalon" -> "aquafin";
            case "ignisaur" -> "pyrodillo";
            case "thornex" -> "leafelin";
            default -> speciesKeyFromName(monster.getSpecies().getName());
        };
    }

    private static String speciesKeyFromName(String name) {
        String normalized = name == null ? "" : name.toLowerCase();
        if (normalized.contains("aqua") || normalized.contains("tidal")) {
            return "aquafin";
        }
        if (normalized.contains("pyro") || normalized.contains("igni") || normalized.contains("flame")) {
            return "pyrodillo";
        }
        return "leafelin";
    }

    public static String elementLabelFor(List<Type> types) {
        return elementLabelFor(types == null || types.isEmpty() ? null : types.getFirst());
    }

    private static String elementLabelFor(Type type) {
        if (type == null) {
            return "THƯỜNG";
        }
        return switch (type) {
            case NORMAL -> "HỆ THƯỜNG";
            case FIRE -> "HỆ LỬA";
            case WATER -> "HỆ NƯỚC";
            case GRASS -> "HỆ CỎ";
            case ELECTRIC -> "HỆ ĐIỆN";
            case EARTH -> "HỆ ĐẤT";
            case AIR -> "HỆ GIÓ";
            case LIGHT -> "HỆ ÁNH SÁNG";
            case DARK -> "HỆ BÓNG TỐI";
        };
    }

    private static String pillClassFor(List<Type> types) {
        return pillClassFor(types == null || types.isEmpty() ? null : types.getFirst());
    }

    private static String pillClassFor(Type type) {
        if (type == null) {
            return "pill-neutral";
        }
        return switch (type) {
            case FIRE -> "pill-fire";
            case WATER -> "pill-water";
            case GRASS -> "pill-leaf";
            default -> "pill-neutral";
        };
    }

    /* ======================================================================
       UI Demo Combatants & Elemental Multipliers (Cleanly Swappable by Team)
       ====================================================================== */
    private static CombatantVm buildStarterVm(String name, String element, int level) {
        String key = resolveSpeciesKey(name, element);
        return switch (key) {
            case "aquafin" -> new CombatantVm(
                    "aquafin", "AQUAFIN", "HỆ NƯỚC", "pill-water", level, 50, 0.28,
                    List.of(
                            new MoveSpec("Tia Nước", "HỆ NƯỚC", "pill-water", 40, 2),
                            new MoveSpec("Sóng Xoáy", "HỆ NƯỚC", "pill-water", 55, 2),
                            new MoveSpec("Vây Bạc", "THƯỜNG", "pill-neutral", 45, 2),
                            new MoveSpec("Bọt Biển", "HỆ NƯỚC", "pill-water", 35, 2)
                    )
            );
            case "pyrodillo" -> new CombatantVm(
                    "pyrodillo", "PYRODILLO", "HỆ LỬA", "pill-fire", level, 48, 0.28,
                    List.of(
                            new MoveSpec("Tia Lửa", "HỆ LỬA", "pill-fire", 40, 2),
                            new MoveSpec("Lăn Giáp Nhiệt", "HỆ LỬA", "pill-fire", 60, 2),
                            new MoveSpec("Vuốt Sắt", "THƯỜNG", "pill-neutral", 45, 2),
                            new MoveSpec("Húc Mạnh", "THƯỜNG", "pill-neutral", 50, 2)
                    )
            );
            default -> new CombatantVm(
                    "leafelin", "LEAFELIN", "HỆ CỎ", "pill-leaf", level, 52, 0.28,
                    List.of(
                            new MoveSpec("Lá Sắc", "HỆ CỎ", "pill-leaf", 45, 2),
                            new MoveSpec("Quất Dây Leo", "HỆ CỎ", "pill-leaf", 55, 2),
                            new MoveSpec("Cào Nhanh", "THƯỜNG", "pill-neutral", 40, 2),
                            new MoveSpec("Hấp Thụ", "HỆ CỎ", "pill-leaf", 35, 2)
                    )
            );
        };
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

    private static double typeMultiplier(String moveElem, String targetElem) {
        if ("HỆ LỬA".equals(moveElem) && "HỆ CỎ".equals(targetElem)) return 1.5;
        if ("HỆ NƯỚC".equals(moveElem) && "HỆ LỬA".equals(targetElem)) return 1.5;
        if ("HỆ CỎ".equals(moveElem) && "HỆ NƯỚC".equals(targetElem)) return 1.5;
        if ("HỆ CỎ".equals(moveElem) && "HỆ LỬA".equals(targetElem)) return 0.65;
        if ("HỆ LỬA".equals(moveElem) && "HỆ NƯỚC".equals(targetElem)) return 0.65;
        if ("HỆ NƯỚC".equals(moveElem) && "HỆ CỎ".equals(targetElem)) return 0.65;
        return 1.0;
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
        if ("HỆ ĐIỆN".equals(element)) return "ĐIỆN";
        if ("HỆ ĐẤT".equals(element)) return "ĐẤT";
        if ("HỆ GIÓ".equals(element)) return "GIÓ";
        if ("HỆ ÁNH SÁNG".equals(element)) return "SÁNG";
        if ("HỆ BÓNG TỐI".equals(element)) return "TỐI";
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
