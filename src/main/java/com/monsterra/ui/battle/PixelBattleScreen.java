package com.monsterra.ui.battle;

import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.SkillSlot;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.board.ChoiceMenu;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.NinePanel;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.board.TextCrawler;
import com.monsterra.ui.board.TypeChip;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.navigation.SceneNavigator;
import com.monsterra.ui.screen.BattleScreen;
import com.monsterra.ui.session.PlayerSession;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The pixel battle screen: enemy on the upper right, the player's monster on the lower left, info
 * plates, a typed message box and the cell menus. It only replays what the real session engine
 * ({@link GameSessionUseCase#executeBattleTurn}) resolves and never decides a rule itself.
 */
public final class PixelBattleScreen {
    private enum Mode { LOCKED, TEXT, COMMAND, MOVES, LIST, WAIT, BAG }

    private static final double ENEMY_X = 208;
    private static final double ENEMY_Y = 8;
    private static final double PLAYER_X = 52;
    private static final double PLAYER_Y = 66;
    /**
     * Native height of the 320x144 battlefield art. The sprite anchors above are measured in this
     * coordinate space, so the backdrop must keep this height instead of stretching to the 200-px
     * logical board; otherwise the pads move down and the monsters appear to float.
     */
    static final double BATTLE_BACKDROP_HEIGHT = 144;
    static final double MIN_BOTTOM_Y = 124;
    static final double BOTTOM_PANEL_HEIGHT = 52;
    private static final double CONTROLS_BAR_HEIGHT = 40;
    private static final double BOTTOM_GAP = 2;
    static final double COMMAND_MENU_TOP_OFFSET = 5;
    static final double COMMAND_MENU_HEIGHT = 48;

    private final SceneNavigator nav;
    private final GameSessionUseCase session;
    private final Runnable onReturn;
    private final Battle battle;
    private final StackPane host = new StackPane();
    private final LogicalBoard board = new LogicalBoard();

    private ImageView enemySprite;
    private ImageView playerSprite;
    private ImageView fxHit;
    private ImageView fxBall;
    private MonsterInfoBox enemyBox;
    private MonsterInfoBox playerBox;
    private TextCrawler text;
    private ChoiceMenu command;
    private ChoiceMenu moves;
    private ChoiceMenu list;
    private NinePanel panelText;
    private NinePanel panelPrompt;
    private NinePanel panelCommand;
    private NinePanel panelMoves;
    private NinePanel panelDetail;
    private Label prompt;
    private Label detail1;
    private Label detail2;
    private Label detailPara;
    private Pane detailBadge;
    private ControlsBarText controlsHint;
    private Pane veil;
    private BattleBagOverlay bagOverlay;

    private Mode mode = Mode.LOCKED;
    private Runnable waitAction;
    private IntConsumer commandHandler = this::onCommand;
    private Runnable listBack;
    private final Map<String, Integer> shownHp = new HashMap<>();

    private PixelBattleScreen(SceneNavigator nav, GameSessionUseCase session, Runnable onReturn) {
        this.nav = nav;
        this.session = session;
        this.onReturn = onReturn;
        this.battle = session.getActiveBattle();
    }

    public static Node create(SceneNavigator nav, GameSessionUseCase session, Runnable onReturn) {
        if (session.getActiveBattle() == null) {
            throw new IllegalStateException("No active battle to render.");
        }
        PixelBattleScreen s = new PixelBattleScreen(nav, session, onReturn);
        s.build();
        s.intro();
        return s.host;
    }

    // ------------------------------------------------------------------------------ build
    private void build() {
        host.getChildren().add(board);
        // outdoors by default; the cave backdrop only where the fight happens in the cavern
        String area = session.getCurrentGameState() == null ? ""
                : String.valueOf(session.getCurrentGameState().getWorldProgress().getCurrentAreaId());
        boolean cave = area.contains("whisper") || area.contains("cave");
        // the trainer outside the valley is an ordinary challenger: same outdoor field as a wild fight
        String bg = cave ? "bg_cave.png" : "bg_meadow.png";
        ImageView backdrop = board.image(Sprites.BATTLE_DIR + bg, 0, 0);
        fitBattleBackdrop(board, backdrop);

        Monster foe = battle.getEnemyActiveMonster();
        Monster mine = battle.getPlayerActiveMonster();
        enemySprite = board.image(art(foe, "front"), ENEMY_X, ENEMY_Y);
        playerSprite = board.image(art(mine, "back"), PLAYER_X, PLAYER_Y);
        fit64(enemySprite);
        fit64(playerSprite);
        fxHit = board.sheet(Sprites.BATTLE_DIR + "fx_hit.png", 32, 32);
        fxHit.setVisible(false);
        fxBall = board.sheet(Sprites.BATTLE_DIR + "fx_ball.png", 16, 16);
        fxBall.setVisible(false);

        for (Monster m : everyone()) {
            shownHp.put(m.getId(), m.getCurrentHp());
        }
        enemyBox = new MonsterInfoBox(board, 6, 8, false);
        enemyBox.bind(foe, foe.getCurrentHp(), 0);
        playerBox = new MonsterInfoBox(board, 212, 73, true);
        playerBox.bind(mine, mine.getCurrentHp(), expFraction(mine));

        panelText = board.panel("/media/image/ui/panel_dialog.png", 0, MIN_BOTTOM_Y, 320, BOTTOM_PANEL_HEIGHT, 8);
        panelPrompt = board.panel("/media/image/ui/panel_dialog.png", 0, MIN_BOTTOM_Y, 176, BOTTOM_PANEL_HEIGHT, 8);
        panelCommand = board.panel("/media/image/ui/panel_dialog.png", 176, MIN_BOTTOM_Y, 144, BOTTOM_PANEL_HEIGHT, 8);
        panelMoves = board.panel("/media/image/ui/panel_dialog.png", 0, MIN_BOTTOM_Y, 208, BOTTOM_PANEL_HEIGHT, 8);
        panelDetail = board.panel("/media/image/ui/panel_dialog.png", 208, MIN_BOTTOM_Y, 112, BOTTOM_PANEL_HEIGHT, 8);
        text = new TextCrawler(board, "pt-dark", 12, MIN_BOTTOM_Y + 9, 296, 40,
                () -> TextCrawler.speedFor(nav.getSettings().getTextSpeed()));
        prompt = board.paragraph("", "pt-dark", 12, MIN_BOTTOM_Y + 9, 156);
        detail1 = board.label("", "pt-dark", 218, MIN_BOTTOM_Y + 22);
        detail2 = board.label("", "pt-dark", 218, MIN_BOTTOM_Y + 36);
        detailPara = board.paragraph("", "pt-dark", 218, MIN_BOTTOM_Y + 8, 94);
        detailBadge = new Pane();
        board.put(detailBadge, 218, MIN_BOTTOM_Y + 6);
        detailBadge.setMouseTransparent(true);

        command = new ChoiceMenu(board, 181, MIN_BOTTOM_Y + COMMAND_MENU_TOP_OFFSET,
                2, 69, COMMAND_MENU_HEIGHT / 2, "pt-dark");
        command.useCells(Sprites.BATTLE_DIR + "cell.png", Sprites.BATTLE_DIR + "cell_sel.png");
        command.setListener(new ChoiceMenu.Listener() {
            @Override
            public void onChoose(int index) {
                commandHandler.accept(index);
            }
        });
        moves = new ChoiceMenu(board, 4, MIN_BOTTOM_Y + 5, 2, 102, 24, "pt-dark");
        moves.useCells(Sprites.BATTLE_DIR + "cell.png", Sprites.BATTLE_DIR + "cell_sel.png");
        moves.setListener(new ChoiceMenu.Listener() {
            @Override
            public void onChoose(int index) {
                useMove(index);
            }

            @Override
            public void onCancel() {
                showCommand();
            }

            @Override
            public void onMove(int index) {
                refreshMoveDetail();
            }
        });
        list = new ChoiceMenu(board, 4, MIN_BOTTOM_Y + 5, 2, 102, 24, "pt-dark");
        list.useCells(Sprites.BATTLE_DIR + "cell.png", Sprites.BATTLE_DIR + "cell_sel.png");

        veil = new Pane();
        veil.getStyleClass().add("board-root");
        veil.prefWidthProperty().bind(board.scale().multiply(LogicalBoard.W));
        veil.prefHeightProperty().bind(board.scale().multiply(LogicalBoard.H));
        veil.setMouseTransparent(true);
        bagOverlay = new BattleBagOverlay(board);
        board.pane().getChildren().add(bagOverlay.node());
        board.pane().getChildren().add(veil);
        controlsHint = PixelUi.controlsBar(board, "Đang chuẩn bị trận đấu...");

        board.scale().addListener((o, oldScale, newScale) -> layoutBottomUi());
        board.heightProperty().addListener((o, oldHeight, newHeight) -> layoutBottomUi());
        layoutBottomUi();

        enemyBox.node().setVisible(false);
        playerBox.node().setVisible(false);
        playerSprite.setVisible(false);
        enemySprite.setVisible(false);
        hideBottomPanels();

        board.setOnKeyPressed(this::onKey);
        board.pane().setOnMouseClicked(this::onClick);
        board.sceneProperty().addListener((o, a, s) -> {
            if (s != null) {
                Platform.runLater(board::requestFocus);
            }
        });
    }

    private List<Monster> everyone() {
        List<Monster> all = new ArrayList<>(battle.getPlayerBattleTeam().getMembers());
        all.addAll(battle.getEnemyBattleTeam().getMembers());
        return all;
    }

    private double expFraction(Monster m) {
        int need = session.getExpToNextLevel(m);
        return need <= 0 ? 1.0 : Math.clamp(m.getExperience() / (double) need, 0.0, 1.0);
    }

    static void fitBattleBackdrop(LogicalBoard board, ImageView backdrop) {
        backdrop.setPreserveRatio(false);
        backdrop.setSmooth(false);
        backdrop.fitWidthProperty().bind(board.scale().multiply(LogicalBoard.W));
        backdrop.fitHeightProperty().bind(board.scale().multiply(BATTLE_BACKDROP_HEIGHT));
    }

    static double bottomPanelYForViewportHeight(double viewportHeight) {
        double effectiveHeight = viewportHeight > 0 ? viewportHeight : LogicalBoard.H * 3;
        double logicalFooterHeight = LogicalBoard.H * CONTROLS_BAR_HEIGHT / effectiveHeight;
        return Math.max(MIN_BOTTOM_Y,
                LogicalBoard.H - BOTTOM_PANEL_HEIGHT - logicalFooterHeight - BOTTOM_GAP);
    }

    private void layoutBottomUi() {
        if (panelText == null) {
            return;
        }
        double viewportHeight = board.getHeight() > 0
                ? board.getHeight()
                : LogicalBoard.H * board.scale().get();
        double y = bottomPanelYForViewportHeight(viewportHeight);
        board.pos(panelText, 0, y);
        board.pos(panelPrompt, 0, y);
        board.pos(panelCommand, 176, y);
        board.pos(panelMoves, 0, y);
        board.pos(panelDetail, 208, y);
        text.setPosition(12, y + 9);
        board.pos(prompt, 12, y + 9);
        board.pos(detail1, 218, y + 22);
        board.pos(detail2, 218, y + 36);
        board.pos(detailPara, 218, y + 8);
        board.pos(detailBadge, 218, y + 6);
        board.pos(command.node(), 181, y + COMMAND_MENU_TOP_OFFSET);
        board.pos(moves.node(), 4, y + COMMAND_MENU_TOP_OFFSET);
        board.pos(list.node(), 4, y + COMMAND_MENU_TOP_OFFSET);
    }

    private double bottomPanelY() {
        double viewportHeight = board.getHeight() > 0
                ? board.getHeight()
                : LogicalBoard.H * board.scale().get();
        return bottomPanelYForViewportHeight(viewportHeight);
    }

    /** Own battle art when it exists (HD first), through the same lookup the old screen used. */
    private static String art(Monster m, String view) {
        String key = BattleScreen.speciesKeyForMonster(m);
        String hd = "/media/image/monsters/" + key + "/" + view + "_hd.png";
        return PixelBattleScreen.class.getResource(hd) != null ? hd : "/media/image/monsters/" + key + "/" + view + ".png";
    }

    /** HD art (96 px) is shown at the 64 logical px the layout was designed for. */
    private void fit64(ImageView v) {
        v.fitWidthProperty().bind(board.scale().multiply(64));
        v.fitHeightProperty().bind(board.scale().multiply(64));
        v.setSmooth(false);
    }

    private double px(double logical) {
        return logical * board.scale().get();
    }

    // ------------------------------------------------------------------------------ input
    private static boolean confirm(KeyCode c) {
        return c == KeyCode.ENTER || c == KeyCode.SPACE || c == KeyCode.E || c == KeyCode.Z;
    }

    private void onKey(KeyEvent e) {
        switch (mode) {
            case TEXT -> {
                if (confirm(e.getCode()) || e.getCode() == KeyCode.ESCAPE) {
                    text.advance();
                }
            }
            case WAIT -> {
                if (confirm(e.getCode())) {
                    Runnable r = waitAction;
                    waitAction = null;
                    if (r != null) {
                        r.run();
                    }
                }
            }
            case COMMAND -> command.handleKey(e);
            case MOVES -> moves.handleKey(e);
            case LIST -> list.handleKey(e);
            case BAG -> bagOverlay.handleKey(e);
            default -> {
            }
        }
        e.consume();
    }

    private void onClick(MouseEvent e) {
        if (mode == Mode.TEXT) {
            text.advance();
        } else if (mode == Mode.WAIT && waitAction != null) {
            Runnable r = waitAction;
            waitAction = null;
            r.run();
        }
    }

    // ------------------------------------------------------------------------------ bottom area
    private void hideBottomPanels() {
        for (Node n : List.of(panelText, panelPrompt, panelCommand, panelMoves, panelDetail, prompt, detail1,
                detail2, detailPara, detailBadge)) {
            n.setVisible(false);
        }
        text.setVisible(false);
        command.setVisible(false);
        moves.setVisible(false);
        list.setVisible(false);
        controlsHint.setText("Đang xử lý lượt đấu...");
    }

    private void showMessage(String message, Runnable done) {
        hideBottomPanels();
        panelText.setVisible(true);
        text.setVisible(true);
        mode = Mode.TEXT;
        controlsHint.setText("Enter / E / Nhấp: Tiếp tục  ·  Esc Bỏ qua");
        text.show(message, () -> {
            mode = Mode.LOCKED;
            done.run();
        });
    }

    private void showQuick(String message, long holdMs, Runnable done) {
        hideBottomPanels();
        panelText.setVisible(true);
        text.setVisible(true);
        mode = Mode.LOCKED;
        controlsHint.setText("Đang xử lý lượt đấu...");
        text.showAuto(message, holdMs, done);
    }

    private void showMessages(List<String> messages, int i, Runnable done) {
        if (i >= messages.size()) {
            done.run();
            return;
        }
        showMessage(messages.get(i), () -> showMessages(messages, i + 1, done));
    }

    private void showCommand() {
        hideBottomPanels();
        Monster mine = battle.getPlayerActiveMonster();
        panelPrompt.setVisible(true);
        panelCommand.setVisible(true);
        prompt.setVisible(true);
        prompt.setText(mine.getNickname().toUpperCase() + " sẽ làm gì?");
        commandHandler = this::onCommand;
        command.setItems(List.of("CHIẾN ĐẤU", "TÚI ĐỒ", "ĐỘI HÌNH", "THOÁT"),
                List.of(true, session.isBagLegal(), session.isSwitchLegal(), session.isEscapeLegal()));
        command.reset();
        command.setVisible(true);
        mode = Mode.COMMAND;
        controlsHint.setText("↑↓←→ Chọn  ·  Enter Xác nhận");
    }

    /** A yes/no style question answered with the command cells. */
    private void showAsk(String question, List<String> labels, IntConsumer onPick) {
        hideBottomPanels();
        panelPrompt.setVisible(true);
        panelCommand.setVisible(true);
        prompt.setVisible(true);
        prompt.setText(question);
        commandHandler = onPick;
        command.setItems(labels);
        command.reset();
        command.setVisible(true);
        mode = Mode.COMMAND;
        controlsHint.setText("↑↓←→ Chọn  ·  Enter Xác nhận");
    }

    private void showMoves() {
        hideBottomPanels();
        Monster m = battle.getPlayerActiveMonster();
        panelMoves.setVisible(true);
        panelDetail.setVisible(true);
        List<String> names = new ArrayList<>();
        List<Boolean> ok = new ArrayList<>();
        List<String> stripes = new ArrayList<>();
        for (Skill s : m.getSkills()) {
            names.add(clip(BattleCues.skillName(s.getName()), 17));
            ok.add(s.isUsable());
            // the basic attack is always the grey "normal" move, whatever the monster's own type
            String kind = s.getSlot() == SkillSlot.BASIC_ATTACK ? "normal" : s.getType().name().toLowerCase();
            stripes.add(Sprites.BATTLE_DIR + "stripe_" + kind + ".png");
        }
        moves.setCellArts(null, null, null);
        moves.setStripes(stripes);
        moves.setItems(names, ok);
        moves.reset();
        moves.setVisible(true);
        detail1.setVisible(true);
        detail2.setVisible(true);
        detailBadge.setVisible(true);
        mode = Mode.MOVES;
        controlsHint.setText("↑↓ Chọn chiêu  ·  Enter Dùng  ·  Esc Quay lại");
        refreshMoveDetail();
    }

    private void refreshMoveDetail() {
        List<Skill> skills = battle.getPlayerActiveMonster().getSkills();
        int i = moves.getSelected();
        if (i < 0 || i >= skills.size()) {
            return;
        }
        Skill s = skills.get(i);
        boolean basic = s.getSlot() == SkillSlot.BASIC_ATTACK;
        board.pos(detail1, 218, bottomPanelY() + 22);
        board.pos(detail2, 218, bottomPanelY() + 36);
        detail1.setText(s.getPower() > 0 ? "SỨC MẠNH " + s.getPower() : "HỖ TRỢ");
        detail2.setText("CHÍNH XÁC " + s.getAccuracy());
        detailBadge.getChildren().setAll(basic
                ? TypeChip.make(board, "chip_normal", Sprites.typeName(Type.NORMAL))
                : TypeChip.type(board, s.getType()));
    }

    private static String clip(String s, int max) {
        return s == null ? "" : (s.length() > max ? s.substring(0, max - 1) + "." : s);
    }

    /**
     * Cell list with paging: entries, then "TIẾP" when they do not fit, then "QUAY LẠI" when allowed.
     * {@code info} gives the two detail lines of an entry.
     */
    private void showList(List<String> labels, List<Boolean> enabled, List<String[]> info, boolean allowBack,
                          IntConsumer onPick, Runnable onBack) {
        int extras = allowBack ? 1 : 0;
        boolean paged = labels.size() + extras > 4;
        int perPage = paged ? 4 - extras - 1 : labels.size();
        int pages = paged ? (labels.size() + perPage - 1) / perPage : 1;
        int[] page = {0};
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            hideBottomPanels();
            panelMoves.setVisible(true);
            panelDetail.setVisible(true);
            detailPara.setVisible(true);
            detail1.setVisible(true);
            int from = page[0] * perPage;
            int to = Math.min(labels.size(), from + perPage);
            List<String> cells = new ArrayList<>(labels.subList(from, to));
            List<Boolean> ok = new ArrayList<>(enabled.subList(from, to));
            int entries = cells.size();
            if (paged) {
                cells.add("TIẾP " + (page[0] + 1) + "/" + pages);
                ok.add(true);
            }
            if (allowBack) {
                cells.add("QUAY LẠI");
                ok.add(true);
            }
            list.setStripes(List.of());
            list.setCellArts(null, null, null);
            list.setItems(cells, ok);
            list.setListener(new ChoiceMenu.Listener() {
                @Override
                public void onChoose(int index) {
                    if (index < entries) {
                        onPick.accept(from + index);
                    } else if (paged && index == entries) {
                        page[0] = (page[0] + 1) % pages;
                        render[0].run();
                    } else if (onBack != null) {
                        onBack.run();
                    }
                }

                @Override
                public void onCancel() {
                    if (allowBack && onBack != null) {
                        onBack.run();
                    }
                }

                @Override
                public void onMove(int index) {
                    setListDetail(index < entries ? info.get(from + index) : null);
                }
            });
            list.reset();
            list.setVisible(true);
            mode = Mode.LIST;
            controlsHint.setText("↑↓←→ Chọn  ·  Enter Xác nhận  ·  Esc Quay lại");
            setListDetail(entries > 0 ? info.get(from) : null);
        };
        render[0].run();
    }

    private void setListDetail(String[] lines) {
        detailPara.setText(lines == null ? "" : lines[0]);
        detail1.setText(lines == null || lines.length < 2 ? "" : lines[1]);
        board.pos(detail1, 218, bottomPanelY() + 40);
    }

    // ------------------------------------------------------------------------------ intro
    private void intro() {
        Monster foe = battle.getEnemyActiveMonster();
        Monster mine = battle.getPlayerActiveMonster();
        PlayerSession.current().markSeen(foe.getSpecies().getId());
        mode = Mode.LOCKED;

        enemySprite.setVisible(true);
        enemySprite.setTranslateX(px(130));
        enemyBox.node().setTranslateX(-px(160));
        enemyBox.node().setVisible(true);

        Timeline reveal = new Timeline(new KeyFrame(Duration.millis(520), new KeyValue(veil.opacityProperty(), 0.0)));
        TranslateTransition enemyIn = new TranslateTransition(Duration.millis(650), enemySprite);
        enemyIn.setToX(0);
        TranslateTransition boxIn = new TranslateTransition(Duration.millis(420), enemyBox.node());
        boxIn.setToX(0);
        new SequentialTransition(reveal, new ParallelTransition(enemyIn, boxIn)).play();

        boolean trainer = battle.getType() != BattleType.WILD && battle.getEnemyTrainer() != null;
        String intro = trainer
                ? battle.getEnemyTrainer().getName() + " muốn đấu với bạn!"
                : "Một " + foe.getNickname().toUpperCase() + " hoang dã xuất hiện!";
        PauseTransition wait = new PauseTransition(Duration.millis(1250));
        wait.setOnFinished(e -> showMessage(intro, () -> {
            if (trainer) {
                showQuick(battle.getEnemyTrainer().getName() + " gọi " + foe.getNickname().toUpperCase()
                        + " ra trận!", 700, () -> sendOutPlayer(mine));
            } else {
                sendOutPlayer(mine);
            }
        }));
        wait.play();
    }

    private void sendOutPlayer(Monster mine) {
        showQuick("Đi nào, " + mine.getNickname().toUpperCase() + "!", 500, () ->
                appear(true, mine, () -> {
                    playerBox.node().setTranslateX(px(170));
                    playerBox.node().setVisible(true);
                    TranslateTransition in = new TranslateTransition(Duration.millis(300), playerBox.node());
                    in.setToX(0);
                    in.setOnFinished(e -> showCommand());
                    in.play();
                }));
    }

    /** Pop-in with a white flash for either side. */
    private void appear(boolean playerSide, Monster m, Runnable done) {
        ImageView v = playerSide ? playerSprite : enemySprite;
        v.setImage(IconFactory.load(art(m, playerSide ? "back" : "front")));
        v.setOpacity(1);
        v.setTranslateX(0);
        v.setTranslateY(0);
        v.setVisible(true);
        v.setScaleX(0.1);
        v.setScaleY(0.1);
        ColorAdjust flash = new ColorAdjust();
        flash.setBrightness(1.0);
        v.setEffect(flash);
        ScaleTransition grow = new ScaleTransition(Duration.millis(380), v);
        grow.setToX(1);
        grow.setToY(1);
        grow.setInterpolator(Interpolator.EASE_OUT);
        Timeline fade = new Timeline(new KeyFrame(Duration.millis(380), new KeyValue(flash.brightnessProperty(), 0.0)));
        ParallelTransition pop = new ParallelTransition(grow, fade);
        pop.setOnFinished(e -> {
            v.setEffect(null);
            done.run();
        });
        pop.play();
        MonsterInfoBox box = playerSide ? playerBox : enemyBox;
        box.bind(m, shownHp.getOrDefault(m.getId(), m.getCurrentHp()), playerSide ? expFraction(m) : 0);
    }

    // ------------------------------------------------------------------------------ commands
    private void onCommand(int index) {
        Monster mine = battle.getPlayerActiveMonster();
        switch (index) {
            case 0 -> showMoves();
            case 1 -> showBag(mine);
            case 2 -> showParty(false);
            default -> {
                if (!session.isEscapeLegal()) {
                    showMessage("Không thể bỏ chạy lúc này!", this::showCommand);
                } else {
                    runTurn(BattleAction.createEscapeAction(mine.getId()));
                }
            }
        }
    }

    private void showBag(Monster mine) {
        List<GameSessionUseCase.BattleItemOption> usable = session.getUsableBattleItems();
        var inventory = battle.getPlayerTrainer().getInventory();
        List<BattleBagOverlay.Entry> entries = new ArrayList<>();
        List<GameSessionUseCase.BattleItemOption> chosen = new ArrayList<>();
        for (var item : com.monsterra.ui.session.ItemCatalog.forSale()) {
            int qty = inventory.getItemCount(item.getId());
            if (qty <= 0) {
                continue;
            }
            var opt = usable.stream().filter(u -> u.itemId().equals(item.getId())).findFirst().orElse(null);
            entries.add(new BattleBagOverlay.Entry(item.getId(), item.getName(), qty, item.getDescription(),
                    opt != null, item.getType() == com.monsterra.domain.model.item.ItemType.POKEBALL));
            chosen.add(opt);
        }
        // anything usable but not sold in the shop (e.g. the master ball) still gets a row
        for (var u : usable) {
            if (entries.stream().noneMatch(e -> e.itemId().equals(u.itemId()))) {
                entries.add(new BattleBagOverlay.Entry(u.itemId(), u.displayName(), u.quantity(), u.description(),
                        true, u.targetsOpponent()));
                chosen.add(u);
            }
        }
        if (entries.isEmpty()) {
            showMessage("Túi đồ của bạn trống!", this::showCommand);
            return;
        }
        mode = Mode.BAG;
        controlsHint.setText("↑↓ Chọn vật phẩm  ·  Enter Dùng  ·  Esc Quay lại");
        bagOverlay.show(entries, i -> {
            bagOverlay.hide();
            mode = Mode.LOCKED;
            runTurn(itemAction(chosen.get(i), mine));
        }, () -> {
            bagOverlay.hide();
            showCommand();
        });
    }

    private BattleAction itemAction(GameSessionUseCase.BattleItemOption opt, Monster mine) {
        for (BattleAction a : session.getLegalPlayerActions()) {
            if ((a.getType() == ActionType.CATCH || a.getType() == ActionType.ITEM)
                    && opt.itemId().equals(a.getItemId())) {
                return a;
            }
        }
        Monster foe = battle.getEnemyActiveMonster();
        return opt.targetsOpponent()
                ? BattleAction.createCatchAction(mine.getId(), foe.getId(), opt.itemId())
                : BattleAction.createItemAction(mine.getId(), mine.getId(), opt.itemId());
    }

    private void showParty(boolean forced) {
        List<GameSessionUseCase.PartyMemberOption> party = session.getBattlePartyOptions();
        if (party.stream().noneMatch(GameSessionUseCase.PartyMemberOption::switchable)) {
            showMessage("Không có quái thú dự bị nào còn đủ sức chiến đấu!", this::showCommand);
            return;
        }
        List<String> labels = new ArrayList<>();
        List<Boolean> ok = new ArrayList<>();
        List<String[]> info = new ArrayList<>();
        for (GameSessionUseCase.PartyMemberOption p : party) {
            labels.add(clip(p.name().toUpperCase(), 11) + " Lv" + p.level());
            ok.add(p.switchable());
            String state = p.fainted() ? "KIỆT SỨC" : p.active() ? "ĐANG ĐẤU"
                    : p.statusEffect() != null && p.statusEffect() != com.monsterra.domain.model.monster.StatusEffect.NONE
                    ? com.monsterra.ui.board.Sprites.statusName(p.statusEffect()) : "SẴN SÀNG";
            info.add(new String[]{p.name().toUpperCase() + "\n" + state, "HP " + p.hp() + "/" + p.maxHp()});
        }
        Monster active = battle.getPlayerActiveMonster();
        showList(labels, ok, info, !forced, i ->
                runTurn(BattleAction.createSwitchAction(active.getId(), party.get(i).monsterId())),
                this::showCommand);
    }

    private void useMove(int index) {
        Monster mine = battle.getPlayerActiveMonster();
        List<Skill> skills = mine.getSkills();
        if (index >= skills.size()) {
            return;
        }
        Skill s = skills.get(index);
        runTurn(BattleAction.createSkillAction(mine.getId(), battle.getEnemyActiveMonster().getId(), s.getId()));
    }

    private static String wrap(String s, int width, int maxLines) {
        if (s == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        StringBuilder line = new StringBuilder();
        int lines = 1;
        for (String w : s.split("\\s+")) {
            if (line.length() + w.length() + 1 > width && !line.isEmpty()) {
                if (lines == maxLines) {
                    return out.append(line, 0, Math.max(0, line.length() - 1)).append("...").toString();
                }
                out.append(line).append('\n');
                line.setLength(0);
                lines++;
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(w);
        }
        return out.append(line).toString();
    }

    // ------------------------------------------------------------------------------ a turn
    private void runTurn(BattleAction action) {
        mode = Mode.LOCKED;
        hideBottomPanels();
        Map<String, Integer> hpBefore = new HashMap<>(shownHp);
        Map<String, Integer> hpMax = new HashMap<>();
        for (Monster m : everyone()) {
            hpBefore.put(m.getId(), m.getCurrentHp());
            hpMax.put(m.getId(), m.getMaxHp());
        }
        GameSessionUseCase.TurnOutcome out;
        try {
            out = session.executeBattleTurn(action);
        } catch (GameException | IllegalArgumentException | IllegalStateException ex) {
            showMessage("Hành động không hợp lệ: " + ex.getMessage(), this::showCommand);
            return;
        }
        BattleResult result = out.battleResult();
        boolean escaped = result.getOutcome() == BattleOutcome.ESCAPED;
        List<BattleCues.Cue> cues = BattleCues.build(result.getEvents(), hpBefore, hpMax, escaped, this::skillType);
        runCues(cues, 0, () -> afterTurn(out));
    }

    private void afterTurn(GameSessionUseCase.TurnOutcome out) {
        if (out.battleResult().isFinished()) {
            endFlow(out);
            return;
        }
        syncBoxes();
        if (session.isForcedSwitchPending()) {
            showMessage("Chọn quái thú tiếp theo!", () -> showParty(true));
        } else {
            showCommand();
        }
    }

    /** After a turn: make sure both plates show the monsters now on the field. */
    private void syncBoxes() {
        Monster mine = battle.getPlayerActiveMonster();
        Monster foe = battle.getEnemyActiveMonster();
        if (playerBox.monster() != mine) {
            playerBox.bind(mine, shownHp.getOrDefault(mine.getId(), mine.getCurrentHp()), expFraction(mine));
        }
        if (enemyBox.monster() != foe) {
            enemyBox.bind(foe, shownHp.getOrDefault(foe.getId(), foe.getCurrentHp()), 0);
        }
        playerBox.refreshBadges();
        enemyBox.refreshBadges();
    }

    // ------------------------------------------------------------------------------ cues
    private void runCues(List<BattleCues.Cue> cues, int i, Runnable done) {
        if (i >= cues.size()) {
            done.run();
            return;
        }
        Runnable next = () -> runCues(cues, i + 1, done);
        switch (cues.get(i)) {
            case BattleCues.Cue.Say s -> {
                if (s.text().isBlank()) {
                    next.run();
                } else {
                    showMessage(s.text(), next);
                }
            }
            case BattleCues.Cue.Lunge l -> typeFx(l.type(), isPlayerSide(l.actorId()), next);
            case BattleCues.Cue.Hit h -> hit(isPlayerSide(h.targetId()), next);
            case BattleCues.Cue.Hp hp -> {
                shownHp.put(hp.monsterId(), hp.hp());
                MonsterInfoBox box = boxFor(hp.monsterId());
                if (box == null) {
                    next.run();
                } else {
                    box.animateHp(hp.hp(), next);
                }
            }
            case BattleCues.Cue.Faint f -> faint(isPlayerSide(f.monsterId()), next);
            case BattleCues.Cue.SendOut s -> findMonster(s.monsterId()).ifPresentOrElse(m -> {
                boolean mine = isPlayerSide(s.monsterId());
                appear(mine, m, next);
                MonsterInfoBox box = mine ? playerBox : enemyBox;
                box.node().setVisible(true);
                box.node().setTranslateX(0);
            }, next);
            case BattleCues.Cue.BallThrow b -> throwBall(b.caught(), next);
            case BattleCues.Cue.Flee f -> {
                TranslateTransition out = new TranslateTransition(Duration.millis(350), playerSprite);
                out.setToX(-px(120));
                out.setOnFinished(e -> next.run());
                out.play();
            }
        }
    }

    private java.util.Optional<Monster> findMonster(String id) {
        return everyone().stream().filter(m -> m.getId().equals(id)).findFirst();
    }

    private boolean isPlayerSide(String id) {
        return battle.getPlayerBattleTeam().containsMonsterId(id);
    }

    private MonsterInfoBox boxFor(String id) {
        if (playerBox.monster() != null && playerBox.monster().getId().equals(id)) {
            return playerBox;
        }
        if (enemyBox.monster() != null && enemyBox.monster().getId().equals(id)) {
            return enemyBox;
        }
        return null;
    }

    /** Type of the named skill of a monster in this battle; the basic attack counts as NORMAL. */
    private com.monsterra.domain.model.monster.Type skillType(String monsterId, String skillName) {
        return findMonster(monsterId).flatMap(m -> m.getSkills().stream()
                        .filter(sk -> sk.getName().equals(skillName)).findFirst())
                .map(sk -> sk.getSlot() == com.monsterra.domain.model.monster.SkillSlot.BASIC_ATTACK
                        ? com.monsterra.domain.model.monster.Type.NORMAL : sk.getType())
                .orElse(null);
    }

    private static javafx.scene.paint.Color[] palette(com.monsterra.domain.model.monster.Type t) {
        return switch (t) {
            case FIRE -> new javafx.scene.paint.Color[]{c(0xF8, 0x58, 0x20), c(0xF8, 0xA8, 0x30), c(0xF8, 0xE0, 0x58)};
            case WATER -> new javafx.scene.paint.Color[]{c(0x30, 0x78, 0xE8), c(0x58, 0xA8, 0xF8), c(0xB8, 0xE0, 0xFF)};
            case GRASS -> new javafx.scene.paint.Color[]{c(0x30, 0x98, 0x38), c(0x68, 0xD0, 0x58), c(0xB0, 0xF0, 0x80)};
            case ELECTRIC -> new javafx.scene.paint.Color[]{c(0xF8, 0xD8, 0x30), c(0xFF, 0xF0, 0x80), c(0xFF, 0xFF, 0xFF)};
            case EARTH -> new javafx.scene.paint.Color[]{c(0x80, 0x58, 0x30), c(0xA8, 0x80, 0x48), c(0xD0, 0xB0, 0x78)};
            case DARK -> new javafx.scene.paint.Color[]{c(0x48, 0x28, 0x70), c(0x70, 0x48, 0xA0), c(0xA0, 0x80, 0xD0)};
            case LIGHT -> new javafx.scene.paint.Color[]{c(0xFF, 0xF0, 0xA0), c(0xFF, 0xFF, 0xD0), c(0xFF, 0xFF, 0xFF)};
            default -> new javafx.scene.paint.Color[]{c(0xE0, 0xE8, 0xF0), c(0xB8, 0xC8, 0xD8), c(0xFF, 0xFF, 0xFF)};
        };
    }

    private static javafx.scene.paint.Color c(int r, int g, int b) {
        return javafx.scene.paint.Color.rgb(r, g, b);
    }

    /** Type-themed attack effect: pixel particles from the attacker to the target (plain lunge for normal moves). */
    private void typeFx(com.monsterra.domain.model.monster.Type type, boolean attackerIsPlayer, Runnable done) {
        if (nav.isReducedMotion() || type == null || type == com.monsterra.domain.model.monster.Type.NORMAL
                || type == com.monsterra.domain.model.monster.Type.AIR) {
            lunge(attackerIsPlayer, done);
            return;
        }
        double sx = (attackerIsPlayer ? PLAYER_X : ENEMY_X) + 32;
        double sy = (attackerIsPlayer ? PLAYER_Y : ENEMY_Y) + 32;
        double tx = (attackerIsPlayer ? ENEMY_X : PLAYER_X) + 32;
        double ty = (attackerIsPlayer ? ENEMY_Y : PLAYER_Y) + 32;
        javafx.scene.paint.Color[] pal = palette(type);
        java.util.Random rnd = new java.util.Random();
        Pane layer = new Pane();
        layer.setMouseTransparent(true);
        layer.setPickOnBounds(false);
        board.pane().getChildren().add(board.pane().getChildren().size() - 1, layer);
        List<javafx.animation.Animation> anims = new ArrayList<>();
        int total = 520;

        switch (type) {
            case ELECTRIC -> {
                javafx.scene.shape.Polyline bolt = new javafx.scene.shape.Polyline();
                int segs = 7;
                for (int k = 0; k <= segs; k++) {
                    double f = k / (double) segs;
                    double jx = k == 0 || k == segs ? 0 : (rnd.nextDouble() - 0.5) * 18;
                    double jy = k == 0 || k == segs ? 0 : (rnd.nextDouble() - 0.5) * 18;
                    bolt.getPoints().addAll(px(sx + (tx - sx) * f + jx), px(sy + (ty - sy) * f + jy));
                }
                bolt.setStroke(pal[0]);
                bolt.setStrokeWidth(px(3));
                bolt.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.MITER);
                bolt.setOpacity(0);
                layer.getChildren().add(bolt);
                anims.add(new Timeline(
                        new KeyFrame(Duration.millis(60), new KeyValue(bolt.opacityProperty(), 1.0)),
                        new KeyFrame(Duration.millis(140), new KeyValue(bolt.opacityProperty(), 0.0)),
                        new KeyFrame(Duration.millis(200), new KeyValue(bolt.opacityProperty(), 1.0)),
                        new KeyFrame(Duration.millis(300), new KeyValue(bolt.opacityProperty(), 0.0)),
                        new KeyFrame(Duration.millis(360), new KeyValue(bolt.opacityProperty(), 1.0)),
                        new KeyFrame(Duration.millis(480), new KeyValue(bolt.opacityProperty(), 0.0))));
                total = 500;
            }
            case EARTH -> {
                for (int k = 0; k < 7; k++) {
                    javafx.scene.shape.Rectangle rock = new javafx.scene.shape.Rectangle(px(5), px(5), pal[k % 3]);
                    double x = tx + (rnd.nextDouble() - 0.5) * 36;
                    rock.setX(px(x));
                    rock.setY(px(ty - 70));
                    rock.setOpacity(0);
                    rock.setStroke(pal[0].darker().darker());
                    rock.setStrokeWidth(px(1));
                    layer.getChildren().add(rock);
                    int delay = k * 55;
                    anims.add(new Timeline(
                            new KeyFrame(Duration.millis(delay), new KeyValue(rock.opacityProperty(), 1.0),
                                    new KeyValue(rock.yProperty(), px(ty - 70))),
                            new KeyFrame(Duration.millis(delay + 190), new KeyValue(rock.yProperty(),
                                    px(ty + (rnd.nextDouble() - 0.3) * 16), Interpolator.EASE_IN)),
                            new KeyFrame(Duration.millis(delay + 330), new KeyValue(rock.opacityProperty(), 0.0))));
                }
                total = 520;
            }
            case DARK -> {
                for (int k = 0; k < 14; k++) {
                    javafx.scene.shape.Rectangle puff = new javafx.scene.shape.Rectangle(px(6), px(6), pal[k % 3]);
                    puff.setX(px(tx + (rnd.nextDouble() - 0.5) * 10));
                    puff.setY(px(ty + (rnd.nextDouble() - 0.5) * 10));
                    puff.setOpacity(0);
                    puff.setStroke(pal[0].darker().darker());
                    puff.setStrokeWidth(px(1));
                    layer.getChildren().add(puff);
                    double ex = tx + (rnd.nextDouble() - 0.5) * 56;
                    double ey = ty + (rnd.nextDouble() - 0.5) * 48;
                    int delay = rnd.nextInt(160);
                    anims.add(new Timeline(
                            new KeyFrame(Duration.millis(delay), new KeyValue(puff.opacityProperty(), 0.9)),
                            new KeyFrame(Duration.millis(delay + 340), new KeyValue(puff.xProperty(), px(ex)),
                                    new KeyValue(puff.yProperty(), px(ey)), new KeyValue(puff.opacityProperty(), 0.0))));
                }
                total = 520;
            }
            default -> { // FIRE, WATER, GRASS, LIGHT: a stream of particles flying to the target
                int n = 11;
                for (int k = 0; k < n; k++) {
                    double size = type == com.monsterra.domain.model.monster.Type.LIGHT ? 5 : 4 + rnd.nextInt(2);
                    javafx.scene.shape.Rectangle dot = new javafx.scene.shape.Rectangle(px(size), px(size), pal[k % 3]);
                    dot.setX(px(sx));
                    dot.setY(px(sy));
                    dot.setOpacity(0);
                    if (type == com.monsterra.domain.model.monster.Type.GRASS) {
                        dot.setWidth(px(5));
                        dot.setHeight(px(3));
                    }
                    dot.setStroke(pal[0].darker().darker());
                    dot.setStrokeWidth(px(1));
                    layer.getChildren().add(dot);
                    double ox = (rnd.nextDouble() - 0.5) * 10;
                    double oy = (rnd.nextDouble() - 0.5) * 14;
                    double arc = type == com.monsterra.domain.model.monster.Type.WATER ? -14 : 0;
                    int delay = k * 32;
                    KeyValue spin = type == com.monsterra.domain.model.monster.Type.GRASS
                            ? new KeyValue(dot.rotateProperty(), 540) : new KeyValue(dot.rotateProperty(), 0);
                    anims.add(new Timeline(
                            new KeyFrame(Duration.millis(delay), new KeyValue(dot.opacityProperty(), 1.0)),
                            new KeyFrame(Duration.millis(delay + 170),
                                    new KeyValue(dot.xProperty(), px(sx + (tx - sx) * 0.5 + ox)),
                                    new KeyValue(dot.yProperty(), px(sy + (ty - sy) * 0.5 + oy + arc))),
                            new KeyFrame(Duration.millis(delay + 340),
                                    new KeyValue(dot.xProperty(), px(tx + ox)),
                                    new KeyValue(dot.yProperty(), px(ty + oy)), spin),
                            new KeyFrame(Duration.millis(delay + 380), new KeyValue(dot.opacityProperty(), 0.0))));
                }
                total = 32 * n + 400;
            }
        }
        ParallelTransition all = new ParallelTransition(anims.toArray(new javafx.animation.Animation[0]));
        PauseTransition pad = new PauseTransition(Duration.millis(total));
        ParallelTransition both = new ParallelTransition(all, pad);
        both.setOnFinished(e -> {
            board.pane().getChildren().remove(layer);
            done.run();
        });
        both.play();
    }

    private void lunge(boolean playerSide, Runnable done) {
        if (nav.isReducedMotion()) {
            done.run();
            return;
        }
        ImageView v = playerSide ? playerSprite : enemySprite;
        double dx = playerSide ? 14 : -14;
        double dy = playerSide ? -8 : 8;
        TranslateTransition fwd = new TranslateTransition(Duration.millis(110), v);
        fwd.setToX(px(dx));
        fwd.setToY(px(dy));
        TranslateTransition back = new TranslateTransition(Duration.millis(130), v);
        back.setToX(0);
        back.setToY(0);
        SequentialTransition seq = new SequentialTransition(fwd, back);
        seq.setOnFinished(e -> done.run());
        seq.play();
    }

    private void hit(boolean targetIsPlayer, Runnable done) {
        if (nav.isReducedMotion()) {
            done.run();
            return;
        }
        ImageView v = targetIsPlayer ? playerSprite : enemySprite;
        double cx = (targetIsPlayer ? PLAYER_X : ENEMY_X) + 16;
        double cy = (targetIsPlayer ? PLAYER_Y : ENEMY_Y) + 16;
        board.pos(fxHit, cx, cy);
        fxHit.setVisible(true);
        Timeline spark = new Timeline(
                new KeyFrame(Duration.ZERO, e -> fxHit.setViewport(new Rectangle2D(0, 0, 32, 32))),
                new KeyFrame(Duration.millis(90), e -> fxHit.setViewport(new Rectangle2D(32, 0, 32, 32))),
                new KeyFrame(Duration.millis(190), e -> fxHit.setViewport(new Rectangle2D(64, 0, 32, 32))),
                new KeyFrame(Duration.millis(280), e -> fxHit.setVisible(false)));
        Timeline blink = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(v.opacityProperty(), 1.0)),
                new KeyFrame(Duration.millis(60), new KeyValue(v.opacityProperty(), 0.1)),
                new KeyFrame(Duration.millis(120), new KeyValue(v.opacityProperty(), 1.0)),
                new KeyFrame(Duration.millis(180), new KeyValue(v.opacityProperty(), 0.1)),
                new KeyFrame(Duration.millis(240), new KeyValue(v.opacityProperty(), 1.0)),
                new KeyFrame(Duration.millis(300), new KeyValue(v.opacityProperty(), 0.1)),
                new KeyFrame(Duration.millis(360), new KeyValue(v.opacityProperty(), 1.0)));
        Timeline shake = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(v.translateXProperty(), 0)),
                new KeyFrame(Duration.millis(50), new KeyValue(v.translateXProperty(), px(3))),
                new KeyFrame(Duration.millis(110), new KeyValue(v.translateXProperty(), -px(3))),
                new KeyFrame(Duration.millis(170), new KeyValue(v.translateXProperty(), px(2))),
                new KeyFrame(Duration.millis(230), new KeyValue(v.translateXProperty(), 0)));
        ParallelTransition all = new ParallelTransition(spark, blink, shake);
        all.setOnFinished(e -> {
            v.setOpacity(1);
            v.setTranslateX(0);
            done.run();
        });
        all.play();
    }

    private void faint(boolean playerSide, Runnable done) {
        ImageView v = playerSide ? playerSprite : enemySprite;
        MonsterInfoBox box = playerSide ? playerBox : enemyBox;
        TranslateTransition drop = new TranslateTransition(Duration.millis(520), v);
        drop.setToY(px(26));
        Timeline fade = new Timeline(new KeyFrame(Duration.millis(520), new KeyValue(v.opacityProperty(), 0.0)));
        TranslateTransition away = new TranslateTransition(Duration.millis(320), box.node());
        away.setToX(playerSide ? px(170) : -px(160));
        ParallelTransition all = new ParallelTransition(drop, fade, away);
        all.setOnFinished(e -> {
            v.setVisible(false);
            done.run();
        });
        all.play();
    }

    private void throwBall(boolean caught, Runnable done) {
        double sx = 70;
        double sy = 100;
        double tx = ENEMY_X + 24;
        double ty = ENEMY_Y + 24;
        board.pos(fxBall, sx, sy);
        fxBall.setViewport(new Rectangle2D(0, 0, 16, 16));
        fxBall.setVisible(true);
        fxBall.setTranslateX(0);
        fxBall.setTranslateY(0);
        fxBall.setRotate(0);
        fxBall.setOpacity(1);
        Timeline arc = new Timeline();
        int steps = 24;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = (tx - sx) * t;
            double y = (ty - sy) * t - 46 * Math.sin(Math.PI * t);
            arc.getKeyFrames().add(new KeyFrame(Duration.millis(560 * t),
                    new KeyValue(fxBall.translateXProperty(), px(x)),
                    new KeyValue(fxBall.translateYProperty(), px(y))));
        }
        Timeline spin = new Timeline(
                new KeyFrame(Duration.millis(0), e -> fxBall.setViewport(new Rectangle2D(0, 0, 16, 16))),
                new KeyFrame(Duration.millis(90), e -> fxBall.setViewport(new Rectangle2D(16, 0, 16, 16))),
                new KeyFrame(Duration.millis(180), e -> fxBall.setViewport(new Rectangle2D(0, 0, 16, 16))),
                new KeyFrame(Duration.millis(270), e -> fxBall.setViewport(new Rectangle2D(32, 0, 16, 16))));
        spin.setCycleCount(3);
        ParallelTransition fly = new ParallelTransition(arc, spin);
        fly.setOnFinished(e -> {
            ColorAdjust flash = new ColorAdjust();
            flash.setBrightness(1.0);
            enemySprite.setEffect(flash);
            ScaleTransition shrink = new ScaleTransition(Duration.millis(300), enemySprite);
            shrink.setToX(0.05);
            shrink.setToY(0.05);
            TranslateTransition pull = new TranslateTransition(Duration.millis(300), enemySprite);
            pull.setToX(-px(8));
            pull.setToY(px(10));
            ParallelTransition absorb = new ParallelTransition(shrink, pull);
            absorb.setOnFinished(ev -> dropBall(caught, done));
            absorb.play();
        });
        fly.play();
    }

    private void dropBall(boolean caught, Runnable done) {
        enemySprite.setVisible(false);
        fxBall.setViewport(new Rectangle2D(0, 0, 16, 16));
        Timeline fall = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(fxBall.translateYProperty(), fxBall.getTranslateY())),
                new KeyFrame(Duration.millis(260), new KeyValue(fxBall.translateYProperty(), px(ENEMY_Y + 36 - 100 + 26),
                        Interpolator.EASE_IN)));
        Timeline wiggle = new Timeline();
        for (int i = 0; i < 3; i++) {
            double t0 = 380 + i * 520;
            wiggle.getKeyFrames().addAll(
                    new KeyFrame(Duration.millis(t0), new KeyValue(fxBall.rotateProperty(), 0)),
                    new KeyFrame(Duration.millis(t0 + 130), new KeyValue(fxBall.rotateProperty(), -22)),
                    new KeyFrame(Duration.millis(t0 + 260), new KeyValue(fxBall.rotateProperty(), 22)),
                    new KeyFrame(Duration.millis(t0 + 390), new KeyValue(fxBall.rotateProperty(), 0)));
        }
        SequentialTransition seq = new SequentialTransition(fall, wiggle);
        seq.setOnFinished(e -> {
            if (caught) {
                fxBall.setOpacity(0.7);
                PauseTransition hold = new PauseTransition(Duration.millis(450));
                hold.setOnFinished(ev -> done.run());
                hold.play();
            } else {
                fxBall.setViewport(new Rectangle2D(48, 0, 16, 16));
                enemySprite.setEffect(null);
                enemySprite.setScaleX(1);
                enemySprite.setScaleY(1);
                enemySprite.setTranslateX(0);
                enemySprite.setTranslateY(0);
                enemySprite.setVisible(true);
                PauseTransition hold = new PauseTransition(Duration.millis(300));
                hold.setOnFinished(ev -> {
                    fxBall.setVisible(false);
                    done.run();
                });
                hold.play();
            }
        });
        seq.play();
    }

    // ------------------------------------------------------------------------------ endings
    private void endFlow(GameSessionUseCase.TurnOutcome out) {
        List<String> lines = new ArrayList<>();
        BattleOutcome oc = out.battleResult().getOutcome();
        switch (oc) {
            case PLAYER_WIN -> lines.add(out.captured() ? "Bạn đã thu phục được quái thú!" : "Bạn đã giành chiến thắng!");
            case CAPTURED -> lines.add("Bạn đã thu phục được quái thú!");
            case PLAYER_LOSE -> {
                lines.add("Bạn không còn quái thú nào có thể chiến đấu!");
                lines.add(out.recoveredFromDefeat()
                        ? "Bạn ngất đi và được đưa về trại nghỉ..." : "Bạn ngất đi vì kiệt sức...");
            }
            case ESCAPED -> lines.add("Bạn đã rút lui an toàn.");
            default -> lines.add("Trận đấu kết thúc hòa.");
        }
        var reward = out.rewardResult();
        if (reward != null) {
            if (reward.getExperienceCandiesAwarded() > 0) {
                lines.add("Nhận được " + reward.getExperienceCandiesAwarded() + " kẹo kinh nghiệm!");
            }
            if (reward.getMoneyAwarded() > 0) {
                lines.add("Nhận được " + reward.getMoneyAwarded() + " vàng!");
            }
            for (Type type : Type.values()) {
                Integer q = reward.getTypeStonesAwarded().get(type);
                if (q != null && q > 0) {
                    lines.add("Nhận được " + q + " đá hệ " + Sprites.typeName(type) + "!");
                }
            }
        }
        if (out.progressionOutcome() != null && out.progressionOutcome().message() != null
                && !out.progressionOutcome().message().isBlank()) {
            lines.add(out.progressionOutcome().message());
        }
        showMessages(lines, 0, () -> askAscensions(out.ascensionEligibleMonsters(), 0));
    }

    private void askAscensions(List<Monster> eligible, int i) {
        if (eligible == null || i >= eligible.size()) {
            finish();
            return;
        }
        Monster m = eligible.get(i);
        showMessage(m.getNickname().toUpperCase() + " đã đủ điều kiện đột phá!", () ->
                showAsk("Đột phá " + m.getNickname().toUpperCase() + " ngay?", List.of("ĐỘT PHÁ", "ĐỂ SAU"), choice -> {
                    if (choice != 0) {
                        askAscensions(eligible, i + 1);
                        return;
                    }
                    try {
                        session.ascendMonster(m.getId());
                        session.saveCurrentGame();
                        showMessage(m.getNickname().toUpperCase() + " đã đột phá!", () -> askAscensions(eligible, i + 1));
                    } catch (GameException ex) {
                        showMessage("Chưa thể đột phá: " + ex.getMessage(), () -> askAscensions(eligible, i + 1));
                    }
                }));
    }

    private void finish() {
        mode = Mode.LOCKED;
        hideBottomPanels();
        Timeline cover = new Timeline(new KeyFrame(Duration.millis(420), new KeyValue(veil.opacityProperty(), 1.0)));
        veil.setOpacity(0);
        cover.setOnFinished(e -> onReturn.run());
        cover.play();
    }
}
