package com.monsterra.domain.mechanic.battle.rules;

import com.monsterra.domain.model.item.Item;

import java.util.Optional;

/**
 * Lookup port for resolving item definitions from an item ID without coupling
 * the battle engine to persistence or repositories.
 */
@FunctionalInterface
public interface ItemResolver {

    /**
     * Finds an {@link Item} definition by its unique ID.
     *
     * @param itemId unique item identifier
     * @return optional item definition
     */
    Optional<Item> findById(String itemId);
}
