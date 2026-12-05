package com.monsterra.infra.persistence;

/**
 * Lightweight metadata summary of a stored save slot for Continue/Load menus.
 */
public record SaveSlotMetadata(
        String saveId,
        int schemaVersion,
        String trainerId,
        String trainerName,
        String currentAreaId,
        long saveTimestamp
) {
}
