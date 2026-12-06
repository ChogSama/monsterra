package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Default in-memory {@link ItemResolver} providing baseline combat items
 * and supporting custom item registration for tests or game initialization.
 */
public class InMemoryItemResolver implements ItemResolver {
    private final Map<String, Item> items = new HashMap<>();

    public InMemoryItemResolver() {
        registerDefaults();
    }

    public InMemoryItemResolver(Collection<Item> initialItems) {
        registerDefaults();
        if (initialItems != null) {
            initialItems.forEach(this::register);
        }
    }

    private void registerDefaults() {
        register(new Item("battle_potion", "Battle Potion", "Restores 20 HP.", ItemType.POTION, 20, 100));
        register(new Item("potion", "Potion", "Restores 20 HP.", ItemType.POTION, 20, 100));
        register(new Item("potion_super", "Super Potion", "Restores 50 HP.", ItemType.POTION, 50, 300));
        register(new Item("super_potion", "Super Potion", "Restores 50 HP.", ItemType.POTION, 50, 300));
        register(new Item("hyper_potion", "Hyper Potion", "Restores 200 HP.", ItemType.POTION, 200, 800));
        register(new Item("pokeball", "Capture Orb", "Standard capture orb.", ItemType.POKEBALL, 0, 150));
        register(new Item("capture_orb", "Capture Orb", "Standard capture orb.", ItemType.POKEBALL, 0, 150));
        register(new Item("great_orb", "Great Orb", "Higher capture rate orb.", ItemType.POKEBALL, 50, 400));
        register(new Item("master_orb", "Master Orb", "Guaranteed capture orb.", ItemType.POKEBALL, 255, 0));
        register(new Item("status_cure", "Panacea", "Cures status conditions.", ItemType.STATUS_CURE, 0, 200));
        register(new Item("full_heal", "Full Heal", "Cures any status condition.", ItemType.STATUS_CURE, 0, 250));
        register(new Item("attack_boost", "Attack Tonic", "Temporarily boosts Attack.", ItemType.STAT_BOOST, 1, 350));
        register(new Item("defense_boost", "Defense Tonic", "Temporarily boosts Defense.", ItemType.STAT_BOOST, 2, 350));
        register(new Item("speed_boost", "Speed Tonic", "Temporarily boosts Speed.", ItemType.STAT_BOOST, 3, 350));
    }

    public void register(Item item) {
        if (item != null) {
            items.put(item.getId(), item);
        }
    }

    @Override
    public Optional<Item> findById(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(items.get(itemId));
    }
}
