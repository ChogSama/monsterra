package com.monsterra.ui.screen;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.ui.session.Dex;
import com.monsterra.ui.session.PlayerSession;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelBar;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.component.ControlsBarText;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;

import java.util.List;

/** Monster detail: page 1 = info and stats with the EXP bar, page 2 = the four moves. */
public final class SummaryScreen {
    private final LogicalBoard board = new LogicalBoard();
    private final List<Monster> team;
    private final Runnable onClose;
    private int index;
    private int page;
    private int skillIndex;
    private final Pane content = new Pane();
    private ControlsBarText controls;

    private SummaryScreen(List<Monster> team, int index, Runnable onClose) {
        this.team = team;
        this.index = index;
        this.onClose = onClose;
    }

    public static Node create(List<Monster> team, int index, Runnable onClose) {
        SummaryScreen s = new SummaryScreen(team, index, onClose);
        s.build();
        return s.board;
    }

    private void build() {
        PixelUi.backdrop(board);
        board.pane().getChildren().add(content);
        controls = PixelUi.controlsBar(board, "");
        render();
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, sc) -> {
            if (sc != null) {
                javafx.application.Platform.runLater(board::requestFocus);
            }
        });
    }

    private void onKey(KeyEvent e) {
        KeyCode c = e.getCode();
        if (PixelUi.isCancel(c)) {
            onClose.run();
        } else if (c == KeyCode.LEFT || c == KeyCode.A) {
            if (page > 0) {
                page--;
                render();
            }
        } else if (c == KeyCode.RIGHT || c == KeyCode.D) {
            if (page < 1) {
                page++;
                render();
            }
        } else if (c == KeyCode.UP || c == KeyCode.W) {
            if (page == 1 && skillIndex > 0) {
                skillIndex--;
            } else if (page == 0 && index > 0) {
                index--;
            }
            render();
        } else if (c == KeyCode.DOWN || c == KeyCode.S) {
            if (page == 1 && skillIndex + 1 < current().getSkills().size()) {
                skillIndex++;
            } else if (page == 0 && index + 1 < team.size()) {
                index++;
            }
            render();
        }
        e.consume();
    }

    private Monster current() {
        return team.get(index);
    }

    private <T extends Node> T add(T n) {
        content.getChildren().add(n);
        return n;
    }

    private void render() {
        content.getChildren().clear();
        Monster m = current();
        // background
        // tabs
        Label t1 = add(board.pos(board.styled(new Label("THÔNG TIN"), page == 0 ? "pt-gold" : "pt-gray"), 8, 3));
        Label t2 = add(board.pos(board.styled(new Label("CHIÊU"), page == 1 ? "pt-gold" : "pt-gray"), 78, 3));
        t1.setOnMouseClicked(e -> {
            page = 0;
            render();
        });
        t2.setOnMouseClicked(e -> {
            page = 1;
            render();
        });
        t1.setMouseTransparent(false);
        t2.setMouseTransparent(false);
        Label pageHint = add(board.pos(board.styled(new Label(team.size() > 1 ? (index + 1) + "/" + team.size() : ""),
                "pt-light"), 290, 3));
        if (page == 0) {
            renderInfo(m);
        } else {
            renderMoves(m);
        }
        controls.setText(page == 0
                ? "←→ Đổi trang  ·  ↑↓ Quái thú  ·  Esc Quay lại"
                : "←→ Đổi trang  ·  ↑↓ Chọn chiêu  ·  Esc Quay lại");
    }

    private void renderInfo(Monster m) {
        add(panel(4, 16, 150, 158));
        ImageView sprite = add(board.pos(board.sprite(Sprites.monster(m.getSpecies().getId(), "front")), 47, 20));
        sprite.setMouseTransparent(true);
        label(PixelUi.name(m), "pt-blue", 12, 84);
        label("Lv" + m.getLevel() + "   #" + PixelUi.dex(Dex.number(m.getSpecies().getId())), "pt-dark", 12, 96);
        double x = 12;
        for (Type t : m.getTypes()) {
            ImageView b = add(board.pos(Sprites.typeBadge(board, t), x, 110));
            x += 36;
        }
        var status = Sprites.statusBadge(board, m.getStatusEffect());
        if (status != null) {
            add(board.pos(status, x, 110));
        }
        Label desc = add(board.pos(board.styled(new Label(shorten(m.getSpecies().getDescription(), 66)), "pt-gray"), 12, 126));
        desc.setWrapText(true);
        desc.prefWidthProperty().bind(board.scale().multiply(136));
        desc.maxWidthProperty().bind(board.scale().multiply(136));
        desc.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        add(panel(158, 16, 158, 158));
        Stats s = m.getStats();
        String[][] rows = {
                {"HP", m.getCurrentHp() + "/" + s.getMaxHp()},
                {"ATK", String.valueOf(s.getAttack())},
                {"DEF", String.valueOf(s.getDefense())},
                {"SPEED", String.valueOf(s.getSpeed())},
                {"CRIT RATE", Math.round(s.getCritRate()) + "%"},
                {"CRIT DMG", Math.round(s.getCritDamage()) + "%"},
                {"CẤP ĐỘT PHÁ", "A" + m.getAscensionPhase() + " (Lv" + m.getLevelCap() + ")"},
        };
        for (int i = 0; i < rows.length; i++) {
            label(rows[i][0], "pt-dark", 168, 22 + i * 12);
            Label v = label(rows[i][1], "pt-dark", 314 - 5.0 * rows[i][1].length(), 22 + i * 12);
        }
        PixelBar hp = new PixelBar(PixelBar.Kind.HP, 130, 7, true, board.scale());
        add(board.pos(hp, 168, 108));
        hp.setFraction(PixelBar.hpFraction(m.getCurrentHp(), s.getMaxHp()));
        label("Kinh nghiệm", "pt-blue", 168, 120);
        label(String.valueOf(m.getExperience()), "pt-dark", 314 - 5.0 * String.valueOf(m.getExperience()).length(), 120);
        label("Đến cấp sau", "pt-blue", 168, 133);
        int needed = PlayerSession.current().service().getExpToNextLevel(m);
        boolean capped = m.getLevel() >= m.getLevelCap() || needed <= 0;
        String left = capped ? "—" : String.valueOf(Math.max(0, needed - m.getExperience()));
        label(left, "pt-dark", 314 - 5.0 * left.length(), 133);
        PixelBar exp = new PixelBar(PixelBar.Kind.EXP, 130, 6, true, board.scale());
        add(board.pos(exp, 168, 149));
        exp.setFraction(capped ? 1.0 : Math.min(1.0, m.getExperience() / (double) needed));
    }

    private void renderMoves(Monster m) {
        add(panel(4, 16, 204, 158));
        add(panel(212, 16, 104, 158));
        List<Skill> skills = m.getSkills();
        skillIndex = Math.min(skillIndex, Math.max(0, skills.size() - 1));
        for (int i = 0; i < Monster.MAX_SKILLS; i++) {
            double y = 22 + i * 38;
            if (i < skills.size()) {
                Skill s = skills.get(i);
                if (i == skillIndex) {
                    add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 9, y + 5));
                }
                add(board.pos(Sprites.typeBadge(board, s.getType()), 18, y));
                label(s.getName(), "pt-dark", 58, y - 1);
                label("Hồi chiêu " + s.getInitialCooldown(), "pt-dark", 112, y + 14);
                label("Sức mạnh " + (s.getPower() > 0 ? s.getPower() : "—"), "pt-gray", 18, y + 14);
            } else {
                label("—", "pt-gray", 18, y + 4);
            }
        }
        if (!skills.isEmpty()) {
            Skill s = skills.get(skillIndex);
            label(s.getName(), "pt-blue", 218, 22);
            label("Chính xác " + s.getAccuracy(), "pt-dark", 218, 36);
            label("Sức mạnh " + (s.getPower() > 0 ? s.getPower() : "—"), "pt-dark", 218, 48);
            Label d = add(board.pos(board.styled(new Label(s.getDescription()), "pt-gray"), 218, 66));
            d.setWrapText(true);
            d.prefWidthProperty().bind(board.scale().multiply(92));
            d.maxWidthProperty().bind(board.scale().multiply(92));
        }
    }

    private static String shorten(String t, int max) {
        if (t == null || t.length() <= max) {
            return t == null ? "" : t;
        }
        int cut = t.lastIndexOf(' ', max);
        return t.substring(0, cut > 0 ? cut : max).replaceAll("[,;.\\s]+$", "") + "…";
    }

    private Label label(String text, String style, double x, double y) {
        return add(board.pos(board.styled(new Label(text), style), x, y));
    }

    private Node panel(double x, double y, double w, double h) {
        var p = new com.monsterra.ui.board.NinePanel(PixelUi.DIALOG, 8, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(w));
        p.prefHeightProperty().bind(board.scale().multiply(h));
        p.setMouseTransparent(true);
        return board.pos(p, x, y);
    }
}
