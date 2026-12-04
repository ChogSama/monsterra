package com.monsterra.ui.overworld;

import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.overworld.WorldEntity.Kind;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Draws the overworld from PNG sprites in {@code media/image/overworld/valley/}
 * with nearest-neighbour scaling at an integer zoom. Water, paths, plaza and
 * plateau tops use 80x64 blob autotiles; cliff faces pick end/middle variants
 * from their neighbours.
 */
public final class OverworldRenderer {

    private static final int T = OverworldMap.TILE;
    private static final String ROOT = "/media/image/overworld/valley/";
    private static final int WATERFALL_FRAMES = 5;
    private static final int FOAM_FRAMES = 3;

    /** Static scenery generated from terrain (trees, jungle, fences). */
    private record Decor(String key, double x, double bottom) {
    }

    private record Drawable(Image image, double x, double y, double sortY, boolean player) {
    }

    /** Frame lists of animated atlas tiles (water, waterfalls): gid -> frame gids + frames per second. */
    private record TileAnim(int[] frames, double fps) {
    }

    private static final int ATLAS_COLS = 16;

    /** Single-tile images cut from the atlas: drawing a sub-rectangle of a big image bleeds neighbouring cells. */
    private final Map<String, Image> tileImages = new HashMap<>();

    private final OverworldWorld world;
    private OverworldMap map;
    private final Map<String, Map<Integer, TileAnim>> animCache = new HashMap<>();
    private final List<Decor> decor = new ArrayList<>();
    private final Map<Long, Double> rustle = new HashMap<>();

    private int zoom = 3;
    private double camX;
    private double camY;
    /** Camera in whole screen pixels: every tile lands on the same pixel grid, so no seams appear between tiles. */
    private long camPxX;
    private long camPxY;

    public OverworldRenderer(OverworldWorld world) {
        this.world = world;
        useMap(world.map());
    }

    private void useMap(OverworldMap next) {
        map = next;
        decor.clear();
        rustle.clear();
        if (!map.isLayered()) {
            buildDecor();
        }
    }

    private Image img(String key) {
        String root = map.isLayered() ? map.spritesBase() : ROOT;
        return IconFactory.load(root + key + ".png");
    }

    private Map<Integer, TileAnim> animsFor(String tileset) {
        return animCache.computeIfAbsent(tileset, ts -> {
            Map<Integer, TileAnim> out = new HashMap<>();
            String path = ts.endsWith(".png") ? ts.substring(0, ts.length() - 4) + ".anim" : ts + ".anim";
            try (InputStream in = OverworldRenderer.class.getResourceAsStream(path)) {
                if (in == null) {
                    return out;
                }
                BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.strip();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] p = line.split("\\s+");
                    int[] frames = new int[p.length - 2];
                    for (int i = 0; i < frames.length; i++) {
                        frames[i] = Integer.parseInt(p[i + 1]);
                    }
                    out.put(Integer.parseInt(p[0]), new TileAnim(frames, Integer.parseInt(p[p.length - 1]) / 100.0));
                }
            } catch (Exception e) {
                throw new IllegalStateException("Bad tile animation file " + path, e);
            }
            return out;
        });
    }

    private static int hash(int c, int r) {
        int h = c * 73856093 ^ r * 19349663;
        h ^= (h >>> 13);
        h *= 0x5bd1e995;
        return (h ^ (h >>> 15)) & 0x7fffffff;
    }

    private void buildDecor() {
        for (int r = 0; r < map.rows(); r++) {
            for (int c = 0; c < map.cols(); c++) {
                Terrain t = map.terrain(c, r);
                int h = hash(c, r);
                double cx = c * T + T / 2.0;
                double bottom = (r + 1) * T;
                switch (t) {
                    case PALM -> decor.add(new Decor("props/palm_" + (h % 3), cx, bottom));
                    case TREE -> decor.add(new Decor("props/jungle_tree_" + (h % 3), cx, bottom));
                    case FENCE -> decor.add(new Decor("props/fence", cx, bottom));
                    case JUNGLE -> {
                        boolean edge = !isJungle(c - 1, r) || !isJungle(c + 1, r)
                                || !isJungle(c, r - 1) || !isJungle(c, r + 1);
                        if (openWithin(c, r - 1) || openWithin(c, r - 2) || openWithin(c - 1, r - 1)
                                || openWithin(c + 1, r - 1)) {
                            // Keep paths and characters north of this cell visible: low undergrowth only.
                            decor.add(new Decor("props/shrub_" + (h % 2), cx, bottom));
                        } else if (edge || (c + r) % 2 == 0) {
                            String key = (h % 4 == 0) ? "props/palm_" + (h % 3) : "props/jungle_tree_" + (h % 3);
                            double jx = (h % 7) - 3;
                            double jy = ((h / 7) % 5) - 2;
                            decor.add(new Decor(key, cx + jx, bottom + jy));
                        } else {
                            decor.add(new Decor("props/fern", cx, bottom));
                        }
                    }
                    default -> {
                    }
                }
            }
        }
    }

    /** True if the tile is open ground a character can stand on (not jungle or a wall). */
    private boolean openWithin(int c, int r) {
        return map.inBounds(c, r) && map.terrain(c, r).walkable();
    }

    private boolean isJungle(int c, int r) {
        return !map.inBounds(c, r) || map.terrain(c, r) == Terrain.JUNGLE;
    }

    public void setZoom(int zoom) {
        this.zoom = Math.max(1, zoom);
    }

    public int zoom() {
        return zoom;
    }

    public void markRustle(int c, int r) {
        rustle.put(((long) c << 32) | r, 0.28);
    }

    /** Converts a screen point to tile coordinates using the last frame's camera. */
    public int[] screenToTile(double sx, double sy) {
        double wx = camX + sx / zoom;
        double wy = camY + sy / zoom;
        return new int[]{(int) Math.floor(wx / T), (int) Math.floor(wy / T)};
    }

    public void render(GraphicsContext gc, double viewW, double viewH, double time, double dt,
                       boolean animate, double alertTimer) {
        gc.setImageSmoothing(false);
        if (world.map() != map) {
            useMap(world.map());
        }
        rustle.replaceAll((k, v) -> v - dt);
        rustle.values().removeIf(v -> v <= 0);

        WorldEntity player = world.player();
        double worldW = map.cols() * T;
        double worldH = map.rows() * T;
        double srcW = viewW / zoom;
        double srcH = viewH / zoom;
        double px = player.renderCol() * T + T / 2.0;
        double py = player.renderRow() * T + T / 2.0;
        camX = srcW >= worldW ? (worldW - srcW) / 2 : clamp(px - srcW / 2, 0, worldW - srcW);
        camY = srcH >= worldH ? (worldH - srcH) / 2 : clamp(py - srcH / 2, 0, worldH - srcH);
        camPxX = Math.round(camX * zoom);
        camPxY = Math.round(camY * zoom);
        camX = camPxX / (double) zoom;
        camY = camPxY / (double) zoom;

        gc.setFill(Color.web(map.isLayered() ? "#14141c" : "#8bc9f0"));
        gc.fillRect(0, 0, viewW, viewH);

        int frame = animate ? (int) (time * 8) : 0;
        int c0 = Math.max(0, (int) Math.floor(camX / T));
        int r0 = Math.max(0, (int) Math.floor(camY / T));
        int c1 = Math.min(map.cols() - 1, (int) Math.floor((camX + srcW) / T));
        int r1 = Math.min(map.rows() - 1, (int) Math.floor((camY + srcH) / T));

        if (map.isLayered()) {
            renderLayered(gc, srcW, srcH, time, alertTimer, c0, r0, c1, r1);
            return;
        }
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                drawGround(gc, c, r, frame);
            }
        }

        // Distant peaks, then volcanoes, behind everything on the ground.
        for (WorldEntity e : world.entities()) {
            if (e.kind() == Kind.BACKDROP && e.variant().startsWith("peak")) {
                drawBackdrop(gc, e);
            }
        }
        for (WorldEntity e : world.entities()) {
            if (e.kind() == Kind.BACKDROP && !e.variant().startsWith("peak")) {
                drawBackdrop(gc, e);
            }
        }

        double margin = 3 * T;
        List<Drawable> drawables = new ArrayList<>();
        for (Decor d : decor) {
            if (d.x() < camX - margin || d.x() > camX + srcW + margin
                    || d.bottom() < camY - T || d.bottom() > camY + srcH + margin * 2) {
                continue;
            }
            Image im = img(d.key());
            drawables.add(new Drawable(im, d.x() - im.getWidth() / 2, d.bottom() - im.getHeight(), d.bottom(), false));
        }
        Image shadow = img("chars/shadow");
        for (WorldEntity e : world.entities()) {
            if (e.kind() == Kind.BACKDROP || e.isRemoved()) {
                continue;
            }
            addEntity(drawables, e, shadow);
        }
        addEntity(drawables, player, shadow);
        drawables.sort(Comparator.comparingDouble(Drawable::sortY));

        for (Drawable d : drawables) {
            if (d.x() + d.image().getWidth() < camX || d.x() > camX + srcW
                    || d.y() + d.image().getHeight() < camY || d.y() > camY + srcH) {
                continue;
            }
            blit(gc, d.image(), d.x(), d.y());
            if (d.player()) {
                drawGrassOverPlayer(gc, player);
            }
        }

        if (alertTimer > 0) {
            Image bubble = img("chars/emote_alert");
            double bx = player.renderCol() * T + (T - bubble.getWidth()) / 2;
            double figure = img(player.spriteKey()).getHeight();
            double by = (player.renderRow() + 1) * T - 1 - figure - bubble.getHeight() + 1;
            blit(gc, bubble, bx, by);
        }
    }

    // ------------------------------------------------------- layered tile maps

    private void renderLayered(GraphicsContext gc, double srcW, double srcH, double time, double alertTimer,
                               int c0, int r0, int c1, int r1) {
        Image atlas = IconFactory.load(map.tileset());
        Map<Integer, TileAnim> anims = animsFor(map.tileset());
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                drawTile(gc, atlas, anims, map.groundGid(c, r), c, r, time);
                drawTile(gc, atlas, anims, map.decorationGid(c, r), c, r, time);
            }
        }
        WorldEntity player = world.player();
        Image shadow = img("chars/shadow");
        List<Drawable> drawables = new ArrayList<>();
        for (WorldEntity e : world.entities()) {
            if (e.isRemoved() || e.kind() == Kind.WARP) {
                continue;
            }
            addEntity(drawables, e, shadow, time);
        }
        addEntity(drawables, player, shadow, time);
        drawables.sort(Comparator.comparingDouble(Drawable::sortY));
        for (Drawable d : drawables) {
            if (d.x() + d.image().getWidth() < camX || d.x() > camX + srcW
                    || d.y() + d.image().getHeight() < camY || d.y() > camY + srcH) {
                continue;
            }
            blit(gc, d.image(), d.x(), d.y());
            if (d.player()) {
                drawGrassBlades(gc, atlas, anims, player, time);
            }
        }
        // roofs, tree crowns and other overhead tiles hide whatever walks behind them
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                drawTile(gc, atlas, anims, map.overheadGid(c, r), c, r, time);
            }
        }
        if (alertTimer > 0) {
            Image bubble = img("chars/emote_alert");
            double bx = player.renderCol() * T + (T - bubble.getWidth()) / 2;
            double figure = img(player.spriteKey()).getHeight();
            double by = (player.renderRow() + 1) * T - 1 - figure - bubble.getHeight() + 1;
            blit(gc, bubble, bx, by);
        }
    }

    private void drawTile(GraphicsContext gc, Image atlas, Map<Integer, TileAnim> anims, int gid, int c, int r,
                          double time) {
        if (gid <= 0) {
            return;
        }
        TileAnim a = anims.get(gid);
        int g = a == null ? gid : a.frames()[(int) (time * a.fps()) % a.frames().length];
        blit(gc, tileImage(atlas, g, 0, T), c * T, r * T);
    }

    private Image tileImage(Image atlas, int gid, int yOffset, int height) {
        String key = map.tileset() + "#" + gid + "#" + yOffset + "#" + height;
        return tileImages.computeIfAbsent(key, k -> new WritableImage(atlas.getPixelReader(),
                ((gid - 1) % ATLAS_COLS) * T, ((gid - 1) / ATLAS_COLS) * T + yOffset, T, height));
    }

    /**
     * Draws the animated front clumps (anim key -1) over the player's legs and lower body while standing in tall
     * grass. Only the bottom {@value #GRASS_COVER} px of the cell are used, so the head and chest stay visible.
     */
    private static final int GRASS_COVER = 10;

    private void drawGrassBlades(GraphicsContext gc, Image atlas, Map<Integer, TileAnim> anims, WorldEntity player,
                                 double time) {
        TileAnim a = anims.get(-1);
        if (a == null || player.isJumping()) {
            return;
        }
        int c = (int) Math.floor(player.renderCol() + 0.5);
        int r = (int) Math.floor(player.renderRow() + 0.99);
        if (!map.inBounds(c, r) || map.terrain(c, r) != Terrain.TALL_GRASS) {
            return;
        }
        int g = a.frames()[(int) (time * a.fps()) % a.frames().length];
        if (g > 0) {
            blit(gc, tileImage(atlas, g, T - GRASS_COVER, GRASS_COVER), c * T, r * T + T - GRASS_COVER);
        }
    }

    private static double playerSortY(WorldEntity e) {
        return (e.renderRow() + 1) * T - 0.5;
    }

    private void addEntity(List<Drawable> out, WorldEntity e, Image shadow) {
        addEntity(out, e, shadow, 0);
    }

    private void addEntity(List<Drawable> out, WorldEntity e, Image shadow, double time) {
        String key = e.spriteKey(time);
        if (key.isEmpty()) {
            return;
        }
        Image im = img(key);
        double baseX = e.renderCol() * T;
        double bottom = (e.renderRow() + e.height()) * T;
        switch (e.kind()) {
            case PLAYER, NPC -> {
                double footY = (e.renderRow() + 1) * T - 1;
                out.add(new Drawable(shadow, baseX + 2, footY - 3, playerSortY(e) - 0.2, false));
                out.add(new Drawable(im, baseX, footY - im.getHeight() + e.jumpOffset(), playerSortY(e),
                        e.kind() == Kind.PLAYER));
            }
            case BUILDING, ALTAR, CAVE, PROP -> {
                double fx = baseX + (e.width() * T - im.getWidth()) / 2.0;
                out.add(new Drawable(im, fx, bottom - im.getHeight(), bottom, false));
            }
            default -> {
                double fx = baseX + (T - im.getWidth()) / 2.0;
                out.add(new Drawable(im, fx, (e.renderRow() + 1) * T - im.getHeight(), (e.renderRow() + 1) * T, false));
            }
        }
    }

    private void drawGrassOverPlayer(GraphicsContext gc, WorldEntity player) {
        if (player.isJumping()) {
            return;
        }
        Image overlay = img("tiles/tallgrass_overlay");
        int[][] cells = {{player.col(), player.row()}, {player.fromCol(), player.fromRow()}};
        for (int[] cell : cells) {
            if (map.inBounds(cell[0], cell[1]) && map.terrain(cell[0], cell[1]) == Terrain.TALL_GRASS) {
                blit(gc, overlay, cell[0] * T, cell[1] * T);
            }
        }
    }

    private void drawBackdrop(GraphicsContext gc, WorldEntity e) {
        Image im = img(e.spriteKey());
        double x = e.col() * T;
        double y = (e.row() + 1) * T - im.getHeight();
        blit(gc, im, x, y);
    }

    // ------------------------------------------------------------- terrain

    private void drawGround(GraphicsContext gc, int c, int r, int frame) {
        Terrain t = map.terrain(c, r);
        int h = hash(c, r);
        double x = c * T;
        double y = r * T;
        switch (t) {
            case SKY -> blit(gc, img("tiles/sky_" + (h % 9 == 0 && r < 2 ? 1 : 0)), x, y);
            case MOUNTAIN -> blit(gc, img("tiles/mountain_rock"), x, y);
            case JUNGLE -> blit(gc, img("tiles/jungle_floor"), x, y);
            case RUINS_FLOOR -> blit(gc, img("tiles/ruins_floor_" + (h % 5 == 0 ? 1 : 0)), x, y);
            case RUINS_WALL -> blit(gc, img("tiles/ruins_wall"), x, y);
            case CLIFF -> drawFace(gc, c, r, x, y);
            case STAIRS -> {
                boolean top = !isFace(c, r - 1);
                boolean bottom = !isFace(c, r + 1);
                blit(gc, img("tiles/stairs_" + (top ? 0 : bottom ? 2 : 1)), x, y);
            }
            case WATERFALL -> {
                drawFace(gc, c, r, x, y);
                boolean top = !map.inBounds(c, r - 1) || map.terrain(c, r - 1) != Terrain.WATERFALL;
                blit(gc, img("tiles/waterfall_" + (top ? "top_" : "") + frame % WATERFALL_FRAMES), x, y);
            }
            case TALL_GRASS -> {
                Double left = rustle.get(((long) c << 32) | r);
                blit(gc, img("tiles/tallgrass_" + (left != null ? 1 : 0)), x, y);
            }
            case FLOWERS -> blit(gc, img("tiles/flowers_" + (h % 3)), x, y);
            case LEDGE -> blit(gc, img("tiles/ledge"), x, y);
            default -> blit(gc, img("tiles/grass_" + grassVariant(h)), x, y);
        }
        switch (t) {
            case HIGH -> drawBlob(gc, img("tiles/high_blob"), c, r, x, y,
                    n -> n == Terrain.HIGH || n.isFace() || n == Terrain.MOUNTAIN
                            || n == Terrain.WATER || n.isBridge() || n == Terrain.JUNGLE);
            case PATH -> drawBlob(gc, img("tiles/path_blob"), c, r, x, y,
                    n -> n == Terrain.PATH || n.isBridge() || n == Terrain.STAIRS);
            case COBBLE -> drawBlob(gc, img("tiles/cobble_blob"), c, r, x, y, n -> n == Terrain.COBBLE);
            case WATER, BRIDGE_H, BRIDGE_V -> {
                drawBlob(gc, img("tiles/water_blob"), c, r, x, y,
                        n -> n == Terrain.WATER || n.isBridge() || n == Terrain.WATERFALL);
                if (map.inBounds(c, r - 1) && map.terrain(c, r - 1) == Terrain.WATERFALL) {
                    blit(gc, img("tiles/foam_" + frame % FOAM_FRAMES), x, y);
                }
                if (t == Terrain.BRIDGE_H) {
                    blit(gc, img("tiles/bridge_h"), x, y);
                } else if (t == Terrain.BRIDGE_V) {
                    blit(gc, img("tiles/bridge_v"), x, y);
                }
            }
            default -> {
            }
        }
    }

    private static int grassVariant(int h) {
        int v = h % 10;
        return v < 5 ? 0 : v < 7 ? 1 : v < 9 ? 3 : 2;
    }

    private boolean isFace(int c, int r) {
        return map.inBounds(c, r) && map.terrain(c, r).isFace();
    }

    private void drawFace(GraphicsContext gc, int c, int r, double x, double y) {
        boolean left = !isFace(c - 1, r);
        boolean right = !isFace(c + 1, r);
        boolean top = !isFace(c, r - 1);
        boolean bottom = !isFace(c, r + 1);
        int vx = left && !right ? 0 : right && !left ? 2 : 1;
        int vy = top ? 0 : bottom ? 2 : 1;
        Image sheet = img("tiles/cliff_face");
        blitPart(gc, sheet, vx * T, vy * T, T, T, x, y);
    }

    /**
     * Draws one cell from an 80x64 blob sheet (see tools/sprites/import_ninja_adventure.py):
     * the whole 16x16 piece is chosen from the 4 orthogonal neighbours, then inner corners are
     * patched in 8x8 quadrants where a diagonal neighbour differs.
     */
    private void drawBlob(GraphicsContext gc, Image sheet, int c, int r, double x, double y,
                          Predicate<Terrain> same) {
        boolean left = sameAt(c - 1, r, same);
        boolean right = sameAt(c + 1, r, same);
        boolean up = sameAt(c, r - 1, same);
        boolean down = sameAt(c, r + 1, same);
        int col = left && right ? 1 : right ? 0 : left ? 2 : -1;
        int row = up && down ? 1 : down ? 0 : up ? 2 : -1;
        int tx;
        int ty;
        if (col < 0 && row < 0) {
            tx = 3;
            ty = 3;
        } else if (col < 0) {
            tx = 3;
            ty = row;
        } else if (row < 0) {
            tx = col;
            ty = 3;
        } else {
            tx = col;
            ty = row;
        }
        blitPart(gc, sheet, tx * T, ty * T, T, T, x, y);
        // inner corners: both orthogonal neighbours present but the diagonal is not
        boolean[][] corner = {
                {up && left && !sameAt(c - 1, r - 1, same), up && right && !sameAt(c + 1, r - 1, same)},
                {down && left && !sameAt(c - 1, r + 1, same), down && right && !sameAt(c + 1, r + 1, same)}
        };
        for (int qy = 0; qy < 2; qy++) {
            for (int qx = 0; qx < 2; qx++) {
                if (corner[qy][qx]) {
                    blitPart(gc, sheet, 4 * T + qx * 8, qy * 8, 8, 8, x + qx * 8, y + qy * 8);
                }
            }
        }
    }

    private boolean sameAt(int c, int r, Predicate<Terrain> same) {
        return !map.inBounds(c, r) || same.test(map.terrain(c, r));
    }

    // ------------------------------------------------------------- blitting

    private void blit(GraphicsContext gc, Image im, double wx, double wy) {
        blitPart(gc, im, 0, 0, im.getWidth(), im.getHeight(), wx, wy);
    }

    private void blitPart(GraphicsContext gc, Image im, double sx, double sy, double sw, double sh,
                          double wx, double wy) {
        double dx = Math.round(wx * zoom) - camPxX;
        double dy = Math.round(wy * zoom) - camPxY;
        gc.drawImage(im, sx, sy, sw, sh, dx, dy, sw * zoom, sh * zoom);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
