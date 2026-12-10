package com.monsterra.ui.screen;

import com.monsterra.domain.model.monster.Species;
import com.monsterra.ui.session.Dex;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.board.LogicalBoard;
import com.monsterra.ui.board.NinePanel;
import com.monsterra.ui.board.PixelUi;
import com.monsterra.ui.board.Sprites;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.session.PlayerSession;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;

import java.util.ArrayList;
import java.util.List;

/** The Dex: every species in the registry, "???" until seen, a silhouette when only seen, full once caught. */
public final class CollectionScreen {
    private static final int VISIBLE = 9;

    private final PlayerSession session;
    private final Runnable onClose;
    private final LogicalBoard board = new LogicalBoard();
    private final Pane content = new Pane();
    private Type filter;
    private int cursor;
    private int top;
    private ControlsBarText controls;

    private CollectionScreen(PlayerSession session, Runnable onClose) {
        this.session = session;
        this.onClose = onClose;
    }

    public static Node create(PlayerSession session, Runnable onClose) {
        CollectionScreen s = new CollectionScreen(session, onClose);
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

    private List<Species> entries() {
        List<Species> out = new ArrayList<>();
        List<Species> allSpecies = Dex.all();
        if (allSpecies == null) {
            return out;
        }
        for (Species sp : allSpecies) {
            if (sp == null) {
                continue;
            }
            // a type filter only matches species the player has seen (no spoilers)
            if (filter == null || (session != null && session.hasSeen(sp.getId()) && sp.getTypes() != null && sp.getTypes().contains(filter))) {
                out.add(sp);
            }
        }
        return out;
    }

    private Label label(String t, String style, double x, double y) {
        return board.pos(board.styled(new Label(t), style), x, y);
    }

    private Node panel(double x, double y, double w, double h) {
        NinePanel p = new NinePanel(PixelUi.DIALOG, 8, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(w));
        p.prefHeightProperty().bind(board.scale().multiply(h));
        p.setMouseTransparent(true);
        return board.pos(p, x, y);
    }

    private void render() {
        content.getChildren().clear();
        var c = content.getChildren();
        List<Species> list = entries();
        if (list == null) {
            list = List.of();
        }
        cursor = Math.max(0, Math.min(cursor, Math.max(0, list.size() - 1)));
        if (cursor < top) {
            top = cursor;
        } else if (cursor >= top + VISIBLE) {
            top = cursor - VISIBLE + 1;
        }
        c.add(panel(4, 4, 150, 170));
        c.add(panel(158, 4, 158, 170));
        for (int i = 0; i < VISIBLE && top + i < list.size(); i++) {
            Species sp = list.get(top + i);
            if (sp == null) {
                continue;
            }
            double y = 10 + i * 17;
            if (top + i == cursor) {
                c.add(board.pos(board.sprite("/media/image/ui/menu_cursor.png"), 9, y + 4));
            }
            boolean seen = session != null && session.hasSeen(sp.getId());
            c.add(label(PixelUi.dex(Dex.number(sp.getId())), "pt-gray", 18, y));
            c.add(label(seen ? sp.getName().toUpperCase() : "???", seen ? "pt-dark" : "pt-gray", 46, y));
            if (session != null && session.hasCaught(sp.getId())) {
                c.add(board.pos(board.sprite("/media/image/ui/battle/icon_caught.png"), 136, y + 3));
            }
        }
        // totals
        List<Species> allDex = Dex.all();
        long seenCount = (session != null && allDex != null) ? allDex.stream().filter(s -> s != null && session.hasSeen(s.getId())).count() : 0;
        long caughtCount = (session != null && allDex != null) ? allDex.stream().filter(s -> s != null && session.hasCaught(s.getId())).count() : 0;
        c.add(label("THẤY " + seenCount + "  BẮT " + caughtCount, "pt-blue", 8, 158));
        controls.setText("↑↓ Chọn loài  ·  ←→ Lọc  ·  Esc Quay lại");
        if (list.isEmpty()) {
            c.add(label("Chưa có loài nào.", "pt-gray", 168, 20));
            return;
        }
        cursor = Math.max(0, Math.min(cursor, list.size() - 1));
        Species sp = list.get(cursor);
        if (sp == null) {
            return;
        }
        boolean seen = session != null && session.hasSeen(sp.getId());
        boolean caught = session != null && session.hasCaught(sp.getId());
        ImageView img = null;
        try {
            img = board.sprite(Sprites.monster(sp.getId(), "front"));
        } catch (Exception e) {
            try {
                img = board.sprite("/media/image/ui/battle/icon_caught.png");
            } catch (Exception ignored) {}
        }
        if (img != null) {
            if (!seen) {
                ColorAdjust dark = new ColorAdjust();
                dark.setBrightness(-1);
                img.setEffect(dark);
                img.setOpacity(0.35);
            } else if (!caught) {
                ColorAdjust sil = new ColorAdjust();
                sil.setBrightness(-0.7);
                img.setEffect(sil);
            }
            c.add(board.pos(img, 190, 10));
        }
        c.add(label(seen ? sp.getName().toUpperCase() : "???", "pt-blue", 168, 78));
        c.add(label("#" + PixelUi.dex(Dex.number(sp.getId())), "pt-gray", 280, 78));
        if (seen && sp.getTypes() != null) {
            double x = 168;
            for (Type t : sp.getTypes()) {
                if (t != null) {
                    try {
                        c.add(board.pos(Sprites.typeBadge(board, t), x, 92));
                    } catch (Exception ignored) {}
                    x += 36;
                }
            }
        }
        String desc = caught ? sp.getDescription()
                : seen ? "Hãy thu phục để biết thêm về loài này." : "Chưa gặp loài này.";
        Label d = board.styled(new Label(desc != null ? desc : ""), "pt-dark");
        d.setWrapText(true);
        d.prefWidthProperty().bind(board.scale().multiply(142));
        d.maxWidthProperty().bind(board.scale().multiply(142));
        c.add(board.pos(d, 168, 108));
    }

    private void onKey(KeyEvent e) {
        KeyCode k = e.getCode();
        List<Species> list = entries();
        if (PixelUi.isCancel(k)) {
            onClose.run();
        } else if ((k == KeyCode.UP || k == KeyCode.W) && cursor > 0) {
            cursor--;
        } else if ((k == KeyCode.DOWN || k == KeyCode.S) && cursor + 1 < list.size()) {
            cursor++;
        } else if (k == KeyCode.LEFT || k == KeyCode.A || k == KeyCode.RIGHT || k == KeyCode.D) {
            Type[] all = Type.values();
            int idx = filter == null ? -1 : filter.ordinal();
            idx += (k == KeyCode.RIGHT || k == KeyCode.D) ? 1 : -1;
            filter = idx < 0 ? (k == KeyCode.LEFT || k == KeyCode.A) && filter == null ? null : null
                    : idx >= all.length ? null : all[idx];
            cursor = 0;
            top = 0;
        }
        render();
        e.consume();
    }
}
