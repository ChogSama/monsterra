package com.monsterra.ui.overworld;

import com.monsterra.model.world.Direction;

/**
 * Anything placed on the overworld grid: buildings, signs, NPCs, obstacles, pickups
 * and the player. Holds only presentation-independent state; the renderer maps
 * {@link #spriteKey()} to a PNG sprite.
 */
public final class WorldEntity {

    public enum Kind {
        PLAYER, NPC, BUILDING, SIGN, BOULDER, BUSH, CHEST, BERRY, ROCK, FERN, PILLAR, ALTAR, CAVE, BACKDROP,
        /** Decorative or interactive scenery with its own sprite (fountain, campfire, logs...). */
        PROP,
        /** Walk-on or interact trigger that moves the player to another map. */
        WARP
    }

    private final Kind kind;
    private final String variant;
    private int col;
    private int row;
    private final int width;
    private final int height;
    private String title = "";
    private String text = "";
    private String action = "";
    private String itemId = "";
    private int quantity = 1;
    private String sprite = "";
    private String animPrefix = "";
    private int animFrames;
    private double animFps = 6;

    private Direction facing = Direction.DOWN;
    private boolean used;
    private boolean removed;
    private double effectTimer;

    // Smooth grid movement
    private int fromCol;
    private int fromRow;
    private double moveProgress = 1.0;
    private double moveSpeed = 4.0;
    private boolean jumping;

    // NPC wandering
    private int homeCol;
    private int homeRow;
    private int wanderRadius;
    private double wanderTimer;

    public WorldEntity(Kind kind, String variant, int col, int row, int width, int height) {
        this.kind = kind;
        this.variant = variant == null ? "" : variant;
        this.col = col;
        this.row = row;
        this.fromCol = col;
        this.fromRow = row;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.homeCol = col;
        this.homeRow = row;
    }

    public Kind kind() {
        return kind;
    }

    public String variant() {
        return variant;
    }

    public int col() {
        return col;
    }

    public int row() {
        return row;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean covers(int c, int r) {
        return !removed && c >= col && c < col + width && r >= row && r < row + height;
    }

    /** True when the entity blocks movement on its footprint. */
    public boolean isSolid() {
        if (removed) {
            return false;
        }
        return switch (kind) {
            case BACKDROP, FERN, WARP -> false;
            default -> true;
        };
    }

    public boolean isInteractive() {
        if (kind == Kind.PROP) {
            return !removed && (!title.isEmpty() || !text.isEmpty() || !action.isEmpty());
        }
        return !removed && kind != Kind.BACKDROP && kind != Kind.FERN && kind != Kind.PLAYER;
    }

    /** Sprite key for the current animation clock, or "" when the entity draws nothing. */
    public String spriteKey(double time) {
        if (kind == Kind.PROP) {
            if (animFrames > 1 && !animPrefix.isEmpty()) {
                return animPrefix + ((int) (time * animFps) % animFrames);
            }
            return sprite;
        }
        if (kind == Kind.WARP) {
            return "";
        }
        return spriteKey();
    }

    /** Sprite key relative to {@code media/image/overworld/valley/}. */
    public String spriteKey() {
        return switch (kind) {
            case PLAYER -> "chars/hero_" + dirName(facing) + "_" + walkFrame();
            case NPC -> "chars/" + variant + "_" + dirName(facing);
            case BUILDING -> "buildings/" + variant;
            case SIGN -> "props/sign";
            case BOULDER -> "props/boulder";
            case BUSH -> effectTimer > 0 ? "props/bush_cut" : "props/bush";
            case CHEST -> used ? "props/chest_open" : "props/chest_closed";
            case BERRY -> used ? "props/berry_empty" : "props/berry_full";
            case ROCK -> "props/rock";
            case FERN -> "props/fern";
            case PILLAR -> "props/pillar";
            case ALTAR -> "props/altar_" + (effectTimer > 0 ? 2 : 1);
            case CAVE -> "props/cave";
            case BACKDROP -> "backdrop/" + variant;
            case PROP -> sprite;
            case WARP -> "";
        };
    }

    private int walkFrame() {
        if (moveProgress >= 1.0 || jumping) {
            return 0;
        }
        // Alternate the stepping leg every tile for a natural walk cycle.
        boolean secondHalf = moveProgress >= 0.5;
        boolean oddTile = ((col + row) & 1) == 1;
        if (!secondHalf) {
            return 0;
        }
        return oddTile ? 1 : 2;
    }

    static String dirName(Direction d) {
        return switch (d) {
            case UP -> "up";
            case DOWN -> "down";
            case LEFT -> "left";
            case RIGHT -> "right";
        };
    }

    // ---------------------------------------------------------------- movement

    public boolean isMoving() {
        return moveProgress < 1.0;
    }

    void startMove(int toCol, int toRow, double speedTilesPerSecond, boolean jump) {
        fromCol = col;
        fromRow = row;
        col = toCol;
        row = toRow;
        moveProgress = 0.0;
        moveSpeed = speedTilesPerSecond;
        jumping = jump;
    }

    /** Advances movement; returns true on the frame the entity arrives. */
    boolean advance(double dt) {
        if (effectTimer > 0) {
            effectTimer = Math.max(0, effectTimer - dt);
            if (effectTimer == 0 && kind == Kind.BUSH && used) {
                removed = true;
            }
        }
        if (moveProgress >= 1.0) {
            return false;
        }
        double tiles = Math.max(1, Math.abs(col - fromCol) + Math.abs(row - fromRow));
        moveProgress = Math.min(1.0, moveProgress + dt * moveSpeed / tiles);
        if (moveProgress >= 1.0) {
            fromCol = col;
            fromRow = row;
            jumping = false;
            return true;
        }
        return false;
    }

    /** Interpolated position in tiles (for rendering). */
    public double renderCol() {
        return fromCol + (col - fromCol) * moveProgress;
    }

    public double renderRow() {
        return fromRow + (row - fromRow) * moveProgress;
    }

    /** Vertical hop offset in pixels while jumping down a ledge. */
    public double jumpOffset() {
        return jumping ? -Math.sin(Math.PI * moveProgress) * 9.0 : 0.0;
    }

    public boolean isJumping() {
        return jumping;
    }

    int fromCol() {
        return fromCol;
    }

    int fromRow() {
        return fromRow;
    }

    // ---------------------------------------------------------------- data

    public Direction facing() {
        return facing;
    }

    void setFacing(Direction facing) {
        this.facing = facing;
    }

    public String title() {
        return title;
    }

    public String text() {
        return text;
    }

    public String action() {
        return action;
    }

    public String itemId() {
        return itemId;
    }

    public int quantity() {
        return quantity;
    }

    public boolean isUsed() {
        return used;
    }

    public boolean isRemoved() {
        return removed;
    }

    void markUsed() {
        used = true;
    }

    void startEffect(double seconds) {
        effectTimer = seconds;
    }

    WorldEntity withText(String title, String text) {
        this.title = title == null ? "" : title;
        this.text = text == null ? "" : text;
        return this;
    }

    WorldEntity withAction(String action) {
        this.action = action == null ? "" : action;
        return this;
    }

    WorldEntity withItem(String itemId, int quantity) {
        this.itemId = itemId == null ? "" : itemId;
        this.quantity = quantity;
        return this;
    }

    WorldEntity withSprite(String sprite, String animPrefix, int frames, double fps) {
        this.sprite = sprite == null ? "" : sprite;
        this.animPrefix = animPrefix == null ? "" : animPrefix;
        this.animFrames = frames;
        this.animFps = fps;
        return this;
    }

    WorldEntity withWander(int radius) {
        this.wanderRadius = radius;
        return this;
    }

    int homeCol() {
        return homeCol;
    }

    int homeRow() {
        return homeRow;
    }

    int wanderRadius() {
        return wanderRadius;
    }

    double wanderTimer() {
        return wanderTimer;
    }

    void setWanderTimer(double t) {
        wanderTimer = t;
    }

    void teleport(int c, int r) {
        col = c;
        row = r;
        fromCol = c;
        fromRow = r;
        moveProgress = 1.0;
        jumping = false;
    }
}
