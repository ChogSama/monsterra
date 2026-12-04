package com.monsterra.ui.overworld;

/**
 * Integration hooks for gameplay modules. The overworld UI calls these when the
 * player triggers something that belongs to game logic (battles, inventory,
 * healing, locations). Every method has a no-op default so screens can be
 * wired incrementally; the overworld always shows its own feedback dialogue.
 */
public interface OverworldEvents {

    OverworldEvents NONE = new OverworldEvents() {
    };

    /** Player stepped in tall grass and a wild monster appeared. */
    default void onWildEncounter(String encounterAreaId, int col, int row) {
    }

    /** Player received an item from a chest or berry bush. */
    default void onItemObtained(String itemId, int quantity) {
    }

    /** Player used the Healing Center. */
    default void onHeal() {
    }

    /** Player talked to the shopkeeper. */
    default void onOpenShop() {
    }

    /** The professor handed the player their first Monstera. */
    default void onStarterReceived() {
    }

    /** Player activated a special location (cave entrance, ruins altar, ...). */
    default void onLocationTriggered(String locationId) {
    }
}
