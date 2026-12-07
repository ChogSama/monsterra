package com.monsterra.ui.board;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;

import java.util.ArrayList;
import java.util.List;

/**
 * A grid of text choices with a pointing cursor, driven by keyboard (arrows / WASD, Enter, Esc)
 * and mouse (hover moves the cursor, click chooses). Lives inside a {@link LogicalBoard}.
 */
public final class ChoiceMenu {
    public interface Listener {
        void onChoose(int index);

        default void onCancel() {
        }

        default void onMove(int index) {
        }
    }

    private final LogicalBoard board;
    private final Pane root = new Pane();
    private final int cols;
    private final double cellW;
    private final double cellH;
    private final ImageView cursor;
    private final List<Label> labels = new ArrayList<>();
    private final List<Boolean> enabled = new ArrayList<>();
    private final String styleClass;
    private Listener listener;
    private int selected;
    private boolean cellMode;
    private String cellPath;
    private String cellSelPath;
    private List<String> stripePaths = List.of();
    private List<String> cellArts = List.of();
    private String outlinePath;
    private String textStyle;
    private NinePanel selectedCell;

    public ChoiceMenu(LogicalBoard board, double x, double y, int cols, double cellW, double cellH, String styleClass) {
        this.board = board;
        this.cols = Math.max(1, cols);
        this.cellW = cellW;
        this.cellH = cellH;
        this.styleClass = styleClass;
        root.setPickOnBounds(false);
        board.put(root, x, y);
        cursor = board.sprite("/media/image/ui/menu_cursor.png");
        cursor.setMouseTransparent(true);
        root.getChildren().add(cursor);
    }

    /** Draws every choice as a framed cell with a highlighted selection instead of a pointing cursor. */
    public void useCells(String normal, String selectedPath) {
        this.cellMode = true;
        this.cellPath = normal;
        this.cellSelPath = selectedPath;
        cursor.setVisible(false);
    }

    /** Optional coloured stripe image per item (left edge of its cell); call before {@link #setItems}. */
    public void setStripes(List<String> paths) {
        this.stripePaths = paths == null ? List.of() : paths;
    }

    /**
     * Gives each item its own cell art (for instance a colour per type) and marks the selection with an
     * outline drawn over it; the text then uses {@code textStyle}. Call before {@link #setItems}.
     */
    public void setCellArts(List<String> arts, String outline, String textStyle) {
        this.cellArts = arts == null ? List.of() : arts;
        this.outlinePath = outline;
        this.textStyle = textStyle;
    }

    private NinePanel cell(String path, double x, double y) {
        NinePanel p = new NinePanel(path, path.contains("/chip_") ? 3 : 6, board.scale());
        p.prefWidthProperty().bind(board.scale().multiply(cellW - 2));
        p.prefHeightProperty().bind(board.scale().multiply(cellH - 2));
        p.setMinSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        p.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        p.setMouseTransparent(true);
        board.pos(p, x, y);
        return p;
    }

    public Node node() {
        return root;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setVisible(boolean visible) {
        root.setVisible(visible);
        root.setMouseTransparent(!visible);
    }

    public boolean isVisible() {
        return root.isVisible();
    }

    public int getSelected() {
        return selected;
    }

    public int size() {
        return labels.size();
    }

    public void setItems(List<String> items) {
        List<Boolean> all = new ArrayList<>();
        items.forEach(i -> all.add(true));
        setItems(items, all);
    }

    public void setItems(List<String> items, List<Boolean> itemEnabled) {
        root.getChildren().removeIf(n -> n != cursor);
        labels.clear();
        enabled.clear();
        selectedCell = null;
        if (cellMode) {
            for (int i = 0; i < items.size(); i++) {
                String art = i < cellArts.size() ? cellArts.get(i) : cellPath;
                root.getChildren().add(cell(art, (i % cols) * cellW, (i / cols) * cellH));
            }
            selectedCell = cell(cellArts.isEmpty() || outlinePath == null ? cellSelPath : outlinePath, 0, 0);
            root.getChildren().add(selectedCell);
            for (int i = 0; i < items.size() && i < stripePaths.size(); i++) {
                var st = board.sprite(stripePaths.get(i));
                st.setMouseTransparent(true);
                board.pos(st, (i % cols) * cellW + 3, (i / cols) * cellH + (cellH - 2 - 16) / 2.0 + 0);
                root.getChildren().add(st);
            }
        }
        for (int i = 0; i < items.size(); i++) {
            int index = i;
            Label l = board.styled(new Label(items.get(i)), textStyle != null ? textStyle : styleClass);
            l.setMouseTransparent(false);
            double lx = cellMode ? (stripePaths.isEmpty() ? 7 : 12) : 8;
            board.pos(l, (i % cols) * cellW + lx, (i / cols) * cellH + (cellMode ? 4 : 1));
            l.prefWidthProperty().bind(board.scale().multiply(cellW - lx - 2));
            l.setOnMouseEntered(e -> select(index));
            l.setOnMouseClicked(e -> choose(index));
            l.setMinHeight(0);
            labels.add(l);
            enabled.add(itemEnabled.get(i));
            l.getStyleClass().remove("pt-disabled");
            if (!itemEnabled.get(i) && cellArts.isEmpty()) {
                l.getStyleClass().add("pt-disabled");
            }
            root.getChildren().add(l);
        }
        selected = Math.clamp(selected, 0, Math.max(0, labels.size() - 1));
        cursor.toFront();
        updateCursor();
    }

    public void select(int index) {
        if (index < 0 || index >= labels.size() || index == selected) {
            return;
        }
        selected = index;
        updateCursor();
        if (listener != null) {
            listener.onMove(index);
        }
    }

    public void reset() {
        selected = 0;
        updateCursor();
    }

    private void updateCursor() {
        if (cellMode) {
            cursor.setVisible(false);
            if (selectedCell != null) {
                board.pos(selectedCell, (selected % cols) * cellW, (selected / cols) * cellH);
            }
            return;
        }
        cursor.setVisible(!labels.isEmpty());
        board.pos(cursor, (selected % cols) * cellW + 1, (selected / cols) * cellH + 3);
    }

    private void choose(int index) {
        if (index < 0 || index >= labels.size() || listener == null || !root.isVisible()) {
            return;
        }
        select(index);
        listener.onChoose(index);
    }

    /** @return true when the key was used by this menu */
    public boolean handleKey(KeyEvent e) {
        if (!root.isVisible() || labels.isEmpty()) {
            return false;
        }
        KeyCode c = e.getCode();
        int row = selected / cols;
        int col = selected % cols;
        switch (c) {
            case UP, W -> move(row > 0 ? selected - cols : selected);
            case DOWN, S -> move(selected + cols < labels.size() ? selected + cols : selected);
            case LEFT, A -> move(col > 0 ? selected - 1 : selected);
            case RIGHT, D -> move(col < cols - 1 && selected + 1 < labels.size() ? selected + 1 : selected);
            case ENTER, SPACE, E, Z -> choose(selected);
            case ESCAPE, X, BACK_SPACE -> {
                if (listener != null) {
                    listener.onCancel();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void move(int index) {
        select(index);
    }
}
