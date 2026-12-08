package com.monsterra.ui.session;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Item definitions for the bag and shop screens, read from {@code data/rule/items.json}. */
public final class ItemCatalog {
    private static final Map<String, Item> BY_ID = new LinkedHashMap<>();

    static {
        try (var in = ItemCatalog.class.getResourceAsStream("/data/rule/items.json")) {
            JsonArray arr = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("items");
            for (JsonElement e : arr) {
                JsonObject o = e.getAsJsonObject();
                BY_ID.put(o.get("id").getAsString(), new Item(o.get("id").getAsString(),
                        o.get("name").getAsString(), o.get("description").getAsString(),
                        ItemType.valueOf(o.get("type").getAsString()),
                        o.get("effectValue").getAsInt(), o.get("price").getAsInt()));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot read items.json", ex);
        }
    }

    /** Alternate ids of items that already have a main entry; hidden from the shop list. */
    private static final java.util.Set<String> ALIASES = java.util.Set.of("battle_potion", "super_potion", "capture_orb");

    private ItemCatalog() {
    }

    public static List<Item> all() {
        return new ArrayList<>(BY_ID.values());
    }

    public static Optional<Item> find(String id) {
        return Optional.ofNullable(id == null ? null : BY_ID.get(id));
    }

    /** Items the shop sells: everything with a price, the duplicate battle alias left out. */
    public static List<Item> forSale() {
        return BY_ID.values().stream().filter(i -> i.getPrice() > 0 && !ALIASES.contains(i.getId())).toList();
    }

    public static String pocketName(ItemType type) {
        return switch (type) {
            case POTION, STATUS_CURE -> "HỒI PHỤC";
            case POKEBALL -> "BÓNG";
            case STAT_BOOST -> "TĂNG LỰC";
            case EXP_CANDY -> "EXP";
            case KEY_ITEM -> "QUAN TRỌNG";
        };
    }

    public static String icon(Item item) {
        String id = item.getId();
        String file = switch (item.getType()) {
            case POTION -> id.contains("super") || id.contains("hyper") ? "item_potion_super" : "item_potion";
            case POKEBALL -> id.contains("great") || id.contains("master") ? "item_ball_great" : "item_ball";
            case STATUS_CURE -> "item_cure";
            case STAT_BOOST -> "item_boost";
            case EXP_CANDY -> "item_boost";
            case KEY_ITEM -> "item_key";
        };
        return "/media/image/ui/items/" + file + ".png";
    }
}
