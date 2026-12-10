package com.monsterra.ui.session;

import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The player's live data as the UI screens read it. A thin view over the real game session
 * ({@link GameSessionUseCase}); nothing is copied, so saves, battles and screens always agree.
 */
public final class PlayerSession {
    private static GameSessionUseCase service;
    private static final Set<String> EXTRA_SEEN = new LinkedHashSet<>();
    private static final PlayerSession INSTANCE = new PlayerSession();

    private PlayerSession() {
    }

    /** Called once by the navigator so every screen talks to the same session. */
    public static void bind(GameSessionUseCase sessionService) {
        service = sessionService;
    }

    public static PlayerSession current() {
        return INSTANCE;
    }

    public static boolean isReady() {
        return service != null && service.getCurrentGameState() != null;
    }

    public GameSessionUseCase service() {
        return service;
    }

    public Trainer trainer() {
        if (!isReady() || service.getCurrentGameState() == null) {
            return null;
        }
        return service.getCurrentGameState().getTrainer();
    }

    public Team team() {
        Trainer t = trainer();
        return t != null ? t.getTeam() : null;
    }

    /** The bag: the game state's inventory (the one battles and the overworld use). */
    public Inventory bag() {
        if (!isReady() || service.getCurrentGameState() == null) {
            return null;
        }
        return service.getCurrentGameState().getInventory();
    }

    public int money() {
        Trainer t = trainer();
        return t != null ? t.getMoney() : 0;
    }

    public void markSeen(String speciesId) {
        if (speciesId != null) {
            EXTRA_SEEN.add(speciesId);
        }
    }

    public boolean hasCaught(String speciesId) {
        if (!isReady() || speciesId == null) {
            return false;
        }
        Trainer t = trainer();
        if (t == null) {
            return false;
        }
        if (t.getCollection() != null) {
            for (Monster m : t.getCollection()) {
                if (m != null && m.getSpecies() != null && speciesId.equals(m.getSpecies().getId())) {
                    return true;
                }
            }
        }
        Team tm = t.getTeam();
        if (tm != null && tm.getMembers() != null) {
            return tm.getMembers().stream()
                    .anyMatch(m -> m != null && m.getSpecies() != null && speciesId.equals(m.getSpecies().getId()));
        }
        return false;
    }

    public boolean hasSeen(String speciesId) {
        if (speciesId == null) {
            return false;
        }
        return hasCaught(speciesId) || EXTRA_SEEN.contains(speciesId);
    }
}
