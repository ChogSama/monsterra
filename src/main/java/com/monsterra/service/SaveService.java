package com.monsterra.service;

import com.monsterra.model.GameState;

import java.util.Optional;

/**
 * Service contract for persistent saving, loading, and recovery of game state.
 */
public interface SaveService {

    /**
     * Lightweight summary of a persisted save slot.
     */
    record SaveSummary(
            String saveId,
            String trainerName,
            String currentAreaId,
            String leadSpeciesId,
            String leadMonsterName,
            int leadLevel,
            int badgeCount,
            long saveTimestamp
    ) {
    }

    /**
     * Persists the given game state snapshot to the default slot.
     *
     * @param gameState the complete game state snapshot to persist
     */
    void saveGame(GameState gameState);

    /**
     * Persists the given game state snapshot to the specified save slot.
     *
     * @param saveId    the save slot identifier
     * @param gameState the complete game state snapshot to persist
     */
    default void saveGame(String saveId, GameState gameState) {
        saveGame(gameState);
    }

    /**
     * Restores game state from persistent storage.
     *
     * @param saveId the identifier of the save file or slot
     * @return the restored game state
     */
    GameState loadGame(String saveId);

    /**
     * Checks if any persistent save data exists.
     *
     * @return true if save data exists, false otherwise
     */
    boolean hasSaveData();

    /**
     * Returns lightweight metadata for a stored save slot if present.
     *
     * @param saveId the slot identifier
     * @return summary if the slot exists and can be inspected
     */
    default Optional<SaveSummary> getSaveSummary(String saveId) {
        return Optional.empty();
    }

    /**
     * Deletes the specified save data slot or profile.
     *
     * @param saveId the identifier of the save to delete
     */
    void deleteSave(String saveId);
}
