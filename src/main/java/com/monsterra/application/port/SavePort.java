package com.monsterra.application.port;

import com.monsterra.domain.state.GameState;

import java.util.Optional;

/**
 * Service contract for persistent saving, loading, and recovery of game state.
 */
public interface SavePort {

    /**
     * Lightweight summary of a persisted save slot for Continue/Load menus.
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
     * Persists the given game state snapshot to the specified save slot.
     *
     * @param saveId    the save slot identifier
     * @param gameState the complete game state snapshot to persist
     */
    void saveGame(String saveId, GameState gameState);

    /**
     * Restores game state from persistent storage.
     *
     * @param saveId the identifier of the save file or slot
     * @return the restored game state, or empty when the slot has no save
     */
    Optional<GameState> loadGame(String saveId);

    /**
     * Checks whether a save exists in the specified slot.
     *
     * @param saveId the identifier of the save slot
     * @return true if the slot contains save data
     */
    boolean hasSave(String saveId);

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
