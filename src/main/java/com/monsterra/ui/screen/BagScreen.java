package com.monsterra.ui.screen;

import com.monsterra.domain.model.item.Item;
import com.monsterra.ui.session.ItemCatalog;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.ui.board.ChoiceMenu;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.session.ItemEffects;
import com.monsterra.ui.session.PlayerSession;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The bag: items grouped into pockets (heal / balls / boosts / key items). In the field it uses
 * items on monsters; in battle it hands the chosen item (and target) back to the battle screen.
 */
public final class BagScreen {
    public enum Mode { FIELD, BATTLE }

    public record Config(Mode mode, PlayerSession session,
                         BiConsumer<Item, Monster> onBattlePick, Consumer<Monster> onMaybeEvolve,
                         Runnable onClose) {
    }

    private static final int VISIBLE = 7;

    private final Config cfg;
    private final StackPane host = new StackPane();
    private final LogicalBoard board = new LogicalBoard();
    private final Pane content = new Pane();
    private final List<String> pockets = new ArrayList<>();
    private int pocket;
    private int cursor;
    private int top;
    private ControlsBarText hint;
    private ChoiceMenu submenu;
    private Node submenuPanel;
    private boolean submenuOpen;
    private Node overlay;

    private BagScreen(Config cfg) {
        this.cfg = cfg;
    }

    public static Node create(Config cfg) {
        BagScreen s = new BagScreen(cfg);
        s.build();
        return s.host;
    }

    private void build() {
        host.getChildren().add(board);
        PixelUi.backdrop(board);
        board.pane().getChildren().add(content);
        hint = PixelUi.controlsBar(board, "Nhấp ngăn/vật phẩm  ·  ←→ Đổi ngăn  ·  ↑↓ Chọn  ·  Enter Dùng  ·  Esc Đóng");
        submenuPanel = board.panel(PixelUi.DIALOG, 206, 120, 110, 40, 8);
        submenu = new ChoiceMenu(board, 214, 126, 1, 100, 13, "pt-dark");
        submenu.setListener(new ChoiceMenu.Listener() {
            @Override
            public void onChoose(int index) {
                chooseSubmenu(index);
            }

            @Override
            public void onCancel() {
                closeSubmenu();
            }
        });
        closeSubmenu();
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, sc) -> {
            if (sc != null) {
                javafx.application.Platform.runLater(board::requestFocus);
            }
        });
        render();
    }

    /** Items in the bag grouped by pocket, in catalog order. */
    private Map<String, List<Item>> grouped() {
        Map<String, List<Item>> out = new LinkedHashMap<>();
        for (ItemType t : List.of(
                ItemType.POTION, ItemType.POKEBALL, ItemType.STAT_BOOST, ItemType.EXP_CANDY, ItemType.KEY_ITEM)) {
            out.put(ItemCatalog.pocketName(t), new ArrayList<>());
        }
        for (Item item : ItemCatalog.all()) {
            if (cfg.mode() == Mode.BATTLE && item.getType() == ItemType.EXP_CANDY) {
                continue;
            }
            if (cfg.session().bag().getItemCount(item.getId()) > 0) {
                out.get(ItemCatalog.pocketName(item.getType())).add(item);
            }
        }
        return out;
    }

    private List<Item> current(Map<String, List<Item>> g) {
        return g.get(pockets.get(pocket));
    }

    private void render() {
        content.getChildren().clear();
        Map<String, List<Item>> g = grouped();
        pockets.clear();
        pockets.addAll(g.keySet());
        pocket = Math.min(pocket, pockets.size() - 1);
        List<Item> items = current(g);
        cursor = Math.max(0, Math.min(cursor, Math.max(0, items.size() - 1)));
        if (cursor < top) {
            top = cursor;
        } else if (cursor >= top + VISIBLE) {
            top = cursor - VISIBLE + 1;
        }
        // pocket tabs
        for (int i = 0; i < pockets.size(); i++) {
            Label t = board.styled(new Label(pockets.get(i)), i == pocket ? "pt-gold" : "pt-gray");
            t.setMouseTransparent(false);
            board.pos(t, 8 + i * 61, 3);
            int idx = i;
            t.setOnMouseClicked(e -> {
                pocket = idx;
                cursor = 0;
                top = 0;
                render();
            });
            content.getChildren().add(t);
        }
        content.getChildren().add(panel(4, 16, 176, 168));
        content.getChildren().add(panel(184, 16, 132, 168));
        if (items.isEmpty()) {
            content.getChildren().add(label("(Trống)", "pt-gray", 20, 30));
        }
        for (int i = 0; i < VISIBLE && top + i < items.size(); i++) {
            Item item = items.get(top + i);
            int itemIndex = top + i;
            double y = 22 + i * 22;
            if (top + i == cursor) {
                content.getChildren().add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 9, y + 6));
            }
            ImageView icon = board.sprite(ItemCatalog.icon(item));
            icon.setMouseTransparent(true);
            content.getChildren().add(board.pos(icon, 18, y + 1));
            content.getChildren().add(label(item.getName().length() > 22 ? item.getName().substring(0, 21) + "…" : item.getName(), "pt-dark", 38, y + 1));
            if (item.getType() != ItemType.KEY_ITEM) {
                String qty = "x" + cfg.session().bag().getItemCount(item.getId());
                content.getChildren().add(label(qty, "pt-dark", 172 - 5.0 * qty.length(), y + 1));
            }
            Region itemHitArea = new Region();
            itemHitArea.setPickOnBounds(true);
            itemHitArea.prefWidthProperty().bind(board.scale().multiply(168));
            itemHitArea.prefHeightProperty().bind(board.scale().multiply(22));
            itemHitArea.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            itemHitArea.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            board.pos(itemHitArea, 8, y);
            itemHitArea.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    selectAndOpenItem(itemIndex);
                    e.consume();
                }
            });
            content.getChildren().add(itemHitArea);
        }
        if (top > 0) {
            content.getChildren().add(label("▲", "pt-blue", 168, 18));
        }
        if (top + VISIBLE < items.size()) {
            content.getChildren().add(label("▼", "pt-blue", 168, 170));
        }
        // description
        if (!items.isEmpty()) {
            Item sel = items.get(cursor);
            ImageView big = board.sprite(ItemCatalog.icon(sel));
            content.getChildren().add(board.pos(big, 192, 24));
            Label d = board.styled(new Label(sel.getDescription()), "pt-dark");
            d.setWrapText(true);
            d.prefWidthProperty().bind(board.scale().multiply(116));
            d.maxWidthProperty().bind(board.scale().multiply(116));
            content.getChildren().add(board.pos(d, 192, 48));
            if (sel.getPrice() > 0 && sel.getType() != ItemType.KEY_ITEM) {
                content.getChildren().add(label("Giá bán " + (sel.getPrice() / 2) + " vàng", "pt-gray", 192, 152));
            }
        }
        content.getChildren().add(label("VÀNG " + cfg.session().trainer().getMoney(), "pt-blue", 192, 170));
    }

    private Label label(String text, String style, double x, double y) {
        return board.pos(board.styled(new Label(text), style), x, y);
    }

    private Node panel(double x, double y, double w, double h) {
        var p = new com.monsterra.ui.board.NinePanel(PixelUi.DIALOG, 8, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(w));
        p.prefHeightProperty().bind(board.scale().multiply(h));
        p.setMouseTransparent(true);
        return board.pos(p, x, y);
    }

    private void say(String msg) {
        hint.setText(msg);
    }

    // ----------------------------------------------------------------------------- input
    private void onKey(KeyEvent e) {
        if (overlay != null) {
            return;
        }
        KeyCode c = e.getCode();
        if (submenuOpen) {
            submenu.handleKey(e);
            e.consume();
            return;
        }
        Map<String, List<Item>> g = grouped();
        List<Item> items = current(g);
        if (PixelUi.isCancel(c)) {
            cfg.onClose().run();
        } else if (PixelUi.isConfirm(c)) {
            if (!items.isEmpty()) {
                openSubmenu();
            }
        } else if ((c == KeyCode.UP || c == KeyCode.W) && cursor > 0) {
            cursor--;
            render();
        } else if ((c == KeyCode.DOWN || c == KeyCode.S) && cursor + 1 < items.size()) {
            cursor++;
            render();
        } else if ((c == KeyCode.LEFT || c == KeyCode.A) && pocket > 0) {
            pocket--;
            cursor = 0;
            top = 0;
            render();
        } else if ((c == KeyCode.RIGHT || c == KeyCode.D) && pocket + 1 < pockets.size()) {
            pocket++;
            cursor = 0;
            top = 0;
            render();
        }
        e.consume();
    }

    private Item selected() {
        return current(grouped()).get(cursor);
    }

    private void selectAndOpenItem(int index) {
        List<Item> items = current(grouped());
        if (submenuOpen || overlay != null || index < 0 || index >= items.size()) {
            return;
        }
        if (cursor != index) {
            cursor = index;
            render();
        }
        openSubmenu();
    }

    private void openSubmenu() {
        submenu.setItems(List.of("DÙNG", "HỦY"));
        submenu.reset();
        submenuOpen = true;
        submenu.setVisible(true);
        submenuPanel.setVisible(true);
        hint.setText("Nhấp DÙNG/HỦY  ·  ↑↓ Chọn  ·  Enter Xác nhận  ·  Esc Hủy");
    }

    private void closeSubmenu() {
        submenuOpen = false;
        submenu.setVisible(false);
        submenuPanel.setVisible(false);
        hint.setText("Nhấp ngăn/vật phẩm  ·  ←→ Đổi ngăn  ·  ↑↓ Chọn  ·  Enter Dùng  ·  Esc Đóng");
    }

    private void chooseSubmenu(int index) {
        closeSubmenu();
        if (index != 0) {
            return;
        }
        Item item = selected();
        switch (item.getType()) {
            case KEY_ITEM -> say(item.getName() + " không thể dùng ở đây.");
            case EXP_CANDY -> {
                if (cfg.mode() == Mode.BATTLE) {
                    say("Chỉ dùng được ngoài trận đấu.");
                } else {
                    pickTarget(item);
                }
            }
            case POKEBALL -> {
                if (cfg.mode() == Mode.BATTLE) {
                    cfg.onBattlePick().accept(item, null);
                } else {
                    say("Không thể ném cầu thu phục lúc này.");
                }
            }
            default -> pickTarget(item);
        }
    }

    private void pickTarget(Item item) {
        overlay = PartyScreen.create(new PartyScreen.Config(PartyScreen.Mode.ITEM_TARGET, cfg.session().team(), null,
                item, m -> {
            closeOverlay();
            if (cfg.mode() == Mode.BATTLE) {
                cfg.onBattlePick().accept(item, m);
                return;
            }
            var out = ItemEffects.use(item, m, cfg.session());
            render();
            say(out.message());
            if (out.used() && !out.levels().isEmpty()) {
                overlay = LevelUpScreen.create(m, out.levels(), () -> {
                    closeOverlay();
                    if (cfg.onMaybeEvolve() != null) {
                        cfg.onMaybeEvolve().accept(m);
                    }
                });
                host.getChildren().add(overlay);
            }
        }, this::closeOverlay));
        host.getChildren().add(overlay);
    }

    private void closeOverlay() {
        host.getChildren().remove(overlay);
        overlay = null;
        javafx.application.Platform.runLater(board::requestFocus);
    }
}
