package com.monsterra.infra.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.ItemResolver;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads read-only battle rule and item definitions from {@code /data/rule/}.
 */
public final class JsonRuleCatalog {
    public static final String DEFAULT_ITEMS_RESOURCE = "/data/rule/items.json";
    public static final String DEFAULT_BATTLE_RULES_RESOURCE = "/data/rule/battle_rules.json";

    private final ItemResolver itemResolver;
    private final BattleRulePolicy battleRulePolicy;

    private JsonRuleCatalog(ItemResolver itemResolver, BattleRulePolicy battleRulePolicy) {
        this.itemResolver = itemResolver;
        this.battleRulePolicy = battleRulePolicy;
    }

    public static JsonRuleCatalog loadDefault() {
        return loadFromResources(DEFAULT_ITEMS_RESOURCE, DEFAULT_BATTLE_RULES_RESOURCE);
    }

    public static JsonRuleCatalog loadFromResources(String itemsResource, String rulesResource) {
        Gson gson = new GsonBuilder().create();
        ItemsFileDto itemsFile = readJson(gson, itemsResource, ItemsFileDto.class);
        BattleRulesDto rulesDto = readJson(gson, rulesResource, BattleRulesDto.class);

        List<Item> parsedItems = new ArrayList<>();
        if (itemsFile.items != null) {
            for (ItemDto dto : itemsFile.items) {
                ItemType type = ItemType.valueOf(dto.type.trim().toUpperCase());
                parsedItems.add(new Item(dto.id, dto.name, dto.description, type, dto.effectValue, dto.price));
            }
        }
        ItemResolver resolver = new InMemoryItemResolver(parsedItems);
        BattleRulePolicy policy = new BattleRulePolicy(rulesDto.allowBossRun, rulesDto.allowBossItems);
        return new JsonRuleCatalog(resolver, policy);
    }

    public ItemResolver getItemResolver() {
        return itemResolver;
    }

    public BattleRulePolicy getBattleRulePolicy() {
        return battleRulePolicy;
    }

    private static <T> T readJson(Gson gson, String resourcePath, Class<T> type) {
        try (InputStream stream = JsonRuleCatalog.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new GameException("Missing rule resource: " + resourcePath);
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                T parsed = gson.fromJson(reader, type);
                if (parsed == null) {
                    throw new GameException("Empty rule resource: " + resourcePath);
                }
                return parsed;
            }
        } catch (IOException ex) {
            throw new GameException("Failed to read rule resource: " + resourcePath, ex);
        }
    }

    private static final class ItemsFileDto {
        List<ItemDto> items;
    }

    private static final class ItemDto {
        String id;
        String name;
        String description;
        String type;
        int effectValue;
        int price;
    }

    private static final class BattleRulesDto {
        boolean allowBossRun;
        boolean allowBossItems = true;
    }
}
