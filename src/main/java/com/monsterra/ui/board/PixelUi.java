package com.monsterra.ui.board;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.component.IconFactory;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;

/** Small shared pieces of the pixel screens. */
public final class PixelUi {
    public static final String DIALOG = "/media/image/ui/panel_dialog.png";
    public static final String SELECT = "/media/image/ui/battle/panel_select.png";
    public static final String FAINT = "/media/image/ui/battle/panel_faint.png";
    public static final String DARK = "/media/image/ui/battle/panel_battle_text.png";

    private PixelUi() {
    }

    /** The dark message strip at the bottom of a screen; returns its label. */
    public static Label hintBar(LogicalBoard board, double x, double y, double w, double h, String text) {
        board.panel(DARK, x, y, w, h, 8);
        Label l = board.paragraph(text, "pt-light", x + 8, y + 7, w - 16);
        return l;
    }

    /** A dedicated bottom strip for the controls available on the current screen. */
    public static ControlsBarText controlsBar(LogicalBoard board, String text) {
        ControlsBarText label = new ControlsBarText(text);
        StackPane controlsBar = IconFactory.createControlsBar(label);
        board.getChildren().add(controlsBar);
        return label;
    }

    /** Navy backdrop shared by the menu-style screens; call before adding anything else. */
    public static void backdrop(LogicalBoard board) {
        board.put(board.sprite("/media/image/ui/battle/bg_menu.png"), 0, 0).setMouseTransparent(true);
    }

    public static boolean isConfirm(KeyCode c) {
        return c == KeyCode.ENTER || c == KeyCode.SPACE || c == KeyCode.E || c == KeyCode.Z;
    }

    public static boolean isCancel(KeyCode c) {
        return c == KeyCode.ESCAPE || c == KeyCode.X || c == KeyCode.BACK_SPACE;
    }

    public static String name(Monster m) {
        return m.getNickname().toUpperCase();
    }

    /** Zero-padded dex number such as 012. */
    public static String dex(int n) {
        return String.format("%03d", n);
    }
}
