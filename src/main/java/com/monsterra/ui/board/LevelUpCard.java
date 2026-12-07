package com.monsterra.ui.board;

import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.mechanic.progression.LevelUpResult;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;

/** The "stats grew" box shown after a level-up: old value, arrow and new value for each stat. */
public final class LevelUpCard {
    public static final int W = 124;
    public static final int H = 84;

    private LevelUpCard() {
    }

    private static final String[] NAMES = {"HP", "TẤN CÔNG", "PHÒNG THỦ", "TỐC ĐỘ"};

    public static int[] values(Stats s) {
        return new int[]{s.getMaxHp(), s.getAttack(), s.getDefense(), s.getSpeed()};
    }

    /** Builds the card as a node group placed at logical (x, y) on the board. */
    public static Pane create(LogicalBoard board, LevelUpResult r, double x, double y) {
        Pane root = new Pane();
        board.put(root, x, y);
        NinePanel panel = new NinePanel("/media/image/ui/panel_dialog.png", 8, board.scale());
        panel.prefWidthProperty().bind(board.scale().multiply(W));
        panel.prefHeightProperty().bind(board.scale().multiply(H));
        root.getChildren().add(panel);
        Label title = board.styled(new Label("LÊN CẤP Lv." + r.getNewLevel()), "pt-blue");
        board.pos(title, 8, 4);
        root.getChildren().add(title);
        int[] before = values(r.getPreviousStats());
        int[] after = values(r.getNewStats());
        for (int i = 0; i < NAMES.length; i++) {
            Label n = board.styled(new Label(NAMES[i]), "pt-dark");
            board.pos(n, 8, 16 + i * 11);
            Label v = board.styled(new Label(before[i] + " > " + after[i]), "pt-dark");
            board.pos(v, 82, 16 + i * 11);
            int gain = after[i] - before[i];
            Label g = board.styled(new Label(gain > 0 ? "+" + gain : ""), "pt-green");
            board.pos(g, 110, 16 + i * 11);
            root.getChildren().addAll(n, v, g);
        }
        return root;
    }
}
