package com.monsterra.ui.overworld;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable overworld map parsed from a text file in {@code src/main/resources/data/map}.
 *
 * <pre>
 * [terrain]
 * ~~~~^^^^....        one character per tile, see {@link Terrain}
 * [objects]
 * kind [subtype] col row [key=value | key="quoted value"]...
 * </pre>
 *
 * <p>Layered maps (tile art from a single atlas) use these sections instead of {@code [terrain]}:
 * {@code [map]} (name, title, width, height, tileset, sprites), {@code [ground]}, {@code [decoration]}
 * and {@code [overhead]} (rows of atlas gids, 0 = empty) and {@code [collision]} (one {@link Terrain}
 * symbol per tile, so movement, elevation and encounters keep working unchanged).
 */
public final class OverworldMap {

    public static final int TILE = 16;

    /** One placed object line from the [objects] section. */
    public record MapObject(String kind, String subtype, int[] numbers, Map<String, String> attrs) {
        public int col() {
            return numbers.length > 0 ? numbers[0] : 0;
        }

        public int row() {
            return numbers.length > 1 ? numbers[1] : 0;
        }

        public String attr(String key, String fallback) {
            return attrs.getOrDefault(key, fallback);
        }

        public int intAttr(String key, int fallback) {
            String v = attrs.get(key);
            return v == null ? fallback : Integer.parseInt(v.trim());
        }
    }

    /** Named rectangle (inclusive tile bounds) used for zones and encounter areas. */
    public record Area(String id, int c0, int r0, int c1, int r1) {
        public boolean contains(int c, int r) {
            return c >= c0 && c <= c1 && r >= r0 && r <= r1;
        }

        public int size() {
            return (c1 - c0 + 1) * (r1 - r0 + 1);
        }
    }

    private static final Pattern HEADER = Pattern.compile("(\\w+)\\s*=\\s*(?:\"([^\"]*)\"|(\\S+))");
    private static final Pattern TOKEN = Pattern.compile("(\\w+)=\"([^\"]*)\"|(\\w+)=(\\S+)|\"([^\"]*)\"|(\\S+)");

    private final Terrain[][] terrain;
    private final List<MapObject> objects;
    private final List<Area> zones;
    private final List<Area> encounterAreas;
    private final Map<String, String> header;
    private final int[][] ground;
    private final int[][] decoration;
    private final int[][] overhead;

    private OverworldMap(Terrain[][] terrain, List<MapObject> objects, List<Area> zones, List<Area> encounters,
                         Map<String, String> header, int[][] ground, int[][] decoration, int[][] overhead) {
        this.terrain = terrain;
        this.objects = Collections.unmodifiableList(objects);
        this.zones = Collections.unmodifiableList(zones);
        this.encounterAreas = Collections.unmodifiableList(encounters);
        this.header = Collections.unmodifiableMap(header);
        this.ground = ground;
        this.decoration = decoration;
        this.overhead = overhead;
    }

    public static OverworldMap loadResource(String resourcePath) {
        try (InputStream in = OverworldMap.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Missing map resource: " + resourcePath);
            }
            return parse(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read map " + resourcePath, e);
        }
    }

    public static OverworldMap parse(String text) {
        try {
            return parse(new BufferedReader(new StringReader(text)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static OverworldMap parse(BufferedReader reader) throws IOException {
        List<String> rows = new ArrayList<>();
        Map<String, String> header = new LinkedHashMap<>();
        List<String> groundRows = new ArrayList<>();
        List<String> decoRows = new ArrayList<>();
        List<String> overRows = new ArrayList<>();
        List<String> collRows = new ArrayList<>();
        List<MapObject> objects = new ArrayList<>();
        List<Area> zones = new ArrayList<>();
        List<Area> encounters = new ArrayList<>();
        String section = "";
        String line;
        int lineNo = 0;
        while ((line = reader.readLine()) != null) {
            lineNo++;
            String trimmed = line.strip();
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                section = trimmed;
                continue;
            }
            if (section.equals("[terrain]")) {
                if (!trimmed.isEmpty()) {
                    rows.add(trimmed);
                }
            } else if (section.equals("[map]")) {
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    Matcher h = HEADER.matcher(trimmed);
                    if (h.matches()) {
                        header.put(h.group(1), h.group(2) != null ? h.group(2) : h.group(3));
                    }
                }
            } else if (section.equals("[ground]")) {
                if (!trimmed.isEmpty()) {
                    groundRows.add(trimmed);
                }
            } else if (section.equals("[decoration]")) {
                if (!trimmed.isEmpty()) {
                    decoRows.add(trimmed);
                }
            } else if (section.equals("[overhead]")) {
                if (!trimmed.isEmpty()) {
                    overRows.add(trimmed);
                }
            } else if (section.equals("[collision]")) {
                if (!trimmed.isEmpty()) {
                    collRows.add(trimmed);
                }
            } else if (section.equals("[objects]")) {
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                MapObject obj = parseObject(trimmed, lineNo);
                switch (obj.kind()) {
                    case "zone" -> zones.add(area(obj));
                    case "encounter" -> encounters.add(area(obj));
                    default -> objects.add(obj);
                }
            }
        }
        int[][] ground = null;
        int[][] deco = null;
        int[][] over = null;
        if (rows.isEmpty() && !collRows.isEmpty()) {
            rows = collRows;
            ground = gidGrid(groundRows, "[ground]");
            deco = gidGrid(decoRows, "[decoration]");
            over = gidGrid(overRows, "[overhead]");
            if (ground.length != rows.size() || deco.length != rows.size() || over.length != rows.size()) {
                throw new IllegalStateException("Layer heights differ from [collision] (" + rows.size() + " rows)");
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalStateException("Map has no [terrain] or [collision] rows");
        }
        int cols = rows.get(0).length();
        Terrain[][] grid = new Terrain[rows.size()][cols];
        for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            if (row.length() != cols) {
                throw new IllegalStateException("Terrain row " + r + " has " + row.length() + " columns, expected " + cols);
            }
            for (int c = 0; c < cols; c++) {
                grid[r][c] = Terrain.fromSymbol(row.charAt(c));
            }
        }
        if (ground != null && ground[0].length != cols) {
            throw new IllegalStateException("Layer width " + ground[0].length + " differs from [collision] width " + cols);
        }
        return new OverworldMap(grid, objects, zones, encounters, header, ground, deco, over);
    }

    private static int[][] gidGrid(List<String> rows, String section) {
        int[][] out = new int[rows.size()][];
        for (int r = 0; r < rows.size(); r++) {
            String[] parts = rows.get(r).split("\\s+");
            out[r] = new int[parts.length];
            for (int c = 0; c < parts.length; c++) {
                out[r][c] = Integer.parseInt(parts[c]);
            }
            if (r > 0 && out[r].length != out[0].length) {
                throw new IllegalStateException(section + " row " + r + " has " + out[r].length
                        + " columns, expected " + out[0].length);
            }
        }
        if (out.length == 0) {
            throw new IllegalStateException("Missing " + section + " rows");
        }
        return out;
    }

    private static Area area(MapObject obj) {
        int[] n = obj.numbers();
        if (n.length < 4) {
            throw new IllegalStateException(obj.kind() + " needs 4 numbers: c0 r0 c1 r1");
        }
        return new Area(obj.subtype(), n[0], n[1], n[2], n[3]);
    }

    private static MapObject parseObject(String line, int lineNo) {
        Matcher m = TOKEN.matcher(line);
        String kind = null;
        String subtype = "";
        List<Integer> numbers = new ArrayList<>();
        Map<String, String> attrs = new LinkedHashMap<>();
        while (m.find()) {
            if (m.group(1) != null) {
                attrs.put(m.group(1), m.group(2));
            } else if (m.group(3) != null) {
                attrs.put(m.group(3), m.group(4));
            } else {
                String word = m.group(5) != null ? m.group(5) : m.group(6);
                if (kind == null) {
                    kind = word;
                } else if (m.group(5) == null && word.matches("-?\\d+")) {
                    numbers.add(Integer.parseInt(word));
                } else if (numbers.isEmpty() && subtype.isEmpty()) {
                    subtype = word;
                } else {
                    throw new IllegalStateException("Unexpected token '" + word + "' on map line " + lineNo);
                }
            }
        }
        int[] nums = numbers.stream().mapToInt(Integer::intValue).toArray();
        return new MapObject(kind, subtype, nums, attrs);
    }

    /** True for maps drawn from a tile atlas (ground, decoration and overhead layers). */
    public boolean isLayered() {
        return ground != null;
    }

    public String name() {
        return header.getOrDefault("name", "map");
    }

    public String title() {
        return header.getOrDefault("title", name());
    }

    /** Classpath path of the tile atlas PNG (16 columns of 16x16 tiles), or "". */
    public String tileset() {
        return header.getOrDefault("tileset", "");
    }

    /** Classpath folder (with trailing slash) holding the entity sprites of a layered map. */
    public String spritesBase() {
        return header.getOrDefault("sprites", "");
    }

    /** Atlas gid at a tile: 0 is empty, gid n is atlas cell n-1 (row-major, 16 columns). */
    public int groundGid(int c, int r) {
        return ground[r][c];
    }

    public int decorationGid(int c, int r) {
        return decoration[r][c];
    }

    public int overheadGid(int c, int r) {
        return overhead[r][c];
    }

    public int cols() {
        return terrain[0].length;
    }

    public int rows() {
        return terrain.length;
    }

    public boolean inBounds(int c, int r) {
        return c >= 0 && r >= 0 && c < cols() && r < rows();
    }

    public Terrain terrain(int c, int r) {
        return terrain[r][c];
    }

    public List<MapObject> objects() {
        return objects;
    }

    public List<Area> zones() {
        return zones;
    }

    public List<Area> encounterAreas() {
        return encounterAreas;
    }

    /** Smallest named zone containing the tile, so nested zones win over their parents. */
    public String zoneAt(int c, int r, String fallback) {
        return smallestContaining(zones, c, r, fallback);
    }

    public String encounterAreaAt(int c, int r) {
        return smallestContaining(encounterAreas, c, r, "wild_grass");
    }

    private static String smallestContaining(List<Area> areas, int c, int r, String fallback) {
        Area best = null;
        for (Area a : areas) {
            if (a.contains(c, r) && (best == null || a.size() < best.size())) {
                best = a;
            }
        }
        return best == null ? fallback : best.id();
    }
}
