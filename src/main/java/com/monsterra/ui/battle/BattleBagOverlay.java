package com.monsterra.ui.battle;

import com.monsterra.domain.model.item.Item;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.session.ItemCatalog;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;

import java.util.List;
import java.util.function.IntConsumer;

/** The in-battle bag: item list with icons and counts, a description panel and a hint line. */
public final class BattleBagOverlay {
    private static final int VISIBLE = 5;

    private final LogicalBoard board;
    private final Pane root = new Pane();
    /** One bag row; {@code usable} is false for items that cannot be used right now (greyed out). */
    public record Entry(String itemId, String name, int quantity, String description, boolean usable,
                        boolean targetsOpponent) {
    }

    private List<Entry> options = List.of();
    private IntConsumer onPick;
    private Runnable onBack;
    private int cursor;
    private int top;

    public BattleBagOverlay(LogicalBoard board) {
        this.board = board;
        root.setVisible(false);
        root.setPickOnBounds(false);
    }

    public Pane node() {
        return root;
    }

    public boolean isVisible() {
        return root.isVisible();
    }

    public void show(List<Entry> items, IntConsumer onPick, Runnable onBack) {
        this.options = items;
        this.onPick = onPick;
        this.onBack = onBack;
        this.cursor = 0;
        this.top = 0;
        root.setVisible(true);
        render();
    }

    public void hide() {
        root.setVisible(false);
    }

    public void handleKey(KeyEvent e) {
        KeyCode c = e.getCode();
        switch (c) {
            case UP, W -> cursor = Math.max(0, cursor - 1);
            case DOWN, S -> cursor = Math.min(options.size() - 1, cursor + 1);
            case ENTER, SPACE, E, Z -> {
                if (!options.isEmpty() && options.get(cursor).usable() && onPick != null) {
                    onPick.accept(cursor);
                }
                return;
            }
            case ESCAPE, X, BACK_SPACE -> {
                if (onBack != null) {
                    onBack.run();
                }
                return;
            }
            default -> {
                return;
            }
        }
        render();
    }

    private Label label(String t, String style, double x, double y) {
        return board.pos(board.styled(new Label(t), style), x, y);
    }

    private void render() {
        var c = root.getChildren();
        c.clear();
        c.add(board.pos(board.sprite("/media/image/ui/battle/bg_menu.png"), 0, 0));
        c.add(label("TÚI ĐỒ", "pt-light", 8, 4));

        // list panel
        c.add(panel(104, 4, 212, 128));
        if (cursor < top) {
            top = cursor;
        } else if (cursor >= top + VISIBLE) {
            top = cursor - VISIBLE + 1;
        }
        for (int i = 0; i < VISIBLE && top + i < options.size(); i++) {
            Entry o = options.get(top + i);
            double y = 11 + i * 23;
            if (top + i == cursor) {
                c.add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 110, y + 5));
            }
            Item item = ItemCatalog.find(o.itemId()).orElse(null);
            if (item != null) {
                c.add(board.pos(board.sprite(ItemCatalog.icon(item)), 122, y));
            }
            c.add(label(o.name(), o.usable() ? "pt-dark" : "pt-gray", 144, y + 1));
            c.add(label("x" + o.quantity(), o.usable() ? "pt-dark" : "pt-gray", 286, y + 1));
        }
        if (top > 0) {
            c.add(label("▲", "pt-blue", 300, 6));
        }
        if (top + VISIBLE < options.size()) {
            c.add(label("▼", "pt-blue", 300, 120));
        }

        // description panel
        c.add(panel(4, 18, 96, 114));
        if (!options.isEmpty()) {
            Entry sel = options.get(cursor);
            Item item = ItemCatalog.find(sel.itemId()).orElse(null);
            if (item != null) {
                c.add(board.pos(board.sprite(ItemCatalog.icon(item)), 10, 24));
                c.add(label(ItemCatalog.pocketName(item.getType()), "pt-blue", 34, 28));
            }
            Label d = board.styled(new Label(sel.description()), "pt-dark");
            d.setWrapText(true);
            d.prefWidthProperty().bind(board.scale().multiply(84));
            d.maxWidthProperty().bind(board.scale().multiply(84));
            c.add(board.pos(d, 10, 48));
        }

        // hint line
        c.add(panel(4, 136, 312, 60));
        Label hint = board.paragraph(options.isEmpty() ? "Túi đồ trống."
                : !options.get(cursor).usable() ? "Chưa thể dùng vật phẩm này lúc này."
                : options.get(cursor).targetsOpponent() ? "Ném vào quái thú đối phương?" : "Dùng cho quái thú đang chiến đấu?",
                "pt-dark", 12, 146, 296);
        c.add(hint);
        c.add(label("[ENTER] CHỌN   [ESC] QUAY LẠI", "pt-blue", 12, 176));
    }

    private javafx.scene.Node panel(double x, double y, double w, double h) {
        com.monsterra.ui.board.NinePanel p = new com.monsterra.ui.board.NinePanel(PixelUi.DIALOG, 8, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(w));
        p.prefHeightProperty().bind(board.scale().multiply(h));
        p.setMouseTransparent(true);
        return board.pos(p, x, y);
    }
}
