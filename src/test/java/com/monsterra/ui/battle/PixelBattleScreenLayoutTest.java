package com.monsterra.ui.battle;

import com.monsterra.ui.board.LogicalBoard;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelBattleScreenLayoutTest {

    @Test
    void battleBackdropKeepsItsNativeHeightSoMonstersStayOnTheirPads() {
        LogicalBoard board = new LogicalBoard();
        ImageView backdrop = new ImageView();
        PixelBattleScreen.fitBattleBackdrop(board, backdrop);

        for (int scale : new int[]{2, 3, 5, 7}) {
            board.scale().set(scale);

            assertEquals(LogicalBoard.W * scale, backdrop.getFitWidth(), 0.001);
            // The 320x144 meadow/cave art and the monster Y anchors share this coordinate space.
            // Stretching the backdrop to the 200-px board pushes the pads below the monsters.
            assertEquals(PixelBattleScreen.BATTLE_BACKDROP_HEIGHT * scale, backdrop.getFitHeight(), 0.001);
            assertFalse(backdrop.isSmooth());
            assertFalse(backdrop.isPreserveRatio());
        }
    }

    @Test
    void battleCommandMenuTracksControlsBarAtDifferentViewportHeights() {
        for (int viewportHeight : new int[]{400, 680, 1080, 1440}) {
            double panelY = PixelBattleScreen.bottomPanelYForViewportHeight(viewportHeight);
            double panelBottom = panelY + PixelBattleScreen.BOTTOM_PANEL_HEIGHT;
            double footerTop = LogicalBoard.H - LogicalBoard.H * 40.0 / viewportHeight;
            double commandBottom = panelY + PixelBattleScreen.COMMAND_MENU_TOP_OFFSET
                    + PixelBattleScreen.COMMAND_MENU_HEIGHT;

            assertTrue(panelY >= PixelBattleScreen.MIN_BOTTOM_Y,
                    "Battle panels should not overlap the monster status area");
            assertEquals(2, footerTop - panelBottom, 0.001,
                    "Battle panel should leave a small gap before the controls bar");
            assertEquals(1, footerTop - commandBottom, 0.001,
                    "Command cells should sit just above the controls bar");
        }
    }
}