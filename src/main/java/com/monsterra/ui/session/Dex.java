package com.monsterra.ui.session;

import com.monsterra.domain.model.monster.Species;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** The species list in dex order, read from the game catalog. */
public final class Dex {
    private Dex() {
    }

    public static List<Species> all() {
        if (PlayerSession.current().service() == null) {
            return List.of();
        }
        return PlayerSession.current().service().getCatalog().getSpeciesRegistry().getAll().stream()
                .sorted(Comparator.comparing(Species::getId)).toList();
    }

    /** 1-based dex number, 0 when unknown. */
    public static int number(String speciesId) {
        List<Species> all = all();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(speciesId)) {
                return i + 1;
            }
        }
        return 0;
    }

    public static Optional<Species> find(String id) {
        return all().stream().filter(s -> s.getId().equals(id)).findFirst();
    }
}
