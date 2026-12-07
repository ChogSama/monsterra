package com.monsterra.ui.battle;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelBar;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.board.TypeChip;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

/**
 * Name / level / HP (and EXP on the player's side) plate of the battle screen, drawn from the info-box
 * sprites. It shows the HP the screen tells it to, so the bar can lag behind the engine's value while
 * a turn is being replayed.
 */
final class MonsterInfoBox {
    /** VT323 at the battle font size is about 5 logical px per character. */
    private static final double CHAR_W = 5.0;

    private final LogicalBoard board;
    private final boolean player;
    private final Pane root = new Pane();
    private final Label name;
    private final Label level;
    private final Label hpText;
    private final PixelBar hp;
    private final PixelBar exp;
    private final Pane badges = new Pane();
    private Monster monster;
    private int shownHp;
    private double badgeWidth;

    MonsterInfoBox(LogicalBoard board, double x, double y, boolean player) {
        this.board = board;
        this.player = player;
        root.setMouseTransparent(true);
        board.put(root, x, y);
        root.getChildren().add(board.sprite(Sprites.BATTLE_DIR + (player ? "info_player.png" : "info_enemy.png")));
        name = board.styled(new Label(), "pt-dark");
        board.pos(name, 8, 2);
        level = board.styled(new Label(), "pt-dark");
        board.pos(level, 78, 2);
        hp = new PixelBar(PixelBar.Kind.HP, 74, 4, false, board.scale());
        board.pos(hp, 23, 19);
        hpText = board.styled(new Label(), "pt-dark");
        board.pos(badges, 6, 28);
        Label hpTag = TypeChip.smallText(board, "HP");
        hpTag.setAlignment(Pos.CENTER);
        hpTag.translateYProperty().bind(board.scale().multiply(0.1));
        hpTag.prefWidthProperty().bind(board.scale().multiply(15));
        hpTag.prefHeightProperty().bind(board.scale().multiply(8));
        board.pos(hpTag, 6, 17);
        exp = new PixelBar(PixelBar.Kind.EXP, 92, 2, false, board.scale());
        board.pos(exp, 6, 43);
        exp.setVisible(player);
        root.getChildren().addAll(name, level, hpTag, hp, badges, hpText, exp);
    }

    Pane node() {
        return root;
    }

    Monster monster() {
        return monster;
    }

    /** Shows a monster at the given HP without animation. */
    void bind(Monster m, int hpNow, double expFraction) {
        monster = m;
        shownHp = hpNow;
        name.setText(m.getNickname().toUpperCase());
        level.setText("Lv" + m.getLevel());
        rightAlign(level, 100, 2);
        hp.stop();
        hp.setFraction(PixelBar.hpFraction(hpNow, m.getMaxHp()));
        exp.setFraction(Math.clamp(expFraction, 0.0, 1.0));
        refreshBadges();
        writeHpText();
    }

    /** Rebuilds the type and status chips from the monster's current state. */
    void refreshBadges() {
        badges.getChildren().clear();
        badgeWidth = 0;
        if (monster == null) {
            return;
        }
        if (!monster.getTypes().isEmpty()) {
            Type t = monster.getTypes().get(0);
            badgeWidth += chip(badgeWidth, "chip_" + t.name().toLowerCase(), Sprites.typeName(t));
        }
        StatusEffect st = monster.getStatusEffect();
        if (st != null && st != StatusEffect.NONE) {
            badgeWidth += chip(badgeWidth, "chip_s_" + st.name().toLowerCase(), Sprites.statusName(st));
        }
        writeHpText();
    }

    private double chip(double x, String art, String label) {
        Pane c = TypeChip.make(board, art, label);
        board.pos(c, x, 1);
        badges.getChildren().add(c);
        return TypeChip.widthFor(label) + 2;
    }

    private void writeHpText() {
        if (monster == null) {
            return;
        }
        String t = shownHp + "/" + monster.getMaxHp();
        hpText.setText(t);
        rightAlign(hpText, 100, 29);
        // the enemy number sits where the chips are: hide it when they would touch
        boolean fits = player || (6 + badgeWidth) < 102 - CHAR_W * t.length() - 2;
        hpText.setVisible(fits);
    }

    private void rightAlign(Label l, double right, double y) {
        l.layoutXProperty().unbind();
        l.layoutYProperty().unbind();
        l.layoutXProperty().bind(board.scale().multiply(right - CHAR_W * l.getText().length()));
        l.layoutYProperty().bind(board.scale().multiply(y));
    }

    /** Moves the HP bar and the number to {@code newHp}. */
    void animateHp(int newHp, Runnable done) {
        int target = Math.clamp(newHp, 0, monster.getMaxHp());
        int from = shownHp;
        hp.animateTo(PixelBar.hpFraction(target, monster.getMaxHp()), () -> {
            shownHp = target;
            writeHpText();
            if (done != null) {
                done.run();
            }
        });
        if (from != target) {
            int steps = 14;
            Timeline count = new Timeline(new KeyFrame(Duration.millis(60), e -> {
                shownHp += Integer.signum(target - shownHp) * Math.max(1, Math.abs(target - from) / steps);
                if ((target - shownHp) * (target - from) <= 0) {
                    shownHp = target;
                }
                writeHpText();
            }));
            count.setCycleCount(steps + 2);
            count.play();
        }
    }
}
