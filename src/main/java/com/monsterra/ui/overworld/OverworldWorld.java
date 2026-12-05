package com.monsterra.ui.overworld;

import com.monsterra.model.world.Direction;
import com.monsterra.ui.overworld.OverworldMap.MapObject;
import com.monsterra.ui.overworld.WorldEntity.Kind;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/**
 * Grid-based overworld simulation: movement, collision, elevation, ledges,
 * pushable boulders, cuttable bushes, pickups, NPC wandering and wild-grass
 * encounters. Contains no JavaFX code so its rules can be unit-tested.
 */
public final class OverworldWorld {

    public static final double WALK_SPEED = 4.2;
    public static final double RUN_SPEED = 7.5;
    public static final double NPC_SPEED = 2.2;
    public static final double JUMP_SPEED = 3.4;
    public static final double ENCOUNTER_CHANCE = 0.12;
    public static final int ENCOUNTER_GRACE_STEPS = 3;

    public enum EventType { STEP, GRASS_RUSTLE, ENCOUNTER, ZONE_CHANGED, BUMP, PUSH, JUMP, WARP, MAP_CHANGED }

    public record WorldEvent(EventType type, int col, int row, String value) {
    }

    /** Result of pressing the interact key while facing something. */
    public record Interaction(String title, String text, String action, String itemId, int quantity,
                              boolean toastOnly) {
    }

    private static final Map<String, String> ITEM_NAMES = Map.of(
            "potion", "Thuốc hồi phục",
            "capture_ball", "Bóng bắt quái",
            "herb", "Thảo dược",
            "exp_candy", "Kẹo kinh nghiệm",
            "berry", "Quả mọng"
    );

    /** Everything that belongs to one map, kept so chests and NPC state survive warping away and back. */
    private record Level(OverworldMap map, int[][] elevation, List<WorldEntity> entities) {
    }

    private OverworldMap map;
    private int[][] elevation;
    private List<WorldEntity> entities = new ArrayList<>();
    private final Map<String, Level> levels = new HashMap<>();
    private final Function<String, OverworldMap> mapLoader;
    private String mapName;
    private boolean starterGiven;
    private final WorldEntity player;
    private final Random random;
    private final List<WorldEvent> pending = new ArrayList<>();
    private final Deque<Direction> path = new ArrayDeque<>();

    private boolean autoInteractOnArrival;
    private Direction arrivalFacing;
    private boolean autoInteractReady;
    private double turnTimer;
    private double bumpCooldown;
    private int grassSteps;
    private String zone;
    private boolean encountersEnabled = true;

    public OverworldWorld(OverworldMap map, Random random) {
        this(map, random, name -> OverworldMap.loadResource("/data/map/" + name + ".map"));
    }

    /** @param mapLoader resolves a warp target such as {@code lab_inner} to its parsed map */
    public OverworldWorld(OverworldMap map, Random random, Function<String, OverworldMap> mapLoader) {
        this.map = map;
        this.random = random;
        this.mapLoader = mapLoader;
        this.mapName = map.name();
        this.elevation = computeElevation(map);
        int spawnCol = 1;
        int spawnRow = 1;
        Direction spawnDir = Direction.DOWN;
        for (MapObject o : map.objects()) {
            if (o.kind().equals("spawn")) {
                spawnCol = o.col();
                spawnRow = o.row();
                spawnDir = parseDir(o.attr("dir", "down"));
            }
        }
        entities.addAll(buildEntities(map));
        player = new WorldEntity(Kind.PLAYER, "hero", spawnCol, spawnRow, 1, 1);
        player.setFacing(spawnDir);
        zone = map.zoneAt(spawnCol, spawnRow, "");
    }

    private static List<WorldEntity> buildEntities(OverworldMap map) {
        List<WorldEntity> out = new ArrayList<>();
        for (MapObject o : map.objects()) {
            if (!o.kind().equals("spawn")) {
                WorldEntity e = createEntity(o);
                if (e != null) {
                    out.add(e);
                }
            }
        }
        return out;
    }

    /** Name of the map the player is on ({@code valley}, {@code lab_inner}...). */
    public String mapName() {
        return mapName;
    }

    public boolean starterGiven() {
        return starterGiven;
    }

    /**
     * Moves the player to another map. {@code spec} is {@code warp:<map>|<col>,<row>|<dir>}, the action of a
     * warp entity. Returns false if the target cannot be loaded.
     */
    public boolean warpTo(String spec) {
        String body = spec.startsWith("warp:") ? spec.substring(5) : spec;
        String[] parts = body.split("\\|");
        if (parts.length < 2) {
            return false;
        }
        String[] at = parts[1].split(",");
        Level target = levels.get(parts[0]);
        if (target == null) {
            OverworldMap loaded;
            try {
                loaded = mapLoader.apply(parts[0]);
            } catch (RuntimeException ex) {
                return false;
            }
            target = new Level(loaded, computeElevation(loaded), buildEntities(loaded));
        }
        int c = Integer.parseInt(at[0].trim());
        int r = Integer.parseInt(at[1].trim());
        if (!target.map().inBounds(c, r)) {
            return false;
        }
        levels.put(mapName, new Level(map, elevation, entities));
        levels.put(parts[0], target);
        map = target.map();
        elevation = target.elevation();
        entities = target.entities();
        mapName = parts[0];
        path.clear();
        autoInteractOnArrival = false;
        autoInteractReady = false;
        arrivalFacing = null;
        player.teleport(c, r);
        player.setFacing(parts.length > 2 ? parseDir(parts[2]) : Direction.DOWN);
        grassSteps = 0;
        zone = map.zoneAt(c, r, "");
        pending.add(new WorldEvent(EventType.MAP_CHANGED, c, r, mapName));
        pending.add(new WorldEvent(EventType.ZONE_CHANGED, c, r, zone));
        return true;
    }

    private static WorldEntity createEntity(MapObject o) {
        String title = o.attr("title", "");
        String text = o.attr("text", "");
        return switch (o.kind()) {
            case "building" -> new WorldEntity(Kind.BUILDING, o.subtype(), o.col(), o.row(),
                    o.intAttr("w", 3), o.intAttr("h", 2)).withText(title, text).withAction(o.attr("action", ""));
            case "sign" -> new WorldEntity(Kind.SIGN, "", o.col(), o.row(), 1, 1).withText(title, text);
            case "prop" -> new WorldEntity(Kind.PROP, o.subtype(), o.col(), o.row(), o.intAttr("w", 1), o.intAttr("h", 1))
                    .withText(title, text).withAction(o.attr("action", ""))
                    .withSprite(o.attr("sprite", ""), o.attr("anim", ""), o.intAttr("frames", 0),
                            Double.parseDouble(o.attr("fps", "6")));
            case "warp" -> new WorldEntity(Kind.WARP, "", o.col(), o.row(), 1, 1)
                    .withAction("warp:" + o.attr("to", "") + "|" + o.attr("at", "0,0") + "|" + o.attr("dir", "down"));
            case "npc" -> {
                WorldEntity n = new WorldEntity(Kind.NPC, o.subtype(), o.col(), o.row(), 1, 1)
                        .withText(title, text).withAction(o.attr("action", ""))
                        .withWander(o.intAttr("wander", 0));
                n.setFacing(parseDir(o.attr("dir", "down")));
                yield n;
            }
            case "cave" -> new WorldEntity(Kind.CAVE, "", o.col(), o.row(), o.intAttr("w", 2), o.intAttr("h", 2))
                    .withText(title, text).withAction(o.attr("action", ""));
            case "boulder" -> new WorldEntity(Kind.BOULDER, "", o.col(), o.row(), 1, 1).withText("TẢNG ĐÁ LỚN",
                    "Tảng đá nặng trịch nhưng có vẻ trượt được. Bước thẳng vào để đẩy; đá chỉ trượt trên nền cỏ.");
            case "bush" -> new WorldEntity(Kind.BUSH, "", o.col(), o.row(), 1, 1);
            case "chest" -> new WorldEntity(Kind.CHEST, "", o.col(), o.row(), 1, 1)
                    .withText(title.isEmpty() ? "RƯƠNG" : title, "")
                    .withItem(o.attr("item", "potion"), o.intAttr("qty", 1));
            case "berry" -> new WorldEntity(Kind.BERRY, "", o.col(), o.row(), 1, 1)
                    .withText("BỤI QUẢ MỌNG", "").withItem(o.attr("item", "berry"), o.intAttr("qty", 1));
            case "rock" -> new WorldEntity(Kind.ROCK, "", o.col(), o.row(), 1, 1)
                    .withText("HÒN ĐÁ", "Một hòn đá nhỏ nằm chắn giữa lối đi. Không nhúc nhích chút nào.");
            case "fern" -> new WorldEntity(Kind.FERN, "", o.col(), o.row(), 1, 1);
            case "pillar" -> new WorldEntity(Kind.PILLAR, "", o.col(), o.row(), 1, 1)
                    .withText("CỘT ĐÁ CỔ", "Cột đá phủ rêu, khắc hình những quái thú cổ đại đang giao chiến.");
            case "altar" -> new WorldEntity(Kind.ALTAR, "", o.col(), o.row(), o.intAttr("w", 2), o.intAttr("h", 1))
                    .withText(title, text).withAction(o.attr("action", ""));
            case "backdrop" -> new WorldEntity(Kind.BACKDROP, o.subtype(), o.col(), o.row(), 1, 1);
            default -> null;
        };
    }

    static Direction parseDir(String s) {
        return switch (s.toLowerCase()) {
            case "up" -> Direction.UP;
            case "left" -> Direction.LEFT;
            case "right" -> Direction.RIGHT;
            default -> Direction.DOWN;
        };
    }

    private static int[][] computeElevation(OverworldMap map) {
        int[][] e = new int[map.rows()][map.cols()];
        for (int r = 0; r < map.rows(); r++) {
            for (int c = 0; c < map.cols(); c++) {
                Terrain t = map.terrain(c, r);
                e[r][c] = switch (t) {
                    case HIGH, CLIFF, WATERFALL -> 1;
                    case STAIRS -> -1;
                    default -> 0;
                };
            }
        }
        // Bridges take the elevation of the land they connect.
        for (int r = 0; r < map.rows(); r++) {
            for (int c = 0; c < map.cols(); c++) {
                Terrain t = map.terrain(c, r);
                if (!t.isBridge()) {
                    continue;
                }
                int dc = t == Terrain.BRIDGE_H ? 1 : 0;
                int dr = t == Terrain.BRIDGE_V ? 1 : 0;
                e[r][c] = bridgeEnd(map, c, r, -dc, -dr, e);
            }
        }
        return e;
    }

    private static int bridgeEnd(OverworldMap map, int c, int r, int dc, int dr, int[][] e) {
        int cc = c;
        int rr = r;
        while (map.inBounds(cc, rr) && map.terrain(cc, rr).isBridge()) {
            cc += dc;
            rr += dr;
        }
        if (map.inBounds(cc, rr) && map.terrain(cc, rr).walkable()) {
            return Math.max(0, e[rr][cc]);
        }
        return 0;
    }

    // ================================================================= queries

    public OverworldMap map() {
        return map;
    }

    public WorldEntity player() {
        return player;
    }

    public List<WorldEntity> entities() {
        return Collections.unmodifiableList(entities);
    }

    public String zone() {
        return zone;
    }

    public void setEncountersEnabled(boolean enabled) {
        this.encountersEnabled = enabled;
    }

    public int elevationAt(int c, int r) {
        return elevation[r][c];
    }

    public List<WorldEvent> drainEvents() {
        List<WorldEvent> out = new ArrayList<>(pending);
        pending.clear();
        return out;
    }

    public boolean isInTallGrass() {
        return map.terrain(player.col(), player.row()) == Terrain.TALL_GRASS;
    }

    public static String itemName(String id) {
        return ITEM_NAMES.getOrDefault(id, id);
    }

    public WorldEntity solidEntityAt(int c, int r, WorldEntity exclude) {
        for (WorldEntity e : entities) {
            if (e == exclude || !e.isSolid()) {
                continue;
            }
            if (e.covers(c, r) || (e.isMoving() && e.fromCol() == c && e.fromRow() == r)) {
                return e;
            }
        }
        return null;
    }

    public WorldEntity interactiveEntityAt(int c, int r) {
        for (WorldEntity e : entities) {
            if (e.isInteractive() && e.covers(c, r)) {
                return e;
            }
        }
        return null;
    }

    private boolean playerOccupies(int c, int r) {
        return (player.col() == c && player.row() == r)
                || (player.isMoving() && player.fromCol() == c && player.fromRow() == r);
    }

    private boolean elevationCompatible(int fc, int fr, int tc, int tr) {
        int a = elevation[fr][fc];
        int b = elevation[tr][tc];
        return a < 0 || b < 0 || a == b;
    }

    /** Plain walking step check (no ledges, no pushing). */
    public boolean canStep(WorldEntity mover, int fc, int fr, int tc, int tr) {
        if (!map.inBounds(tc, tr)) {
            return false;
        }
        Terrain t = map.terrain(tc, tr);
        if (!t.walkable() || !elevationCompatible(fc, fr, tc, tr)) {
            return false;
        }
        if (solidEntityAt(tc, tr, mover) != null) {
            return false;
        }
        return mover == player || !playerOccupies(tc, tr);
    }

    // ================================================================ updates

    /**
     * Advance the simulation.
     *
     * @param held     direction key currently held (null if none)
     * @param running  run modifier held
     * @param frozen   true while a dialogue or menu is open
     */
    public void update(double dt, Direction held, boolean running, boolean frozen) {
        bumpCooldown = Math.max(0, bumpCooldown - dt);
        for (WorldEntity e : entities) {
            e.advance(dt);
        }
        if (player.advance(dt)) {
            onPlayerArrived();
        }
        if (!frozen) {
            updateNpcs(dt);
            updatePlayerInput(dt, held, running);
        }
    }

    private void updatePlayerInput(double dt, Direction held, boolean running) {
        if (player.isMoving()) {
            return;
        }
        if (held != null) {
            path.clear();
            autoInteractOnArrival = false;
            if (player.facing() != held) {
                player.setFacing(held);
                turnTimer = 0.085;
                return;
            }
            if (turnTimer > 0) {
                turnTimer -= dt;
                return;
            }
            tryMove(held, running);
            return;
        }
        turnTimer = 0;
        if (!path.isEmpty()) {
            Direction next = path.poll();
            player.setFacing(next);
            if (!tryMove(next, running)) {
                path.clear();
                autoInteractOnArrival = false;
            }
        } else if (autoInteractOnArrival) {
            autoInteractOnArrival = false;
            if (arrivalFacing != null) {
                player.setFacing(arrivalFacing);
                arrivalFacing = null;
            }
            autoInteractReady = interactiveEntityAt(facingCol(), facingRow()) != null
                    || promptForFacing() != null;
        }
    }

    /** Attempts one step in a direction. Returns true if the player started moving. */
    boolean tryMove(Direction dir, boolean running) {
        player.setFacing(dir);
        int dc = dx(dir);
        int dr = dy(dir);
        int fc = player.col();
        int fr = player.row();
        int tc = fc + dc;
        int tr = fr + dr;
        double speed = running ? RUN_SPEED : WALK_SPEED;

        if (!map.inBounds(tc, tr)) {
            bump(fc, fr);
            return false;
        }
        WorldEntity blocker = solidEntityAt(tc, tr, player);
        if (blocker != null && blocker.kind() == Kind.BOULDER && !blocker.isMoving()) {
            int bc = tc + dc;
            int br = tr + dr;
            if (canBoulderEnter(blocker, tc, tr, bc, br)) {
                blocker.startMove(bc, br, WALK_SPEED * 0.8, false);
                player.startMove(tc, tr, WALK_SPEED * 0.8, false);
                pending.add(new WorldEvent(EventType.PUSH, bc, br, ""));
                return true;
            }
            bump(tc, tr);
            return false;
        }
        Terrain target = map.terrain(tc, tr);
        if (target == Terrain.LEDGE) {
            int lc = tc + dc;
            int lr = tr + dr;
            if (dir == Direction.DOWN && map.inBounds(lc, lr) && map.terrain(lc, lr).walkable()
                    && solidEntityAt(lc, lr, player) == null && elevation[lr][lc] <= 0) {
                player.startMove(lc, lr, JUMP_SPEED * 2, true);
                pending.add(new WorldEvent(EventType.JUMP, lc, lr, ""));
                return true;
            }
            bump(tc, tr);
            return false;
        }
        if (!canStep(player, fc, fr, tc, tr)) {
            bump(tc, tr);
            return false;
        }
        player.startMove(tc, tr, speed, false);
        return true;
    }

    private boolean canBoulderEnter(WorldEntity boulder, int fc, int fr, int tc, int tr) {
        if (!map.inBounds(tc, tr)) {
            return false;
        }
        return map.terrain(tc, tr).boulderCanRestOn()
                && elevationCompatible(fc, fr, tc, tr)
                && solidEntityAt(tc, tr, boulder) == null;
    }

    private void bump(int c, int r) {
        if (bumpCooldown <= 0) {
            pending.add(new WorldEvent(EventType.BUMP, c, r, ""));
            bumpCooldown = 0.25;
        }
    }

    private void onPlayerArrived() {
        int c = player.col();
        int r = player.row();
        pending.add(new WorldEvent(EventType.STEP, c, r, ""));
        for (WorldEntity e : entities) {
            if (e.kind() == Kind.WARP && e.covers(c, r)) {
                path.clear();
                autoInteractOnArrival = false;
                pending.add(new WorldEvent(EventType.WARP, c, r, e.action()));
                return;
            }
        }
        String newZone = map.zoneAt(c, r, zone);
        if (!newZone.equals(zone)) {
            zone = newZone;
            pending.add(new WorldEvent(EventType.ZONE_CHANGED, c, r, newZone));
        }
        if (map.terrain(c, r) == Terrain.TALL_GRASS) {
            pending.add(new WorldEvent(EventType.GRASS_RUSTLE, c, r, ""));
            grassSteps++;
            if (encountersEnabled && grassSteps >= ENCOUNTER_GRACE_STEPS
                    && random.nextDouble() < ENCOUNTER_CHANCE) {
                grassSteps = 0;
                path.clear();
                autoInteractOnArrival = false;
                pending.add(new WorldEvent(EventType.ENCOUNTER, c, r, map.encounterAreaAt(c, r)));
            }
        }
    }

    private void updateNpcs(double dt) {
        for (WorldEntity npc : entities) {
            if (npc.kind() != Kind.NPC || npc.wanderRadius() <= 0 || npc.isMoving()) {
                continue;
            }
            npc.setWanderTimer(npc.wanderTimer() - dt);
            if (npc.wanderTimer() > 0) {
                continue;
            }
            npc.setWanderTimer(1.6 + random.nextDouble() * 2.4);
            Direction d = Direction.values()[random.nextInt(4)];
            npc.setFacing(d);
            int tc = npc.col() + dx(d);
            int tr = npc.row() + dy(d);
            boolean inRange = Math.abs(tc - npc.homeCol()) <= npc.wanderRadius()
                    && Math.abs(tr - npc.homeRow()) <= npc.wanderRadius();
            if (inRange && canStep(npc, npc.col(), npc.row(), tc, tr)) {
                npc.startMove(tc, tr, NPC_SPEED, false);
            }
        }
    }

    // ============================================================ interaction

    public int facingCol() {
        return player.col() + dx(player.facing());
    }

    public int facingRow() {
        return player.row() + dy(player.facing());
    }

    /** Short HUD prompt for whatever the player is facing, or null. */
    public String promptForFacing() {
        if (player.isMoving()) {
            return null;
        }
        int c = facingCol();
        int r = facingRow();
        if (!map.inBounds(c, r)) {
            return null;
        }
        WorldEntity e = interactiveEntityAt(c, r);
        if (e != null) {
            return switch (e.kind()) {
                case SIGN -> "[E] Đọc biển";
                case NPC -> e.action().equals("shop") ? "[E] Giao dịch" : "[E] Nói chuyện";
                case WARP -> "[E] Đi vào";
                case PROP -> e.action().equals("heal") ? "[E] Hồi phục đội hình" : "[E] Xem";
                case BUILDING -> switch (e.action()) {
                    case "heal" -> "[E] Hồi phục đội hình";
                    case "shop" -> "[E] Vào cửa hàng";
                    default -> "[E] Gõ cửa";
                };
                case CHEST -> e.isUsed() ? "[E] Xem rương" : "[E] Mở rương";
                case BERRY -> e.isUsed() ? "[E] Xem bụi cây" : "[E] Hái quả";
                case BUSH -> e.isUsed() ? null : "[E] Chặt bụi cây";
                case BOULDER -> "Bước tới để đẩy tảng đá";
                case CAVE -> "[E] Vào hang";
                case ALTAR -> "[E] Chạm vào bệ đá";
                default -> "[E] Xem";
            };
        }
        Terrain t = map.terrain(c, r);
        if (t == Terrain.WATER) {
            return "[E] Nhìn mặt nước";
        }
        if (t == Terrain.WATERFALL) {
            return "[E] Ngắm thác nước";
        }
        return null;
    }

    /** Interacts with what the player faces. Returns null if there is nothing. */
    public Interaction interact() {
        if (player.isMoving()) {
            return null;
        }
        int c = facingCol();
        int r = facingRow();
        if (!map.inBounds(c, r)) {
            return null;
        }
        WorldEntity e = interactiveEntityAt(c, r);
        if (e == null) {
            Terrain t = map.terrain(c, r);
            if (t == Terrain.WATER) {
                return new Interaction("MẶT NƯỚC", "Nước trong vắt, thấy rõ cả đàn cá nhỏ. Có thể đi qua bằng những cây cầu gỗ.",
                        "", "", 0, false);
            }
            if (t == Terrain.WATERFALL) {
                return new Interaction("THÁC NƯỚC", "Thác nước đổ ầm ầm từ vách đá đỏ, hơi nước mát lạnh phả vào mặt.",
                        "", "", 0, false);
            }
            return null;
        }
        switch (e.kind()) {
            case NPC -> {
                e.setFacing(opposite(player.facing()));
                e.setWanderTimer(3.0);
                if (e.action().equals("starter")) {
                    if (starterGiven) {
                        return new Interaction(e.title(), "Giáo sư: Hãy chăm sóc đồng đội của cháu thật tốt nhé. "
                                + "Thung lũng này còn nhiều điều bất ngờ lắm!", "", "", 0, false);
                    }
                    starterGiven = true;
                    e.markUsed();
                    return new Interaction(e.title(), e.text(), "starter", "", 0, false);
                }
                return new Interaction(e.title(), e.text(), e.action(), "", 0, false);
            }
            case WARP -> {
                return new Interaction("", "", e.action(), "", 0, true);
            }
            case CHEST -> {
                if (e.isUsed()) {
                    return new Interaction(e.title(), "Rương đã trống rỗng.", "", "", 0, false);
                }
                e.markUsed();
                return new Interaction(e.title(), "Bạn nhận được " + e.quantity() + "× " + itemName(e.itemId()) + "!",
                        "item", e.itemId(), e.quantity(), false);
            }
            case BERRY -> {
                if (e.isUsed()) {
                    return new Interaction(e.title(), "Bụi cây chưa ra quả mới. Hãy quay lại sau.", "", "", 0, false);
                }
                e.markUsed();
                return new Interaction(e.title(), "Bạn hái được " + e.quantity() + "× " + itemName(e.itemId()) + "!",
                        "item", e.itemId(), e.quantity(), false);
            }
            case BUSH -> {
                if (e.isUsed()) {
                    return null;
                }
                e.markUsed();
                e.startEffect(0.3);
                return new Interaction("", "Bạn chặt bụi cây chắn đường!", "cut", "", 0, true);
            }
            case ALTAR -> {
                e.startEffect(1.2);
                return new Interaction(e.title(), e.text(), e.action(), "", 0, false);
            }
            default -> {
                return new Interaction(e.title(), e.text(), e.action(), "", 0, false);
            }
        }
    }

    /** Set by mouse navigation: true once the player reached a clicked object. */
    public boolean consumeAutoInteract() {
        boolean v = autoInteractReady;
        autoInteractReady = false;
        return v;
    }

    // ========================================================== mouse travel

    /**
     * Plans a walking route to a tile (or next to an object on it) and starts
     * following it. Returns false if the tile cannot be reached.
     */
    public boolean travelTo(int tc, int tr) {
        if (!map.inBounds(tc, tr)) {
            return false;
        }
        WorldEntity target = interactiveEntityAt(tc, tr);
        boolean blockedTarget = target != null && target.isSolid()
                || !map.terrain(tc, tr).walkable();
        int sc = player.col();
        int sr = player.row();
        int cols = map.cols();
        int rows = map.rows();
        int[] prev = new int[cols * rows];
        java.util.Arrays.fill(prev, -2);
        Deque<Integer> queue = new ArrayDeque<>();
        int start = sr * cols + sc;
        prev[start] = -1;
        queue.add(start);
        int goal = -1;
        while (!queue.isEmpty()) {
            int cur = queue.poll();
            int cc = cur % cols;
            int cr = cur / cols;
            boolean reached = blockedTarget
                    ? Math.abs(cc - tc) + Math.abs(cr - tr) == 1
                    : cc == tc && cr == tr;
            if (reached) {
                goal = cur;
                break;
            }
            for (Direction d : Direction.values()) {
                int nc = cc + dx(d);
                int nr = cr + dy(d);
                if (!map.inBounds(nc, nr)) {
                    continue;
                }
                int idx = nr * cols + nc;
                if (prev[idx] != -2 || !canStep(player, cc, cr, nc, nr)) {
                    continue;
                }
                prev[idx] = cur;
                queue.add(idx);
            }
        }
        if (goal < 0) {
            return false;
        }
        Deque<Direction> route = new ArrayDeque<>();
        int cur = goal;
        while (prev[cur] >= 0) {
            int p = prev[cur];
            route.addFirst(dirBetween(p % cols, p / cols, cur % cols, cur / cols));
            cur = p;
        }
        if (blockedTarget) {
            arrivalFacing = dirBetween(goal % cols, goal / cols, tc, tr);
            autoInteractOnArrival = true;
        } else {
            arrivalFacing = null;
            autoInteractOnArrival = false;
        }
        path.clear();
        path.addAll(route);
        return true;
    }

    public boolean hasRoute() {
        return !path.isEmpty();
    }

    // ================================================================= helpers

    static int dx(Direction d) {
        return d == Direction.LEFT ? -1 : d == Direction.RIGHT ? 1 : 0;
    }

    static int dy(Direction d) {
        return d == Direction.UP ? -1 : d == Direction.DOWN ? 1 : 0;
    }

    static Direction opposite(Direction d) {
        return switch (d) {
            case UP -> Direction.DOWN;
            case DOWN -> Direction.UP;
            case LEFT -> Direction.RIGHT;
            case RIGHT -> Direction.LEFT;
        };
    }

    private static Direction dirBetween(int fc, int fr, int tc, int tr) {
        if (tc > fc) {
            return Direction.RIGHT;
        }
        if (tc < fc) {
            return Direction.LEFT;
        }
        return tr > fr ? Direction.DOWN : Direction.UP;
    }

    /** Places the player directly (used when restoring a saved position). */
    public void placePlayer(int c, int r, Direction facing) {
        if (map.inBounds(c, r) && map.terrain(c, r).walkable()) {
            player.teleport(c, r);
            player.setFacing(facing);
            zone = map.zoneAt(c, r, zone);
        }
    }
}
