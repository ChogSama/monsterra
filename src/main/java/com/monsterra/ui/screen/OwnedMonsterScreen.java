package com.monsterra.ui.screen;

import com.monsterra.domain.mechanic.progression.LevelUpResult;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.NinePanel;
import com.monsterra.ui.board.PixelBar;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.session.Dex;
import com.monsterra.ui.session.ItemCatalog;
import com.monsterra.ui.session.ItemEffects;
import com.monsterra.ui.session.PlayerSession;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;

/** Lists Monsters the Trainer currently owns, separate from the species Dex. */
public final class OwnedMonsterScreen {
    private static final int VISIBLE = 9;
    private static final String EXP_CANDY_ID = "exp_candy";

    private final PlayerSession session;
    private final Runnable onClose;
    private final List<Monster> monsterList;
    private final boolean detailsOnly;
    private final StackPane host = new StackPane();
    private final LogicalBoard board = new LogicalBoard();
    private final Pane content = new Pane();
    private int selected;
    private int top;
    private boolean detailsOpen;
    private int detailPage;
    private int skillIndex;
    private Node overlay;
    private boolean candyDialogOpen;
    private Item expCandy;
    private int candyQuantity;
    private int maxCandyQuantity;
    private ControlsBarText hint;

    private OwnedMonsterScreen(PlayerSession session, Runnable onClose) {
        this(session, onClose, session.trainer().getCollection(), 0, false);
    }

    private OwnedMonsterScreen(PlayerSession session, Runnable onClose, List<Monster> monsterList,
                               int selected, boolean detailsOnly) {
        this.session = session;
        this.onClose = onClose;
        this.monsterList = monsterList;
        this.selected = selected;
        this.detailsOnly = detailsOnly;
        this.detailsOpen = detailsOnly;
    }

    public static Node create(PlayerSession session, Runnable onClose) {
        OwnedMonsterScreen screen = new OwnedMonsterScreen(session, onClose);
        screen.build();
        return screen.host;
    }

    public static Node createDetails(PlayerSession session, List<Monster> monsters, int selected, Runnable onClose) {
        OwnedMonsterScreen screen = new OwnedMonsterScreen(session, onClose, new ArrayList<>(monsters), selected, true);
        screen.build();
        return screen.host;
    }

    private List<Monster> monsters() {
        return monsterList;
    }

    private void build() {
        host.getChildren().add(board);
        PixelUi.backdrop(board);
        board.pane().getChildren().add(content);
        hint = PixelUi.controlsBar(board, "");
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, scene) -> {
            if (scene != null) {
                Platform.runLater(board::requestFocus);
            }
        });
        render();
    }

    private void render() {
        content.getChildren().clear();
        if (detailsOpen && !monsters().isEmpty()) {
            selected = Math.clamp(selected, 0, monsters().size() - 1);
            renderDetails(monsters().get(selected));
        } else {
            renderList();
        }
    }

    private void renderList() {
        List<Monster> list = monsters();
        content.getChildren().add(label("QUÁI VẬT ĐANG SỞ HỮU", "pt-gold", 8, 2));
        content.getChildren().add(panel(4, 16, 150, 168));
        content.getChildren().add(panel(158, 16, 158, 168));
        selected = Math.clamp(selected, 0, Math.max(0, list.size() - 1));
        if (selected < top) {
            top = selected;
        } else if (selected >= top + VISIBLE) {
            top = selected - VISIBLE + 1;
        }

        if (list.isEmpty()) {
            content.getChildren().add(label("Chưa sở hữu quái thú nào.", "pt-gray", 168, 28));
            hint.setText("Esc: Quay lại");
            return;
        }

        for (int i = 0; i < VISIBLE && top + i < list.size(); i++) {
            int index = top + i;
            Monster monster = list.get(index);
            double y = 22 + i * 18;
            if (index == selected) {
                content.getChildren().add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 8, y + 3));
            }
            Label name = label(PixelUi.name(monster), index == selected ? "pt-gold" : "pt-dark", 20, y);
            Label level = label("Lv" + monster.getLevel(), "pt-gray", 122, y);
            makeSelectable(name, index);
            makeSelectable(level, index);
            content.getChildren().addAll(name, level);
        }

        Monster monster = list.get(selected);
        ImageView sprite = board.sprite(Sprites.monster(monster.getSpecies().getId(), "front"));
        content.getChildren().add(board.pos(sprite, 204, 19));
        content.getChildren().add(label(PixelUi.name(monster), "pt-blue", 168, 82));
        content.getChildren().add(label(monster.getSpecies().getName(), "pt-dark", 168, 96));
        content.getChildren().add(label("Lv" + monster.getLevel() + "   A" + monster.getAscensionPhase(),
                "pt-dark", 168, 110));
        double x = 168;
        for (Type type : monster.getTypes()) {
            content.getChildren().add(board.pos(Sprites.typeBadge(board, type), x, 126));
            x += 36;
        }
        content.getChildren().add(label("Tổng: " + list.size() + " quái", "pt-gray", 168, 170));
        hint.setText("↑↓ Chọn  ·  Enter Chi tiết  ·  Esc Quay lại");
    }

    private void renderDetails(Monster monster) {
        addDetailTab("THÔNG TIN", 0, 4, 66);
        addDetailTab("CHIÊU", 1, 74, 54);
        content.getChildren().add(label((selected + 1) + "/" + monsters().size(), "pt-light", 290, 3));

        if (detailPage == 0) {
            renderInfo(monster);
            hint.setText("←→ Trang  ·  ↑↓ Quái  ·  Nhấp Nâng cấp  ·  Esc Quay lại");
        } else {
            renderMoves(monster);
            hint.setText("←→ Trang  ·  ↑↓ Chọn chiêu  ·  Esc Quay lại");
        }
    }

    private void addDetailTab(String text, int page, double x, double width) {
        NinePanel tab = new NinePanel(detailPage == page ? PixelUi.SELECT : PixelUi.DIALOG, 8, board.scale());
        tab.prefWidthProperty().bind(board.scale().multiply(width));
        tab.prefHeightProperty().bind(board.scale().multiply(14));
        tab.setOnMouseClicked(event -> {
            detailPage = page;
            render();
        });
        content.getChildren().add(board.pos(tab, x, 1));

        Label textLabel = label(text, detailPage == page ? "pt-gold" : "pt-gray", x, 2);
        textLabel.setAlignment(Pos.CENTER);
        textLabel.prefWidthProperty().bind(board.scale().multiply(width));
        textLabel.setMouseTransparent(true);
        content.getChildren().add(textLabel);
    }

    private void renderInfo(Monster monster) {
        content.getChildren().add(panel(4, 16, 150, 168));
        ImageView sprite = board.sprite(Sprites.monster(monster.getSpecies().getId(), "front"));
        sprite.setMouseTransparent(true);
        content.getChildren().add(board.pos(sprite, 47, 20));
        content.getChildren().add(label(PixelUi.name(monster), "pt-blue", 12, 84));
        content.getChildren().add(label("Lv" + monster.getLevel() + "   #"
                + PixelUi.dex(Dex.number(monster.getSpecies().getId())), "pt-dark", 12, 96));
        double x = 12;
        for (Type type : monster.getTypes()) {
            content.getChildren().add(board.pos(Sprites.typeBadge(board, type), x, 110));
            x += 36;
        }
        var status = Sprites.statusBadge(board, monster.getStatusEffect());
        if (status != null) {
            content.getChildren().add(board.pos(status, x, 110));
        }
        Label description = board.styled(new Label(shorten(monster.getSpecies().getDescription(), 66)), "pt-gray");
        description.setWrapText(true);
        description.prefWidthProperty().bind(board.scale().multiply(136));
        description.maxWidthProperty().bind(board.scale().multiply(136));
        description.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        content.getChildren().add(board.pos(description, 12, 126));

        content.getChildren().add(panel(158, 16, 158, 168));
        Stats stats = monster.getStats();
        String[][] rows = {
                {"HP", monster.getCurrentHp() + "/" + stats.getMaxHp()},
                {"ATK", String.valueOf(stats.getAttack())},
                {"DEF", String.valueOf(stats.getDefense())},
                {"SPEED", String.valueOf(stats.getSpeed())},
                {"CRIT RATE", Math.round(stats.getCritRate()) + "%"},
                {"CRIT DMG", Math.round(stats.getCritDamage()) + "%"},
                {"CẤP ĐỘT PHÁ", "A" + monster.getAscensionPhase() + " (Lv" + monster.getLevelCap() + ")"},
        };
        for (int i = 0; i < rows.length; i++) {
            content.getChildren().add(label(rows[i][0], "pt-dark", 168, 22 + i * 10));
            content.getChildren().add(label(rows[i][1], "pt-dark",
                    314 - 5.0 * rows[i][1].length(), 22 + i * 10));
        }
        PixelBar hp = new PixelBar(PixelBar.Kind.HP, 130, 7, true, board.scale());
        hp.setFraction(PixelBar.hpFraction(monster.getCurrentHp(), stats.getMaxHp()));
        content.getChildren().add(board.pos(hp, 168, 102));
        content.getChildren().add(label("Kinh nghiệm", "pt-blue", 168, 112));
        content.getChildren().add(label(String.valueOf(monster.getExperience()), "pt-dark",
                314 - 5.0 * String.valueOf(monster.getExperience()).length(), 112));

        int needed = session.service().getExpToNextLevel(monster);
        boolean capped = monster.getLevel() >= monster.getLevelCap() || needed <= 0;
        String remaining = capped ? "—" : String.valueOf(Math.max(0, needed - monster.getExperience()));
        content.getChildren().add(label("Đến cấp sau", "pt-blue", 168, 124));
        content.getChildren().add(label(remaining, "pt-dark", 314 - 5.0 * remaining.length(), 124));
        PixelBar expBar = new PixelBar(PixelBar.Kind.EXP, 130, 6, true, board.scale());
        expBar.setFraction(capped ? 1.0 : Math.min(1.0, monster.getExperience() / (double) needed));
        content.getChildren().add(board.pos(expBar, 168, 138));
        addUpgradeButton(session.bag().getItemCount(EXP_CANDY_ID));
    }

    private void renderMoves(Monster monster) {
        content.getChildren().add(panel(4, 16, 204, 168));
        content.getChildren().add(panel(212, 16, 104, 168));
        List<Skill> skills = monster.getSkills();
        skillIndex = Math.min(skillIndex, Math.max(0, skills.size() - 1));
        for (int i = 0; i < Monster.MAX_SKILLS; i++) {
            double y = 22 + i * 38;
            if (i < skills.size()) {
                Skill skill = skills.get(i);
                if (i == skillIndex) {
                    content.getChildren().add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 9, y + 5));
                }
                content.getChildren().add(board.pos(Sprites.typeBadge(board, skill.getType()), 18, y));
                content.getChildren().add(label(skill.getName(), "pt-dark", 58, y - 1));
                content.getChildren().add(label("Hồi chiêu " + skill.getInitialCooldown(), "pt-dark", 112, y + 14));
                content.getChildren().add(label("Sức mạnh " + (skill.getPower() > 0 ? skill.getPower() : "—"),
                        "pt-gray", 18, y + 14));
            } else {
                content.getChildren().add(label("—", "pt-gray", 18, y + 4));
            }
        }
        if (!skills.isEmpty()) {
            Skill skill = skills.get(skillIndex);
            content.getChildren().add(label(skill.getName(), "pt-blue", 218, 22));
            content.getChildren().add(label("Chính xác " + skill.getAccuracy(), "pt-dark", 218, 36));
            content.getChildren().add(label("Sức mạnh " + (skill.getPower() > 0 ? skill.getPower() : "—"),
                    "pt-dark", 218, 48));
            Label description = board.styled(new Label(skill.getDescription()), "pt-gray");
            description.setWrapText(true);
            description.prefWidthProperty().bind(board.scale().multiply(92));
            description.maxWidthProperty().bind(board.scale().multiply(92));
            content.getChildren().add(board.pos(description, 218, 66));
        }
    }

    private void addUpgradeButton(int candyCount) {
        NinePanel button = new NinePanel(PixelUi.SELECT, 8, board.scale());
        button.prefWidthProperty().bind(board.scale().multiply(130));
        button.prefHeightProperty().bind(board.scale().multiply(15));
        button.setOnMouseClicked(event -> openCandyDialog());
        button.setOnMouseEntered(event -> button.setSprite(PixelUi.DIALOG));
        button.setOnMouseExited(event -> button.setSprite(PixelUi.SELECT));
        content.getChildren().add(board.pos(button, 168, 156));
        Label text = label("NÂNG CẤP (" + candyCount + ")", "pt-gold", 168, 156);
        text.setAlignment(Pos.CENTER);
        text.prefWidthProperty().bind(board.scale().multiply(130));
        text.setMouseTransparent(true);
        content.getChildren().add(text);
    }

    private void makeSelectable(Label label, int index) {
        label.setMouseTransparent(false);
        label.setOnMouseClicked(event -> {
            selected = index;
            detailsOpen = true;
            detailPage = 0;
            skillIndex = 0;
            render();
        });
    }

    private Label label(String text, String style, double x, double y) {
        return board.pos(board.styled(new Label(text), style), x, y);
    }

    private Node panel(double x, double y, double w, double h) {
        NinePanel panel = new NinePanel(PixelUi.DIALOG, 8, board.scale());
        panel.prefWidthProperty().bind(board.scale().multiply(w));
        panel.prefHeightProperty().bind(board.scale().multiply(h));
        panel.setMouseTransparent(true);
        return board.pos(panel, x, y);
    }

    private void onKey(KeyEvent event) {
        if (candyDialogOpen) {
            onCandyDialogKey(event);
            return;
        }
        if (overlay != null) {
            return;
        }
        KeyCode key = event.getCode();
        List<Monster> list = monsters();
        if (PixelUi.isCancel(key)) {
            if (detailsOpen && !detailsOnly) {
                detailsOpen = false;
                detailPage = 0;
                render();
            } else {
                onClose.run();
            }
        } else if (detailsOpen && (key == KeyCode.LEFT || key == KeyCode.A)) {
            detailPage = 0;
            render();
        } else if (detailsOpen && (key == KeyCode.RIGHT || key == KeyCode.D)) {
            detailPage = 1;
            render();
        } else if (detailsOpen && detailPage == 0 && (key == KeyCode.UP || key == KeyCode.W)
                && selected > 0) {
            selected--;
            render();
        } else if (detailsOpen && detailPage == 0 && (key == KeyCode.DOWN || key == KeyCode.S)
                && selected + 1 < list.size()) {
            selected++;
            render();
        } else if (detailsOpen && detailPage == 1 && (key == KeyCode.UP || key == KeyCode.W)
                && skillIndex > 0) {
            skillIndex--;
            render();
        } else if (detailsOpen && detailPage == 1 && (key == KeyCode.DOWN || key == KeyCode.S)
                && skillIndex + 1 < list.get(selected).getSkills().size()) {
            skillIndex++;
            render();
        } else if (!detailsOpen && (key == KeyCode.UP || key == KeyCode.W) && selected > 0) {
            selected--;
            render();
        } else if (!detailsOpen && (key == KeyCode.DOWN || key == KeyCode.S) && selected + 1 < list.size()) {
            selected++;
            render();
        } else if (!detailsOpen && PixelUi.isConfirm(key) && !list.isEmpty()) {
            detailsOpen = true;
            detailPage = 0;
            skillIndex = 0;
            render();
        }
        event.consume();
    }

    private void openCandyDialog() {
        if (monsters().isEmpty()) {
            return;
        }
        expCandy = ItemCatalog.find(EXP_CANDY_ID).orElse(null);
        if (expCandy == null) {
            hint.setText("Không tìm thấy Kẹo EXP trong dữ liệu vật phẩm.");
            return;
        }
        Monster monster = monsters().get(selected);
        int candyCount = session.bag().getItemCount(EXP_CANDY_ID);
        if (candyCount <= 0) {
            hint.setText("Bạn không còn Kẹo EXP.");
            return;
        }
        maxCandyQuantity = Math.min(candyCount,
                session.service().getExperienceCandiesToLevelCap(monster, expCandy.getEffectValue()));
        if (maxCandyQuantity <= 0) {
            hint.setText(PixelUi.name(monster) + " đã đạt cấp tối đa.");
            return;
        }
        candyQuantity = 1;
        candyDialogOpen = true;
        renderCandyDialog();
    }

    private void renderCandyDialog() {
        if (overlay != null) {
            content.getChildren().remove(overlay);
        }
        Pane dialog = new Pane();
        dialog.setPickOnBounds(true);
        NinePanel frame = new NinePanel(PixelUi.DIALOG, 8, board.scale());
        frame.prefWidthProperty().bind(board.scale().multiply(256));
        frame.prefHeightProperty().bind(board.scale().multiply(112));
        frame.setMouseTransparent(true);
        dialog.getChildren().add(board.pos(frame, 32, 42));
        dialog.getChildren().add(label("DÙNG KẸO EXP", "pt-gold", 105, 49));

        Monster monster = monsters().get(selected);
        int expGain = candyQuantity * expCandy.getEffectValue();
        int estimatedLevel = session.service().estimateLevelAfterExperience(monster, expGain);
        dialog.getChildren().add(label("Số kẹo: " + candyQuantity + " / " + maxCandyQuantity,
                "pt-light", 104, 70));
        dialog.getChildren().add(label("+" + expGain + " EXP", "pt-gray", 133, 84));
        dialog.getChildren().add(label("Cấp ước tính: Lv" + monster.getLevel() + " → Lv" + estimatedLevel,
                "pt-blue", 72, 108));

        addCandyDialogButton(dialog, "-", 72, 87, 30, 20, () -> changeCandyQuantity(-1));
        addCandyDialogButton(dialog, "+", 218, 87, 30, 20, () -> changeCandyQuantity(1));
        addCandyDialogButton(dialog, "DÙNG", 76, 132, 76, 18, this::useCandy);
        addCandyDialogButton(dialog, "HỦY", 168, 132, 76, 18, this::closeCandyDialog);
        content.getChildren().add(dialog);
        overlay = dialog;
        hint.setText("←→ Số kẹo  ·  Enter Dùng  ·  Esc Hủy");
    }

    private void addCandyDialogButton(Pane dialog, String text, double x, double y,
                                     double width, double height, Runnable action) {
        NinePanel button = new NinePanel(PixelUi.SELECT, 8, board.scale());
        button.prefWidthProperty().bind(board.scale().multiply(width));
        button.prefHeightProperty().bind(board.scale().multiply(height));
        button.setOnMouseClicked(event -> action.run());
        button.setOnMouseEntered(event -> button.setSprite(PixelUi.DIALOG));
        button.setOnMouseExited(event -> button.setSprite(PixelUi.SELECT));
        dialog.getChildren().add(board.pos(button, x, y));
        Label buttonText = board.styled(new Label(text), "pt-gold");
        buttonText.setAlignment(Pos.CENTER);
        buttonText.prefWidthProperty().bind(board.scale().multiply(width));
        buttonText.setMouseTransparent(true);
        dialog.getChildren().add(board.pos(buttonText, x, y + 1));
    }

    private void changeCandyQuantity(int amount) {
        candyQuantity = Math.clamp(candyQuantity + amount, 1, maxCandyQuantity);
        renderCandyDialog();
    }

    private void onCandyDialogKey(KeyEvent event) {
        KeyCode key = event.getCode();
        if (key == KeyCode.LEFT || key == KeyCode.A) {
            changeCandyQuantity(-1);
        } else if (key == KeyCode.RIGHT || key == KeyCode.D) {
            changeCandyQuantity(1);
        } else if (PixelUi.isConfirm(key)) {
            useCandy();
        } else if (PixelUi.isCancel(key)) {
            closeCandyDialog();
        }
        event.consume();
    }

    private void closeCandyDialog() {
        content.getChildren().remove(overlay);
        overlay = null;
        expCandy = null;
        candyDialogOpen = false;
        hint.setText("←→ Trang  ·  ↑↓ Quái  ·  Nhấp Nâng cấp  ·  Esc Quay lại");
        Platform.runLater(board::requestFocus);
    }

    private void useCandy() {
        Monster monster = monsters().get(selected);
        Item candy = expCandy;
        int requestedQuantity = candyQuantity;
        closeCandyDialog();

        List<LevelUpResult> levels = new ArrayList<>();
        int usedQuantity = 0;
        for (int i = 0; i < requestedQuantity; i++) {
            ItemEffects.Outcome outcome = ItemEffects.use(candy, monster, session);
            if (!outcome.used()) {
                if (usedQuantity == 0) {
                    render();
                    hint.setText(outcome.message());
                    return;
                }
                break;
            }
            usedQuantity++;
            levels.addAll(outcome.levels());
        }

        render();
        hint.setText(PixelUi.name(monster) + " nhận "
                + (usedQuantity * candy.getEffectValue()) + " EXP từ " + usedQuantity + " Kẹo EXP.");
        if (!levels.isEmpty()) {
            overlay = LevelUpScreen.create(monster, levels, this::closeLevelUp);
            host.getChildren().add(overlay);
        }
    }

    private void closeLevelUp() {
        host.getChildren().remove(overlay);
        overlay = null;
        render();
        Platform.runLater(board::requestFocus);
    }

    private static String shorten(String text, int max) {
        if (text == null || text.length() <= max) {
            return text == null ? "" : text;
        }
        int cut = text.lastIndexOf(' ', max);
        return text.substring(0, cut > 0 ? cut : max).replaceAll("[,;.\\s]+$", "") + "…";
    }
}