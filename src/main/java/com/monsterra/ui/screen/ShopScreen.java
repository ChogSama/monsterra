package com.monsterra.ui.screen;

import com.monsterra.domain.model.item.Item;
import com.monsterra.ui.session.ItemCatalog;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.NinePanel;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.session.PlayerSession;
import com.monsterra.ui.session.ShopLogic;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;

import java.util.List;

/** Buy / sell with a money box, a description panel and a quantity picker. */
public final class ShopScreen {
    private enum Stage { MODE, LIST, QUANTITY }

    private static final int VISIBLE = 5;

    private final PlayerSession session;
    private final Runnable onClose;
    private final LogicalBoard board = new LogicalBoard();
    private final Pane content = new Pane();
    private Stage stage = Stage.MODE;
    private boolean selling;
    private int modeIndex;
    private int cursor;
    private int top;
    private int qty = 1;
    private String message = "Xin chào! Bạn cần gì nào?";
    private ControlsBarText controls;

    private ShopScreen(PlayerSession session, Runnable onClose) {
        this.session = session;
        this.onClose = onClose;
    }

    public static Node create(PlayerSession session, Runnable onClose) {
        ShopScreen s = new ShopScreen(session, onClose);
        PixelUi.backdrop(s.board);
        s.board.pane().getChildren().add(s.content);
        s.controls = PixelUi.controlsBar(s.board, "");
        s.board.setOnKeyPressed(s::onKey);
        s.board.sceneProperty().addListener((o, a, sc) -> {
            if (sc != null) {
                javafx.application.Platform.runLater(s.board::requestFocus);
            }
        });
        s.render();
        return s.board;
    }

    private List<Item> stock() {
        if (!selling) {
            return ItemCatalog.forSale();
        }
        return ItemCatalog.all().stream()
                .filter(i -> session.bag().getItemCount(i.getId()) > 0).toList();
    }

    private Label label(String t, String style, double x, double y) {
        return board.pos(board.styled(new Label(t), style), x, y);
    }

    private Node panel(String sprite, double x, double y, double w, double h) {
        NinePanel p = new NinePanel(sprite, 8, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(w));
        p.prefHeightProperty().bind(board.scale().multiply(h));
        p.setMouseTransparent(true);
        return board.pos(p, x, y);
    }

    private void render() {
        content.getChildren().clear();
        var c = content.getChildren();
        c.add(panel(PixelUi.DIALOG, 200, 4, 116, 22));
        c.add(label("VÀNG", "pt-blue", 208, 9));
        c.add(label(String.valueOf(session.trainer().getMoney()), "pt-dark", 258, 9));
        // mode box
        c.add(panel(PixelUi.DIALOG, 4, 4, 80, 50));
        String[] modes = {"MUA", "BÁN", "THOÁT"};
        for (int i = 0; i < modes.length; i++) {
            if (stage == Stage.MODE && i == modeIndex) {
                c.add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 10, 13 + i * 13));
            }
            c.add(label(modes[i], i == (selling ? 1 : 0) && stage != Stage.MODE ? "pt-blue" : "pt-dark", 20, 9 + i * 13));
        }
        if (stage != Stage.MODE) {
            List<Item> items = stock();
            cursor = Math.max(0, Math.min(cursor, Math.max(0, items.size() - 1)));
            if (cursor < top) {
                top = cursor;
            } else if (cursor >= top + VISIBLE) {
                top = cursor - VISIBLE + 1;
            }
            c.add(panel(PixelUi.DIALOG, 88, 30, 228, 110));
            if (items.isEmpty()) {
                c.add(label("Bạn không có gì để bán.", "pt-gray", 100, 40));
            }
            for (int i = 0; i < VISIBLE && top + i < items.size(); i++) {
                Item it = items.get(top + i);
                double y = 36 + i * 20;
                if (top + i == cursor) {
                    c.add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 94, y + 5));
                }
                c.add(board.pos(board.sprite(ItemCatalog.icon(it)), 104, y));
                c.add(label(it.getName(), ShopLogic.canSell(it) || !selling ? "pt-dark" : "pt-gray", 124, y + 1));
                int price = selling ? ShopLogic.sellPrice(it) : it.getPrice();
                c.add(label(selling && !ShopLogic.canSell(it) ? "—" : String.valueOf(price), "pt-dark", 284, y + 1));
            }
            c.add(panel(PixelUi.DIALOG, 4, 58, 80, 48));
            c.add(label("Đang có: " + (items.isEmpty() ? 0
                    : session.bag().getItemCount(items.get(cursor).getId())), "pt-blue", 10, 63));
            if (!items.isEmpty()) {
                Item sel = items.get(cursor);
                c.add(board.pos(board.sprite(ItemCatalog.icon(sel)), 10, 77));
            }
        }
        if (stage == Stage.QUANTITY) {
            List<Item> items = stock();
            Item sel = items.get(cursor);
            int unit = selling ? ShopLogic.sellPrice(sel) : sel.getPrice();
            c.add(panel(PixelUi.SELECT, 120, 84, 190, 40));
            c.add(label(sel.getName(), "pt-dark", 128, 88));
            c.add(label("◄ x" + qty + " ►", "pt-blue", 128, 104));
            c.add(label((selling ? "Nhận " : "Tổng ") + unit * qty + " vàng", "pt-dark", 220, 104));
        }
        c.add(panel(PixelUi.DIALOG, 4, 144, 312, 32));
        String shown = message;
        if (stage == Stage.LIST) {
            List<Item> list = stock();
            if (!list.isEmpty()) {
                shown = list.get(Math.min(cursor, list.size() - 1)).getDescription();
            }
        }
        Label m = board.paragraph(shown, "pt-dark", 12, 150, 296);
        c.add(m);
        controls.setText(switch (stage) {
            case MODE -> "↑↓ Chọn  ·  Enter Xác nhận  ·  Esc Thoát";
            case LIST -> "↑↓ Chọn vật phẩm  ·  Enter Chọn  ·  Esc Quay lại";
            case QUANTITY -> "←→ ±1  ·  ↑↓ ±10  ·  Enter Xác nhận  ·  Esc Hủy";
        });
    }

    private void onKey(KeyEvent e) {
        KeyCode k = e.getCode();
        switch (stage) {
            case MODE -> {
                if (PixelUi.isCancel(k)) {
                    onClose.run();
                } else if ((k == KeyCode.UP || k == KeyCode.W) && modeIndex > 0) {
                    modeIndex--;
                } else if ((k == KeyCode.DOWN || k == KeyCode.S) && modeIndex < 2) {
                    modeIndex++;
                } else if (PixelUi.isConfirm(k)) {
                    if (modeIndex == 2) {
                        onClose.run();
                    } else {
                        selling = modeIndex == 1;
                        stage = Stage.LIST;
                        cursor = 0;
                        top = 0;
                        message = selling ? "Bạn muốn bán gì?" : "Bạn muốn mua gì?";
                    }
                }
            }
            case LIST -> {
                List<Item> items = stock();
                if (PixelUi.isCancel(k)) {
                    stage = Stage.MODE;
                    message = "Còn gì nữa không?";
                } else if ((k == KeyCode.UP || k == KeyCode.W) && cursor > 0) {
                    cursor--;
                } else if ((k == KeyCode.DOWN || k == KeyCode.S) && cursor + 1 < items.size()) {
                    cursor++;
                } else if (PixelUi.isConfirm(k) && !items.isEmpty()) {
                    Item it = items.get(cursor);
                    if (selling && !ShopLogic.canSell(it)) {
                        message = "Thứ này không thể bán.";
                    } else if (!selling && ShopLogic.maxBuy(session.trainer(), it) == 0) {
                        message = session.trainer().getMoney() < it.getPrice()
                                ? "Bạn không đủ vàng." : "Bạn không thể mang thêm nữa.";
                    } else {
                        qty = 1;
                        stage = Stage.QUANTITY;
                        message = (selling ? "Bán " : "Mua ") + it.getName() + " với số lượng bao nhiêu?";
                    }
                }
            }
            case QUANTITY -> {
                Item it = stock().get(cursor);
                int max = selling ? session.bag().getItemCount(it.getId())
                        : ShopLogic.maxBuy(session.trainer(), it);
                if (PixelUi.isCancel(k)) {
                    stage = Stage.LIST;
                    message = selling ? "Bạn muốn bán gì?" : "Bạn muốn mua gì?";
                } else if (k == KeyCode.LEFT || k == KeyCode.A) {
                    qty = Math.max(1, qty - 1);
                } else if (k == KeyCode.RIGHT || k == KeyCode.D) {
                    qty = Math.min(max, qty + 1);
                } else if (k == KeyCode.UP || k == KeyCode.W) {
                    qty = Math.min(max, qty + 10);
                } else if (k == KeyCode.DOWN || k == KeyCode.S) {
                    qty = Math.max(1, qty - 10);
                } else if (PixelUi.isConfirm(k)) {
                    String err = selling ? ShopLogic.sell(session.trainer(), it, qty)
                            : ShopLogic.buy(session.trainer(), it, qty);
                    message = err != null ? err : selling ? "Đã bán " + qty + " " + it.getName() + "."
                            : "Cảm ơn! Bạn đã mua " + qty + " " + it.getName() + ".";
                    stage = Stage.LIST;
                }
            }
        }
        render();
        e.consume();
    }
}
