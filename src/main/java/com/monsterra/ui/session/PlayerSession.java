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
        return service.getCurrentGameState().getTrainer();
    }

    public Team team() {
        return trainer().getTeam();
    }

    /** The bag: the game state's inventory (the one battles and the overworld use). */
    public Inventory bag() {
        return service.getCurrentGameState().getInventory();
    }

    public int money() {
        return trainer().getMoney();
    }

    public void markSeen(String speciesId) {
        EXTRA_SEEN.add(speciesId);
    }

    public boolean hasCaught(String speciesId) {
        if (!isReady()) {
            return false;
        }
        for (Monster m : trainer().getCollection()) {
            if (m.getSpecies().getId().equals(speciesId)) {
                return true;
            }
        }
        return trainer().getTeam().getMembers().stream().anyMatch(m -> m.getSpecies().getId().equals(speciesId));
    }

    public boolean hasSeen(String speciesId) {
        return hasCaught(speciesId) || EXTRA_SEEN.contains(speciesId);
    }
}
