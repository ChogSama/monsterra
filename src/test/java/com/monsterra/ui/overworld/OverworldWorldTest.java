package com.monsterra.ui.overworld;

import com.monsterra.model.world.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverworldWorldTest {

    private static OverworldWorld world(String terrain, String objects) {
        String text = "[terrain]\n" + terrain + "\n[objects]\n" + objects;
        return new OverworldWorld(OverworldMap.parse(text), new Random(1));
    }

    /** Presses a direction for exactly one step (or until it is clear the step is blocked). */
    private static void step(OverworldWorld w, Direction d) {
        int c = w.player().col();
        int r = w.player().row();
        for (int i = 0; i < 20; i++) {
            w.update(0.03, d, false, false);
            if (w.player().col() != c || w.player().row() != r) {
                break;
            }
        }
        for (int i = 0; i < 80 && w.player().isMoving(); i++) {
            w.update(0.03, null, false, false);
        }
        w.update(0.03, null, false, false);
    }

    @Test
    void parsesTerrainObjectsAndQuotedText() {
        OverworldMap m = OverworldMap.parse("[terrain]\n...\n...\n[objects]\n"
                + "sign 1 1 title=\"BIỂN\" text=\"Xin chào, thung lũng!\"\n"
                + "zone \"Làng\" 0 0 2 1\n");
        assertEquals(3, m.cols());
        assertEquals(2, m.rows());
        assertEquals("Xin chào, thung lũng!", m.objects().get(0).attr("text", ""));
        assertEquals("Làng", m.zoneAt(1, 1, "?"));
    }

    @Test
    void bundledValleyMapLoads() {
        OverworldMap m = OverworldMap.loadResource("/data/map/valley.map");
        assertEquals(64, m.cols());
        assertEquals(48, m.rows());
        assertTrue(m.isLayered());
        OverworldWorld w = new OverworldWorld(m, new Random(3));
        assertTrue(m.terrain(w.player().col(), w.player().row()).walkable());
    }

    @Test
    void waterAndCliffsBlockMovement() {
        OverworldWorld w = world(".w.\n...\n", "spawn 0 0 dir=right\n");
        step(w, Direction.RIGHT);
        assertEquals(0, w.player().col());
    }

    @Test
    void elevationChangesOnlyThroughStairs() {
        // row 0 high ground, row 1 cliff face with stairs at column 1, row 2 ground
        OverworldWorld w = world("HHH\nCTC\n...\n", "spawn 0 2 dir=up\n");
        step(w, Direction.UP);
        assertEquals(2, w.player().row(), "cliff face is not walkable");
        step(w, Direction.RIGHT);
        step(w, Direction.UP);
        step(w, Direction.UP);
        assertEquals(0, w.player().row(), "stairs lead up to the plateau");
    }

    @Test
    void ledgesAreOneWayDown() {
        OverworldWorld w = world("...\nLLL\n...\n", "spawn 1 0 dir=down\n");
        step(w, Direction.DOWN);
        assertEquals(2, w.player().row(), "jumps over the ledge");
        step(w, Direction.UP);
        assertEquals(2, w.player().row(), "cannot climb back up");
    }

    @Test
    void boulderSlidesOntoGrassButNotRoads() {
        OverworldWorld w = world(".....\nPPPPP\n.....\n", "spawn 0 1 dir=right\nboulder 2 1\n");
        step(w, Direction.RIGHT);
        assertEquals(1, w.player().col());
        step(w, Direction.RIGHT);
        assertEquals(1, w.player().col(), "boulder will not slide along the road");

        OverworldWorld w2 = world(".....\nPPPPP\n.....\n", "spawn 2 2 dir=up\nboulder 2 1\n");
        step(w2, Direction.UP);
        assertEquals(1, w2.player().row(), "player follows the pushed boulder");
        WorldEntity boulder = w2.entities().get(0);
        assertEquals(0, boulder.row());
        assertTrue(w2.drainEvents().stream().anyMatch(e -> e.type() == OverworldWorld.EventType.PUSH));
    }

    @Test
    void bushIsCutAndThenPassable() {
        OverworldWorld w = world("...\n", "spawn 0 0 dir=right\nbush 1 0\n");
        step(w, Direction.RIGHT);
        assertEquals(0, w.player().col());
        OverworldWorld.Interaction cut = w.interact();
        assertNotNull(cut);
        assertTrue(cut.toastOnly());
        w.update(0.5, null, false, false);
        step(w, Direction.RIGHT);
        assertEquals(1, w.player().col());
    }

    @Test
    void chestGivesItemOnlyOnce() {
        OverworldWorld w = world("..\n", "spawn 0 0 dir=right\nchest 1 0 item=potion qty=2\n");
        OverworldWorld.Interaction first = w.interact();
        assertEquals("item", first.action());
        assertEquals("potion", first.itemId());
        assertEquals(2, first.quantity());
        OverworldWorld.Interaction second = w.interact();
        assertEquals("", second.action());
    }

    @Test
    void npcTurnsToFaceThePlayer() {
        OverworldWorld w = world("..\n", "spawn 0 0 dir=right\nnpc villager 1 0 dir=down text=\"Chào!\"\n");
        OverworldWorld.Interaction talk = w.interact();
        assertEquals("Chào!", talk.text());
        assertEquals(Direction.LEFT, w.entities().get(0).facing());
    }

    @Test
    void tallGrassEventuallyTriggersEncounter() {
        OverworldWorld w = world("\"\"\"\"\"\"\"\"\"\"\n", "spawn 0 0 dir=right\nencounter meadow 0 0 9 0\n");
        boolean found = false;
        for (int i = 0; i < 200 && !found; i++) {
            step(w, w.player().col() < 9 && (i / 9) % 2 == 0 ? Direction.RIGHT : Direction.LEFT);
            List<OverworldWorld.WorldEvent> events = w.drainEvents();
            found = events.stream().anyMatch(e -> e.type() == OverworldWorld.EventType.ENCOUNTER
                    && e.value().equals("meadow"));
        }
        assertTrue(found);
    }

    @Test
    void clickToWalkFindsRouteAroundObstacles() {
        OverworldWorld w = world(".w.\n...\n", "spawn 0 0 dir=down\n");
        assertTrue(w.travelTo(2, 0));
        for (int i = 0; i < 200; i++) {
            w.update(0.05, null, false, false);
        }
        assertEquals(2, w.player().col());
        assertEquals(0, w.player().row());
        assertFalse(w.travelTo(1, 0) && w.player().col() == 1);
    }

    @Test
    void nothingToInteractWithOnPlainGrass() {
        OverworldWorld w = world("..\n", "spawn 0 0 dir=right\n");
        assertNull(w.interact());
        assertNull(w.promptForFacing());
    }
}
