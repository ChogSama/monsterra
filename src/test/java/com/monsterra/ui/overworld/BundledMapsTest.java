package com.monsterra.ui.overworld;

import com.monsterra.model.world.Direction;
import com.monsterra.ui.overworld.OverworldMap.MapObject;
import com.monsterra.ui.overworld.WorldEntity.Kind;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped valley, lab and cave maps: layer sanity, reachability, warps and interactions. */
class BundledMapsTest {

    private static final List<String> MAPS = List.of("valley", "lab_inner", "cave_floor_1");

    private static OverworldMap load(String name) {
        return OverworldMap.loadResource("/data/map/" + name + ".map");
    }

    private static boolean[][] reachable(OverworldWorld w) {
        OverworldMap m = w.map();
        boolean[][] seen = new boolean[m.rows()][m.cols()];
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{w.player().col(), w.player().row()});
        seen[w.player().row()][w.player().col()] = true;
        int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] cur = q.poll();
            for (int[] v : d) {
                int nc = cur[0] + v[0];
                int nr = cur[1] + v[1];
                if (m.inBounds(nc, nr) && !seen[nr][nc] && w.canStep(w.player(), cur[0], cur[1], nc, nr)) {
                    seen[nr][nc] = true;
                    q.add(new int[]{nc, nr});
                }
            }
        }
        return seen;
    }

    private static boolean touchesReachable(OverworldWorld w, boolean[][] seen, WorldEntity e) {
        OverworldMap m = w.map();
        for (int c = e.col() - 1; c <= e.col() + e.width(); c++) {
            for (int r = e.row() - 1; r <= e.row() + e.height(); r++) {
                boolean inside = c >= e.col() && c < e.col() + e.width() && r >= e.row() && r < e.row() + e.height();
                boolean corner = (c < e.col() || c >= e.col() + e.width()) && (r < e.row() || r >= e.row() + e.height());
                if (!inside && !corner && m.inBounds(c, r) && seen[r][c]) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void sizesAndLayersMatch() {
        OverworldMap v = load("valley");
        assertEquals(64, v.cols());
        assertEquals(48, v.rows());
        for (String name : MAPS) {
            OverworldMap m = load(name);
            assertTrue(m.isLayered(), name);
            assertEquals(name, m.name());
        }
    }

    @Test
    void gidsStayInsideTheAtlasAndWalkableTilesHaveGround() throws Exception {
        BufferedImage atlas;
        try (InputStream in = getClass().getResourceAsStream("/media/image/overworld/monstera_valley.png")) {
            assertNotNull(in);
            atlas = ImageIO.read(in);
        }
        int cells = (atlas.getWidth() / 16) * (atlas.getHeight() / 16);
        assertEquals(256, atlas.getWidth());
        for (String name : MAPS) {
            OverworldMap m = load(name);
            for (int r = 0; r < m.rows(); r++) {
                for (int c = 0; c < m.cols(); c++) {
                    for (int g : new int[]{m.groundGid(c, r), m.decorationGid(c, r), m.overheadGid(c, r)}) {
                        assertTrue(g >= 0 && g <= cells, name + " gid " + g + " at " + c + "," + r);
                    }
                    if (m.terrain(c, r).walkable()) {
                        assertTrue(m.groundGid(c, r) > 0, name + " walkable tile without ground at " + c + "," + r);
                    }
                }
            }
        }
    }

    @Test
    void everythingInteractiveIsReachableFromTheSpawn() {
        for (String name : MAPS) {
            OverworldWorld w = new OverworldWorld(load(name), new Random(5));
            boolean[][] seen = reachable(w);
            for (WorldEntity e : w.entities()) {
                if (e.kind() == Kind.WARP) {
                    assertTrue(seen[e.row()][e.col()], name + " warp unreachable at " + e.col() + "," + e.row());
                } else if (e.isInteractive()) {
                    assertTrue(touchesReachable(w, seen, e), name + " unreachable " + e.kind() + " "
                            + e.variant() + " at " + e.col() + "," + e.row());
                }
            }
        }
    }

    @Test
    void valleyHasTheRequestedCast() {
        OverworldWorld w = new OverworldWorld(load("valley"), new Random(1));
        long chests = w.entities().stream().filter(e -> e.kind() == Kind.CHEST).count();
        assertEquals(3, chests);
        assertTrue(w.entities().stream().noneMatch(e -> e.kind() == Kind.NPC && e.variant().equals("professor")),
                "the professor stays inside the lab");
        assertTrue(w.entities().stream().anyMatch(e -> e.kind() == Kind.NPC && e.variant().equals("trainer")));
        assertTrue(w.entities().stream().anyMatch(e -> e.kind() == Kind.NPC && e.action().equals("shop")));
        assertTrue(w.entities().stream().anyMatch(e -> e.kind() == Kind.PROP && e.action().equals("heal")
                && e.width() == 3), "fountain");
        assertTrue(w.entities().stream().anyMatch(e -> e.kind() == Kind.PROP && e.action().equals("heal")
                && e.width() == 1), "campfire");
        assertEquals(3, w.entities().stream().filter(e -> e.kind() == Kind.WARP).count(), "lab door + 2 cave tiles");
    }

    @Test
    void doorsRoundTripBetweenMaps() {
        OverworldWorld w = new OverworldWorld(load("valley"), new Random(1));
        WorldEntity labDoor = w.entities().stream()
                .filter(e -> e.kind() == Kind.WARP && e.action().contains("lab_inner")).findFirst().orElseThrow();
        assertTrue(w.warpTo(labDoor.action()));
        assertEquals("lab_inner", w.mapName());
        WorldEntity back = w.entities().stream()
                .filter(e -> e.kind() == Kind.WARP && e.action().contains("valley")).findFirst().orElseThrow();
        assertTrue(w.warpTo(back.action()));
        assertEquals("valley", w.mapName());
        // landing tile is directly below the door, never on a warp (no ping-pong)
        assertEquals(labDoor.col(), w.player().col());
        assertEquals(labDoor.row() + 1, w.player().row());
        assertFalse(w.entities().stream().anyMatch(e -> e.kind() == Kind.WARP && e.covers(w.player().col(), w.player().row())));
    }

    @Test
    void walkingOntoTheDoorEmitsAWarpEvent() {
        OverworldWorld w = new OverworldWorld(load("valley"), new Random(1));
        WorldEntity door = w.entities().stream()
                .filter(e -> e.kind() == Kind.WARP && e.action().contains("lab_inner")).findFirst().orElseThrow();
        w.warpTo("warp:valley|" + door.col() + "," + (door.row() + 1) + "|up");
        w.drainEvents();
        for (int i = 0; i < 80; i++) {
            w.update(0.03, Direction.UP, false, false);
        }
        assertTrue(w.drainEvents().stream().anyMatch(ev -> ev.type() == OverworldWorld.EventType.WARP));
    }

    @Test
    void chestsStayOpenAfterLeavingAndReturning() {
        OverworldWorld w = new OverworldWorld(load("valley"), new Random(1));
        WorldEntity chest = w.entities().stream().filter(e -> e.kind() == Kind.CHEST).findFirst().orElseThrow();
        w.warpTo("warp:lab_inner|9,10|up");
        w.warpTo("warp:valley|" + chest.col() + "," + (chest.row() + 1) + "|up");
        assertEquals("item", w.interact().action());
        w.warpTo("warp:lab_inner|9,10|up");
        w.warpTo("warp:valley|" + chest.col() + "," + (chest.row() + 1) + "|up");
        assertTrue(chest.isUsed());
        assertEquals("", w.interact().action(), "an opened chest gives nothing again");
    }

    @Test
    void professorGivesTheStarterOnlyOnce() {
        OverworldWorld w = new OverworldWorld(load("lab_inner"), new Random(1));
        WorldEntity prof = w.entities().stream().filter(e -> e.kind() == Kind.NPC).findFirst().orElseThrow();
        w.placePlayer(prof.col(), prof.row() + 1, Direction.UP);
        assertEquals("starter", w.interact().action());
        assertEquals("", w.interact().action());
        assertTrue(w.starterGiven());
    }

    @Test
    void fountainAndCampfireHealWhenFaced() {
        OverworldWorld w = new OverworldWorld(load("valley"), new Random(1));
        for (WorldEntity e : w.entities()) {
            if (e.kind() == Kind.PROP && e.action().equals("heal")) {
                assertTrue(e.isSolid());
                w.placePlayer(e.col(), e.row() + e.height(), Direction.UP);
                if (w.player().col() == e.col() && w.player().row() == e.row() + e.height()) {
                    assertEquals("heal", w.interact().action());
                }
            }
        }
    }
}
