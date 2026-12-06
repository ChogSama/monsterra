package com.monsterra.domain.mechanic.progression;

import com.monsterra.domain.model.monster.Monster;

/**
 * Result of an Ascension attempt.
 */
public record AscensionResult(boolean success, Monster monster, int previousPhase, int newPhase, String message) {
    public AscensionResult {
        message = message != null ? message : "";
    }

    public static AscensionResult success(Monster monster, int previousPhase, int newPhase) {
        return new AscensionResult(true, monster, previousPhase, newPhase,
                monster.getNickname() + " ascended to A" + newPhase + "!");
    }

    public static AscensionResult failure(String message) {
        return new AscensionResult(false, null, -1, -1, message);
    }

    public boolean isSuccess() {
        return success;
    }
}