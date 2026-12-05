package com.monsterra.application.port;

import com.monsterra.domain.state.GameState;

import java.util.Optional;

public interface SavePort {

    /**
     * Persists the given game state snapshot.
     *
     * @param saveId the identifier of the save slot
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
     * Deletes the specified save data slot or profile.
     *
     * @param saveId the identifier of the save to delete
     */
    void deleteSave(String saveId);
}
