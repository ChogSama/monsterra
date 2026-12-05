package com.monsterra.ui.screen;

import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.UiComponents;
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
 * - Clean UI/UX architecture ready to bind to BattleEngine via BattleCallbacks
 */
public final class BattleScreen {

    private static final double CHARS_PER_SEC = 55.0;
    private static final Random RNG = new Random();

    public record MoveSpec(String name, String element, String pillClass, int power, int maxPp) {}

    public static final class CombatantVm {
        public String speciesKey;
        public String name;
        public String element;
        public String pillClass;
        public int level;
        public int maxHp;
        public int hp;
        public double expRatio;
        public List<MoveSpec> moves;
        public int[] currentPp;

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

        // Enemy Stat HUD (Top-Left) â€” Sleek DS metallic stat plate + dark HP capsule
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

        // Player Stat HUD (Bottom-Right of Battle Stage) â€” Sleek DS metallic plate + dark HP capsule + EXP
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
        final boolean live = liveSession != null;
        final java.util.function.Consumer<BattleAction>[] resolveLiveTurnRef =
                new java.util.function.Consumer[1];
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
        String[] cmdLabels = {"CHIáº¾N Äáº¤U", "TÃšI Äá»’", "Äá»˜I HÃŒNH", "CHáº Y"};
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
                    if (live) {
                        Battle battle = liveSession.getActiveBattle();
                        Monster active = battle != null ? battle.getPlayerActiveMonster() : null;
                        String itemId = active != null ? chooseLiveItem(liveSession, active) : null;
                        if (active == null || itemId == null) {
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept("TÃºi Ä‘á»“ khÃ´ng cÃ²n váº­t pháº©m phÃ¹ há»£p Ä‘á»ƒ dÃ¹ng trong tráº­n!", showCommandMenuRef[0]);
                        } else {
                            mode[0] = UiMode.ANIMATING;
                            resolveLiveTurnRef[0].accept(BattleAction.createItemAction(
                                    active.getId(), active.getId(), itemId));
                        }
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
                            say.accept(trainerName + " dÃ¹ng BÃ¬nh Há»“i Phá»¥c! " + player.name + " há»“i " + healAmt
                                    + " HP (cÃ²n " + potionsLeft[0] + " bÃ¬nh).", () -> executeEnemyCounterTurn(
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
                            say.accept(trainerName + " nÃ©m BÃ³ng MONSTERRA! ChÃºc má»«ng, báº¡n Ä‘Ã£ thu phá»¥c Ä‘Æ°á»£c "
                                    + enemy.name + "!", () -> {
                                mode[0] = UiMode.BATTLE_OVER;
                                onReturnToOverworld.run();
                            });
                        } else {
                            say.accept(trainerName + " nÃ©m BÃ³ng MONSTERRA nhÆ°ng " + enemy.name
                                    + " Ä‘Ã£ thoÃ¡t ra! (HÃ£y lÃ m yáº¿u nÃ³ thÃªm â€” cÃ²n " + orbsLeft[0] + " bÃ³ng).", () ->
                                    executeEnemyCounterTurn(
                                            navigator, player, enemy, playerView, enemyView, playerHpBar, playerHpNum,
                                            mode, say, showCommandMenuRef[0], onReturnToOverworld
                                    ));
                        }
                    } else {
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept("TÃºi Ä‘á»“ hiá»‡n khÃ´ng cÃ²n váº­t pháº©m dÃ¹ng trong tráº­n!", showCommandMenuRef[0]);
                    }
                }
                case 2 -> {
                    if (live) {
                        Battle battle = liveSession.getActiveBattle();
                        Monster active = battle != null ? battle.getPlayerActiveMonster() : null;
                        Monster next = active == null ? null
                                : liveSession.getCurrentGameState().getTrainer().getTeam().getMembers().stream()
                                        .filter(Monster::canFight)
                                        .filter(m -> !m.getId().equals(active.getId()))
                                        .findFirst()
                                        .orElse(null);
                        if (active == null || next == null) {
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept("KhÃ´ng cÃ³ quÃ¡i thÃº dá»± bá»‹ nÃ o cÃ²n Ä‘á»§ sá»©c chiáº¿n Ä‘áº¥u!", showCommandMenuRef[0]);
                        } else {
                            mode[0] = UiMode.ANIMATING;
                            resolveLiveTurnRef[0].accept(BattleAction.createSwitchAction(
                                    active.getId(), next.getId()));
                        }
                        return;
                    }
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept("Äá»™i hÃ¬nh hiá»‡n táº¡i: " + player.name + " (Lv." + player.level + ", "
                            + player.hp + "/" + player.maxHp + " HP). ChÆ°a cÃ³ quÃ¡i thÃº dá»± bá»‹ Ä‘á»ƒ Ä‘á»•i!", showCommandMenuRef[0]);
                }
                case 3 -> {
                    if (live) {
                        Battle battle = liveSession.getActiveBattle();
                        Monster active = battle != null ? battle.getPlayerActiveMonster() : null;
                        if (active == null) {
                            mode[0] = UiMode.MESSAGE_WAIT;
                            say.accept("KhÃ´ng thá»ƒ rÃºt lui lÃºc nÃ y!", showCommandMenuRef[0]);
                        } else {
                            mode[0] = UiMode.ANIMATING;
                            resolveLiveTurnRef[0].accept(BattleAction.createRunAction(active.getId()));
                        }
                        return;
                    }
                    mode[0] = UiMode.MESSAGE_WAIT;
                    say.accept(trainerName + " vÃ  " + player.name + " Ä‘Ã£ rÃºt lui an toÃ n khá»i tráº­n Ä‘áº¥u!", () -> {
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

        Runnable rebuildMoveCards = () -> {
            moveGrid.getChildren().clear();
            for (int i = 0; i < 4; i++) {
                moveSelectOverlays[i] = null;
                movePpLabels[i] = null;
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
            if (!player.moves.isEmpty()) {
                moveIndex[0] = Math.min(moveIndex[0], player.moves.size() - 1);
            }
        };
        rebuildMoveCards.run();

        StackPane movePanel = new StackPane(moveGrid);

        showCommandMenuRef[0] = () -> {
            mode[0] = UiMode.COMMAND_MENU;
            syncCmdCursors.run();
            rightPanelHost.getChildren().setAll(cmdPanel);
            say.accept(player.name + " sáº½ lÃ m gÃ¬ tiáº¿p theo?", null);
            Platform.runLater(root::requestFocus);
        };

        showMoveMenuRef[0] = () -> {
            mode[0] = UiMode.MOVE_MENU;
            syncMoveCursors.run();
            rightPanelHost.getChildren().setAll(movePanel);
            say.accept("Chá»n chiÃªu thá»©c cho " + player.name + "!  ([ESC] Ä‘á»ƒ quay láº¡i)", null);
            Platform.runLater(root::requestFocus);
        };

        /* ---------- Live Battle Bridge: the session engine owns turn outcomes ---------- */
        resolveLiveTurnRef[0] = action -> {
            Battle activeBattle = liveSession.getActiveBattle();
            if (activeBattle == null) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("Tráº­n Ä‘áº¥u Ä‘Ã£ káº¿t thÃºc.", () -> {
                    mode[0] = UiMode.BATTLE_OVER;
                    onReturnToOverworld.run();
                });
                return;
            }

            Monster playerMonster = activeBattle.getPlayerActiveMonster();
            Monster enemyMonster = activeBattle.getEnemyActiveMonster();
            if (playerMonster == null || enemyMonster == null) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("KhÃ´ng thá»ƒ xÃ¡c Ä‘á»‹nh quÃ¡i thÃº trong tráº­n.", showCommandMenuRef[0]);
                return;
            }
            int playerMaxHpBefore = playerMonster.getMaxHp();

            GameSessionUseCase.TurnOutcome outcome;
            try {
                outcome = liveSession.executeBattleTurn(action);
            } catch (RuntimeException ex) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("HÃ nh Ä‘á»™ng khÃ´ng há»£p lá»‡: " + ex.getMessage(), showCommandMenuRef[0]);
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
                summary = player.name + " Ä‘Ã£ thá»±c hiá»‡n hÃ nh Ä‘á»™ng.";
            }
            String turnSummary = summary;

            playAttackSequence(playerView, enemyView, 24.0, navigator.isReducedMotion(), () ->
                    animateHpBar(enemyHpBar, enemyHpNum, enemy.hp, enemy.maxHp, navigator.isReducedMotion(), () ->
                            playAttackSequence(enemyView, playerView, -24.0, navigator.isReducedMotion(), () ->
                                    animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp,
                                            navigator.isReducedMotion(), () -> {
                                                refreshLiveCombatantViews(playerView, enemyView, playerNameLbl,
                                                        playerLvLbl, enemyNameLbl, enemyLvLbl,
                                                        playerHpNum, enemyHpNum, player, enemy);
                                                rebuildMoveCards.run();
                                                syncMoveCursors.run();

                                                Timeline expTl = new Timeline(new KeyFrame(
                                                        Duration.millis(320),
                                                        new KeyValue(playerExpBar.progressProperty(), player.expRatio)));
                                                expTl.play();

                                                if (result.isFinished()) {
                                                    String closing = liveOutcomeText(outcome);
                                                    mode[0] = UiMode.MESSAGE_WAIT;
                                                    say.accept(turnSummary + " " + closing, () -> {
                                                        mode[0] = UiMode.BATTLE_OVER;
                                                        onReturnToOverworld.run();
                                                    });
                                                    return;
                                                }

                                                // The active monster fainted but the team still has fighters:
                                                // the domain engine requires a forced replacement switch.
                                                Battle stillActive = liveSession.getActiveBattle();
                                                Monster fainted = stillActive != null
                                                        ? stillActive.getPlayerActiveMonster() : null;
                                                if (fainted != null && fainted.isFainted()) {
                                                    Monster replacement = liveSession.getCurrentGameState()
                                                            .getTrainer().getTeam().getMembers().stream()
                                                            .filter(Monster::canFight)
                                                            .findFirst()
                                                            .orElse(null);
                                                    if (replacement != null) {
                                                        try {
                                                            liveSession.executeBattleTurn(BattleAction.createSwitchAction(
                                                                    fainted.getId(), replacement.getId()));
                                                        } catch (RuntimeException ignored) {
                                                            // The engine already recovered the session if this fails.
                                                        }
                                                        Battle afterSwitch = liveSession.getActiveBattle();
                                                        if (afterSwitch != null) {
                                                            syncCombatantVm(player, afterSwitch.getPlayerActiveMonster(), liveSession);
                                                            syncCombatantVm(enemy, afterSwitch.getEnemyActiveMonster(), liveSession);
                                                        }
                                                        refreshLiveCombatantViews(playerView, enemyView, playerNameLbl,
                                                                playerLvLbl, enemyNameLbl, enemyLvLbl,
                                                                playerHpNum, enemyHpNum, player, enemy);
                                                        rebuildMoveCards.run();
                                                        syncMoveCursors.run();
                                                        mode[0] = UiMode.MESSAGE_WAIT;
                                                        say.accept(turnSummary + " " + fainted.getNickname()
                                                                        + " Ä‘Ã£ kiá»‡t sá»©c! " + replacement.getNickname()
                                                                        + " tiáº¿p tá»¥c chiáº¿n Ä‘áº¥u!",
                                                                showCommandMenuRef[0]);
                                                        return;
                                                    }
                                                }

                                                mode[0] = UiMode.MESSAGE_WAIT;
                                                say.accept(turnSummary, showCommandMenuRef[0]);
                                            }))
                    )
            );
        };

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
                    say.accept("ChiÃªu " + skill.getName() + " Ä‘Ã£ háº¿t PP! HÃ£y chá»n chiÃªu khÃ¡c.", showMoveMenuRef[0]);
                    return;
                }
                mode[0] = UiMode.ANIMATING;
                rightPanelHost.getChildren().setAll(cmdPanel);
                resolveLiveTurnRef[0].accept(BattleAction.createSkillAction(
                        active.getId(), battle.getEnemyActiveMonster().getId(), skill.getId()));
                return;
            }
            MoveSpec move = player.moves.get(idx);
            if (player.currentPp[idx] <= 0) {
                mode[0] = UiMode.MESSAGE_WAIT;
                say.accept("ChiÃªu " + move.name() + " Ä‘Ã£ háº¿t PP! HÃ£y chá»n chiÃªu khÃ¡c.", showMoveMenuRef[0]);
                return;
            }
            player.currentPp[idx]--;
            syncMoveCursors.run();
            mode[0] = UiMode.ANIMATING;
            rightPanelHost.getChildren().setAll(cmdPanel);

            double mult = typeMultiplier(move.element(), enemy.element);
            int baseDmg = Math.max(6, (int) Math.round((move.power() * 0.28 + 4) * mult));
            int dmg = Math.max(4, baseDmg + RNG.nextInt(4) - 1);
            enemy.hp = Math.max(0, enemy.hp - dmg);

            String effText = mult > 1.2 ? " Ráº¥t hiá»‡u quáº£!" : (mult < 0.8 ? " KhÃ´ng hiá»‡u quáº£ láº¯m..." : "");
            say.accept(player.name + " dÃ¹ng " + move.name() + "!" + effText, null);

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
                            say.accept(enemy.name + " hoang dÃ£ Ä‘Ã£ gá»¥c ngÃ£! " + player.name
                                    + " nháº­n Ä‘Æ°á»£c +42 EXP vÃ  chiáº¿n tháº¯ng!", () -> {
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
                    say.accept("Má»™t " + enemy.name + " hoang dÃ£ (Lv." + enemy.level + ") báº¥t ngá» xuáº¥t hiá»‡n! Tiáº¿n lÃªn, "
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

        String effText = mult > 1.2 ? " Ráº¥t hiá»‡u quáº£!" : (mult < 0.8 ? " KhÃ´ng hiá»‡u quáº£ láº¯m..." : "");
        say.accept(enemy.name + " hoang dÃ£ dÃ¹ng " + enemyMove.name() + "!" + effText, null);

        playAttackSequence(enemyView, playerView, -28.0, navigator.isReducedMotion(), () ->
                animateHpBar(playerHpBar, playerHpNum, player.hp, player.maxHp, navigator.isReducedMotion(), () -> {
                    if (player.hp <= 0) {
                        playerView.setOpacity(0.2);
                        mode[0] = UiMode.MESSAGE_WAIT;
                        say.accept(player.name + " Ä‘Ã£ kiá»‡t sá»©c! Báº¡n láº­p tá»©c rÃºt vá» LÃ ng Thung LÅ©ng Ä‘á»ƒ há»“i phá»¥c...", () -> {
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
        vm.currentPp = readPp(monster);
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
        vm.moves = buildMoveSpecs(monster);
        vm.currentPp = readPp(monster);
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
                    skill.getMaxPp()
            ));
        }
        return specs;
    }

    private static int[] readPp(Monster monster) {
        List<Skill> skills = monster.getSkills();
        int[] pp = new int[skills.size()];
        for (int i = 0; i < skills.size(); i++) {
            pp[i] = skills.get(i).getPp();
        }
        return pp;
    }

    private static void refreshLiveCombatantViews(
            ImageView playerView,
            ImageView enemyView,
            Label playerNameLbl,
            Label playerLvLbl,
            Label enemyNameLbl,
            Label enemyLvLbl,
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
        enemyNameLbl.setText(enemy.name);
        enemyLvLbl.setText("Lv." + enemy.level);
        playerHpNum.setText(player.hp + " / " + player.maxHp);
        enemyHpNum.setText(enemy.hp + " / " + enemy.maxHp);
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
                    ? "Báº¡n Ä‘Ã£ thu phá»¥c Ä‘Æ°á»£c quÃ¡i thÃº!" : "Báº¡n Ä‘Ã£ giÃ nh chiáº¿n tháº¯ng!";
            case PLAYER_LOSE -> "Äá»™i hÃ¬nh Ä‘Ã£ kiá»‡t sá»©c. Báº¡n Ä‘Æ°á»£c Ä‘Æ°a vá» Tráº¡i Khá»Ÿi Äáº§u.";
            case DRAW -> "Báº¡n Ä‘Ã£ rÃºt lui an toÃ n!";
            default -> "";
        };
        if (outcome.rewardResult() != null && outcome.rewardResult().getExperienceAwarded() > 0) {
            text += " +" + outcome.rewardResult().getExperienceAwarded() + " EXP.";
        }
        return text;
    }

    private static String chooseLiveItem(GameSessionUseCase session, Monster active) {
        var inventory = session.getCurrentGameState().getInventory();
        if (active.getCurrentHp() < active.getMaxHp()) {
            for (String id : List.of("hyper_potion", "super_potion", "potion_super", "potion")) {
                if (inventory.getItemCount(id) > 0) {
                    return id;
                }
            }
        }
        Battle battle = session.getActiveBattle();
        if (battle != null && battle.isWild()) {
            for (String id : List.of("master_orb", "great_orb", "capture_orb", "pokeball")) {
                if (inventory.getItemCount(id) > 0) {
                    return id;
                }
            }
        }
        return null;
    }

    private static String speciesKeyForMonster(Monster monster) {
        String key = monster.getSpecies().getId().toLowerCase();
        if (key.startsWith("sp_")) {
            key = key.substring(3);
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

    private static String elementLabelFor(List<Type> types) {
        return elementLabelFor(types == null || types.isEmpty() ? null : types.getFirst());
    }

    private static String elementLabelFor(Type type) {
        if (type == null) {
            return "THÆ¯á»œNG";
        }
        return switch (type) {
            case NORMAL -> "HỆ THƯỜNG";
            case FIRE -> "Há»† Lá»¬A";
            case WATER -> "Há»† NÆ¯á»šC";
            case GRASS -> "Há»† Cá»Ž";
            case ELECTRIC -> "Há»† ÄIá»†N";
            case EARTH -> "Há»† Äáº¤T";
            case AIR -> "Há»† GIÃ“";
            case LIGHT -> "Há»† SÃNG";
            case DARK -> "Há»† BÃ“NG Tá»I";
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
                    "aquafin", "AQUAFIN", "Há»† NÆ¯á»šC", "pill-water", level, 50, 0.28,
                    List.of(
                            new MoveSpec("Tia NÆ°á»›c", "Há»† NÆ¯á»šC", "pill-water", 40, 25),
                            new MoveSpec("SÃ³ng XoÃ¡y", "Há»† NÆ¯á»šC", "pill-water", 55, 15),
                            new MoveSpec("VÃ¢y Báº¡c", "THÆ¯á»œNG", "pill-neutral", 45, 20),
                            new MoveSpec("Bá»t Biá»ƒn", "Há»† NÆ¯á»šC", "pill-water", 35, 30)
                    )
            );
            case "pyrodillo" -> new CombatantVm(
                    "pyrodillo", "PYRODILLO", "Há»† Lá»¬A", "pill-fire", level, 48, 0.28,
                    List.of(
                            new MoveSpec("Tia Lá»­a", "Há»† Lá»¬A", "pill-fire", 40, 25),
                            new MoveSpec("LÄƒn GiÃ¡p Nhiá»‡t", "Há»† Lá»¬A", "pill-fire", 60, 12),
                            new MoveSpec("Vuá»‘t Sáº¯t", "THÆ¯á»œNG", "pill-neutral", 45, 25),
                            new MoveSpec("HÃºc Máº¡nh", "THÆ¯á»œNG", "pill-neutral", 50, 20)
                    )
            );
            default -> new CombatantVm(
                    "leafelin", "LEAFELIN", "Há»† Cá»Ž", "pill-leaf", level, 52, 0.28,
                    List.of(
                            new MoveSpec("LÃ¡ Sáº¯c", "Há»† Cá»Ž", "pill-leaf", 45, 25),
                            new MoveSpec("Quáº¥t DÃ¢y Leo", "Há»† Cá»Ž", "pill-leaf", 55, 15),
                            new MoveSpec("CÃ o Nhanh", "THÆ¯á»œNG", "pill-neutral", 40, 30),
                            new MoveSpec("Háº¥p Thá»¥", "Há»† Cá»Ž", "pill-leaf", 35, 20)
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
            case "aquafin" -> buildStarterVm("AQUAFIN", "Há»† NÆ¯á»šC", wildLevel);
            case "pyrodillo" -> buildStarterVm("PYRODILLO", "Há»† Lá»¬A", wildLevel);
            default -> buildStarterVm("LEAFELIN", "Há»† Cá»Ž", wildLevel);
        };
    }

    private static String resolveSpeciesKey(String name, String element) {
        String n = name == null ? "" : name.toLowerCase();
        String el = element == null ? "" : element.toLowerCase();
        if (n.contains("aqua") || el.contains("nÆ°á»›c")) return "aquafin";
        if (n.contains("pyro") || el.contains("lá»­a")) return "pyrodillo";
        return "leafelin";
    }

    private static double typeMultiplier(String moveElem, String targetElem) {
        if ("Há»† Lá»¬A".equals(moveElem) && "Há»† Cá»Ž".equals(targetElem)) return 1.5;
        if ("Há»† NÆ¯á»šC".equals(moveElem) && "Há»† Lá»¬A".equals(targetElem)) return 1.5;
        if ("Há»† Cá»Ž".equals(moveElem) && "Há»† NÆ¯á»šC".equals(targetElem)) return 1.5;
        if ("Há»† Cá»Ž".equals(moveElem) && "Há»† Lá»¬A".equals(targetElem)) return 0.65;
        if ("Há»† Lá»¬A".equals(moveElem) && "Há»† NÆ¯á»šC".equals(targetElem)) return 0.65;
        if ("Há»† NÆ¯á»šC".equals(moveElem) && "Há»† Cá»Ž".equals(targetElem)) return 0.65;
        return 1.0;
    }

    private static String elementIconPath(String element) {
        if ("Há»† Lá»¬A".equals(element)) return "/media/image/battle/icon_elem_fire.png";
        if ("Há»† NÆ¯á»šC".equals(element)) return "/media/image/battle/icon_elem_water.png";
        if ("Há»† Cá»Ž".equals(element)) return "/media/image/battle/icon_elem_grass.png";
        return "/media/image/battle/icon_elem_normal.png";
    }

    private static String elementMoveFramePath(String element) {
        if ("Há»† Lá»¬A".equals(element)) return "/media/image/battle/battle_move_fire.png";
        if ("Há»† NÆ¯á»šC".equals(element)) return "/media/image/battle/battle_move_water.png";
        if ("Há»† Cá»Ž".equals(element)) return "/media/image/battle/battle_move_grass.png";
        return "/media/image/battle/battle_move_normal.png";
    }

    private static String elementChipClass(String element) {
        if ("Há»† Lá»¬A".equals(element)) return "chip-fire";
        if ("Há»† NÆ¯á»šC".equals(element)) return "chip-water";
        if ("Há»† Cá»Ž".equals(element)) return "chip-grass";
        return "chip-normal";
    }

    private static String shortElementName(String element) {
        if ("Há»† Lá»¬A".equals(element)) return "Lá»¬A";
        if ("Há»† NÆ¯á»šC".equals(element)) return "NÆ¯á»šC";
        if ("Há»† Cá»Ž".equals(element)) return "Cá»Ž";
        if ("Há»† ÄIá»†N".equals(element)) return "ÄIá»†N";
        if ("Há»† Äáº¤T".equals(element)) return "Äáº¤T";
        if ("Há»† GIÃ“".equals(element)) return "GIÃ“";
        if ("Há»† SÃNG".equals(element)) return "SÃNG";
        if ("Há»† BÃ“NG Tá»I".equals(element)) return "Tá»I";
        return "THÆ¯á»œNG";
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
