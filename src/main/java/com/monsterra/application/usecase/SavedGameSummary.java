package com.monsterra.application.usecase;

public record SavedGameSummary(
        String saveId,
        String trainerName,
        String starterSpeciesId,
        String starterName,
        String starterElement,
        int level,
        int badgeCount,
        String areaId
) {
}