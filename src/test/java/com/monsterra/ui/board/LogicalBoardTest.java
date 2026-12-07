package com.monsterra.ui.board;

import javafx.geometry.Bounds;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LogicalBoardTest {

    @Test
    void fitsLargerWindowsWithoutCappingThePixelScale() {
        assertEquals(3, LogicalBoard.fit(1080, 680));
        assertEquals(5, LogicalBoard.fit(1920, 1080));
        assertEquals(7, LogicalBoard.fit(2560, 1440));
    }

    @Test
    void restoresBoardScaleAfterFullscreenResize() {
        LogicalBoard board = new LogicalBoard();
        StackPane window = new StackPane(board);

        window.resize(1920, 1080);
        window.layout();
        assertEquals(5, board.scale().get());
        assertBoardFillsWindow(board, 1920, 1080);

        window.resize(1080, 680);
        window.layout();
        assertEquals(3, board.scale().get());
        assertBoardFillsWindow(board, 1080, 680);

        window.resize(1919, 1079);
        window.layout();
        assertBoardFillsWindow(board, 1919, 1079);
    }

    @Test
    void nestedScreenContainersPropagateFullscreenRestoreSizeToBoard() {
        LogicalBoard board = new LogicalBoard();
        StackPane screenHost = new StackPane(board);
        StackPane contentHost = new StackPane(screenHost);
        StackPane shellRoot = new StackPane(contentHost);

        shellRoot.resize(1920, 1080);
        layoutTree(shellRoot, contentHost, screenHost, board);
        assertEquals(5, board.scale().get());

        shellRoot.resize(860, 560);
        layoutTree(shellRoot, contentHost, screenHost, board);

        assertEquals(2, board.scale().get());
        assertBoardFillsWindow(board, 860, 560);
    }

    private static void layoutTree(StackPane... containers) {
        for (StackPane container : containers) {
            container.layout();
        }
    }

    private static void assertBoardFillsWindow(LogicalBoard board, double width, double height) {
        Bounds bounds = board.pane().getBoundsInParent();
        assertEquals(0, bounds.getMinX(), 0.01);
        assertEquals(0, bounds.getMinY(), 0.01);
        assertEquals(width, bounds.getWidth(), 0.01);
        assertEquals(height, bounds.getHeight(), 0.01);
    }
}