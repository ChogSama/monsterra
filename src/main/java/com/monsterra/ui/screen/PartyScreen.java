package com.monsterra.ui.screen;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Team;
import com.monsterra.ui.board.ChoiceMenu;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.NinePanel;
import com.monsterra.ui.board.PixelBar;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.session.ItemEffects;
import com.monsterra.ui.session.PlayerSession;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The party menu: up to six cards with a bobbing icon, level, HP bar and status.
 * Used from the pause menu (swap / summary), in battle (switch, forced switch)
 * and to pick the target of an item.
 */
public final class PartyScreen {
    public enum Mode { BROWSE, SWITCH, FORCED, ITEM_TARGET }

    /** @param active monster currently on the field (battle modes), may be null
     *  @param item item being used (ITEM_TARGET), may be null */
    public record Config(Mode mode, Team team, Monster active, Item item, Consumer<Monster> onPick, Runnable onClose) {
    }

    private static final int CARD_W = 154;
    private static final int CARD_H = 50;
    private static final int CARD_ROW_GAP = 10;

    private final Config cfg;
    private final StackPane host = new StackPane();
    private final LogicalBoard board = new LogicalBoard();
    private final Pane content = new Pane();
    private final List<NinePanel> cards = new ArrayList<>();
    private final List<Sprites.MonsterIcon> icons = new ArrayList<>();
    private ChoiceMenu submenu;
    private NinePanel submenuPanel;
    private ControlsBarText hint;
    private int selected;
    private int swapFrom = -1;
    private boolean submenuOpen;
    private Node overlay;

    private PartyScreen(Config cfg) {
        this.cfg = cfg;
    }

    public static Node create(Config cfg) {
        PartyScreen s = new PartyScreen(cfg);
        s.build();
        return s.host;
    }

    private List<Monster> members() {
        return cfg.team().getMembers();
    }

    private void build() {
        host.getChildren().add(board);
        PixelUi.backdrop(board);
        board.pane().getChildren().add(content);
        hint = PixelUi.controlsBar(board, "");
        submenuPanel = board.panel(PixelUi.DIALOG, 206, 118, 110, 44, 8);
        submenu = new ChoiceMenu(board, 214, 124, 1, 100, 13, "pt-dark");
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
        render();
        board.setOnKeyPressed(this::onKey);
        board.sceneProperty().addListener((o, a, sc) -> {
            if (sc != null) {
                javafx.application.Platform.runLater(board::requestFocus);
            }
        });
        selected = Math.max(0, Math.min(selected, members().size() - 1));
        if (cfg.active() != null && cfg.mode() != Mode.ITEM_TARGET) {
            selected = Math.max(0, members().indexOf(cfg.active()));
        }
        updateHint();
        refreshSelection();
    }

    private void render() {
        content.getChildren().clear();
        cards.clear();
        icons.clear();
        List<Monster> list = members();
        for (int i = 0; i < 6; i++) {
            double x = 4 + (i % 2) * 158;
            double y = 4 + (i / 2) * (CARD_H + CARD_ROW_GAP);
            NinePanel p = new NinePanel(PixelUi.DIALOG, 8, board.scale());
            p.prefWidthProperty().bind(board.scale().multiply(CARD_W));
            p.prefHeightProperty().bind(board.scale().multiply(CARD_H));
            board.pos(p, x, y);
            content.getChildren().add(p);
            cards.add(p);
            if (i >= list.size()) {
                Label empty = board.styled(new Label("— TRỐNG —"), "pt-gray");
                board.pos(empty, x + 50, y + 18);
                content.getChildren().add(empty);
                icons.add(null);
                p.setSprite(PixelUi.FAINT);
                continue;
            }
            Monster m = list.get(i);
            int index = i;
            p.setOnMouseEntered(e -> {
                if (!submenuOpen && overlay == null) {
                    selected = index;
                    refreshSelection();
                }
            });
            p.setOnMouseClicked(e -> {
                if (!submenuOpen && overlay == null) {
                    selected = index;
                    refreshSelection();
                    confirm();
                }
            });
            Sprites.MonsterIcon icon = new Sprites.MonsterIcon(board, m.getSpecies().getId());
            board.pos(icon, x + 3, y + 9);
            icon.setMouseTransparent(true);
            content.getChildren().add(icon);
            icons.add(icon);
            boolean isActive = m == cfg.active();
            add(label(PixelUi.name(m), isActive ? "pt-blue" : "pt-dark", x + 40, y + 2));
            add(label("Lv" + m.getLevel(), "pt-dark", x + 112, y + 2));
            add(label("HP", "pt-gray", x + 40, y + 20));
            PixelBar bar = new PixelBar(PixelBar.Kind.HP, 92, 8, true, board.scale());
            bar.setFraction(PixelBar.hpFraction(m.getCurrentHp(), m.getMaxHp()));
            board.pos(bar, x + 54, y + 22);
            content.getChildren().add(bar);
            if (m.isFainted()) {
                add(label("NGẤT", "pt-red", x + 40, y + 33));
            } else {
                add(label(m.getCurrentHp() + "/" + m.getMaxHp(), "pt-dark", x + CARD_W - 6 - 5.0 * (String.valueOf(m.getCurrentHp()).length() + 1 + String.valueOf(m.getMaxHp()).length()), y + 32));
                var status = Sprites.statusBadge(board, m.getStatusEffect());
                if (status != null && m.getStatusEffect() != StatusEffect.NONE) {
                    board.pos(status, x + 40, y + 33);
                    content.getChildren().add(status);
                } else if (isActive) {
                    add(label("ĐANG RA TRẬN", "pt-blue", x + 40, y + 33));
                }
            }
        }
        refreshSelection();
    }

    private Label label(String text, String style, double x, double y) {
        Label l = board.styled(new Label(text), style);
        board.pos(l, x, y);
        return l;
    }

    private void add(Node n) {
        content.getChildren().add(n);
    }

    private void refreshSelection() {
        List<Monster> list = members();
        for (int i = 0; i < cards.size(); i++) {
            boolean exists = i < list.size();
            boolean sel = exists && i == selected;
            String sprite = !exists ? PixelUi.FAINT : sel ? PixelUi.SELECT
                    : list.get(i).isFainted() ? PixelUi.FAINT : PixelUi.DIALOG;
            cards.get(i).setSprite(sprite);
            if (i == swapFrom && exists) {
                cards.get(i).setSprite(PixelUi.SELECT);
            }
            if (icons.get(i) != null) {
                icons.get(i).setBobbing(sel);
            }
        }
    }

    private void updateHint() {
        if (swapFrom >= 0) {
            hint.setText("←↑↓→ Chọn vị trí  ·  Enter Đổi chỗ  ·  Esc Hủy");
            return;
        }
        hint.setText(switch (cfg.mode()) {
            case BROWSE -> "←↑↓→ Chọn  ·  Enter Mở  ·  Esc Quay lại";
            case SWITCH, FORCED -> "←↑↓→ Chọn  ·  Enter Xác nhận";
            case ITEM_TARGET -> "←↑↓→ Chọn mục tiêu  ·  Enter Dùng  ·  Esc Hủy";
        });
    }

    private void say(String message) {
        hint.setText(message);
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
        int n = members().size();
        if (PixelUi.isConfirm(c)) {
            confirm();
        } else if (PixelUi.isCancel(c)) {
            cancel();
        } else if ((c == KeyCode.UP || c == KeyCode.W) && selected >= 2) {
            selected -= 2;
        } else if ((c == KeyCode.DOWN || c == KeyCode.S) && selected + 2 < n) {
            selected += 2;
        } else if ((c == KeyCode.LEFT || c == KeyCode.A) && selected % 2 == 1) {
            selected -= 1;
        } else if ((c == KeyCode.RIGHT || c == KeyCode.D) && selected % 2 == 0 && selected + 1 < n) {
            selected += 1;
        }
        refreshSelection();
        e.consume();
    }

    private void cancel() {
        if (swapFrom >= 0) {
            swapFrom = -1;
            updateHint();
            refreshSelection();
        } else if (cfg.mode() == Mode.FORCED) {
            say("Bạn phải chọn một quái thú để tiếp tục!");
        } else {
            cfg.onClose().run();
        }
    }

    private void confirm() {
        List<Monster> list = members();
        if (selected >= list.size()) {
            return;
        }
        Monster m = list.get(selected);
        if (swapFrom >= 0) {
            if (swapFrom != selected) {
                cfg.team().swapSlots(swapFrom, selected);
            }
            swapFrom = -1;
            updateHint();
            render();
            return;
        }
        switch (cfg.mode()) {
            case ITEM_TARGET -> {
                String reason = cfg.item() == null ? null : ItemEffects.blockReason(cfg.item(), m);
                if (reason != null) {
                    say(reason);
                } else {
                    cfg.onPick().accept(m);
                }
            }
            case BROWSE -> openSubmenu(List.of("CHI TIẾT", "ĐỔI CHỖ", "HỦY"));
            default -> openSubmenu(List.of("RA TRẬN", "CHI TIẾT", "HỦY"));
        }
    }

    private void openSubmenu(List<String> items) {
        submenu.setItems(items);
        submenu.reset();
        submenuOpen = true;
        submenu.setVisible(true);
        submenuPanel.setVisible(true);
        hint.setText("↑↓ Chọn  ·  Enter Xác nhận  ·  Esc Hủy");
    }

    private void closeSubmenu() {
        submenuOpen = false;
        submenu.setVisible(false);
        submenuPanel.setVisible(false);
        updateHint();
    }

    private void chooseSubmenu(int index) {
        String choice = submenu.size() > index ? labelOf(index) : "";
        closeSubmenu();
        Monster m = members().get(selected);
        switch (choice) {
            case "CHI TIẾT" -> openSummary();
            case "ĐỔI CHỖ" -> {
                swapFrom = selected;
                updateHint();
                refreshSelection();
            }
            case "RA TRẬN" -> {
                if (m.isFainted()) {
                    say(PixelUi.name(m) + " đã ngất, không thể chiến đấu!");
                } else if (m == cfg.active()) {
                    say(PixelUi.name(m) + " đang ở ngoài chiến trường rồi.");
                } else {
                    cfg.onPick().accept(m);
                }
            }
            default -> {
            }
        }
    }

    private String labelOf(int index) {
        return switch (cfg.mode()) {
            case BROWSE -> List.of("CHI TIẾT", "ĐỔI CHỖ", "HỦY").get(index);
            default -> List.of("RA TRẬN", "CHI TIẾT", "HỦY").get(index);
        };
    }

    private void openSummary() {
        Runnable closeDetails = () -> {
            host.getChildren().remove(overlay);
            overlay = null;
            javafx.application.Platform.runLater(board::requestFocus);
        };
        if (cfg.mode() == Mode.BROWSE && PlayerSession.isReady()) {
            overlay = OwnedMonsterScreen.createDetails(PlayerSession.current(), members(), selected, closeDetails);
        } else {
            overlay = SummaryScreen.create(new ArrayList<>(members()), selected, closeDetails);
        }
        host.getChildren().add(overlay);
    }
}
