package com.monsterra.application.usecase;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Coordinates Monster ownership between a Trainer's full Collection and the six-slot Active Team.
 *
 * <p>Rules implemented (C02):</p>
 * <ul>
 *     <li>The Collection holds every owned Monster, including Team members.</li>
 *     <li>The Active Team never exceeds {@link Team#MAX_TEAM_SIZE}.</li>
 *     <li>A captured Monster joins the Team when a slot is free, otherwise it is stored.</li>
 *     <li>A Team cannot become empty while the Collection still holds other Monsters.</li>
 * </ul>
 */
public class CollectionService {

    /** Maximum number of Monsters a Trainer may own. */
    public static final int MAX_COLLECTION_SIZE = 200;

    public boolean addMonster(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (trainer.getCollection().contains(monster) || isCollectionFull(trainer)) {
            return false;
        }
        return trainer.addMonsterToCollection(monster);
    }

    public boolean addCapturedMonster(Trainer trainer, Monster monster) {
        if (!addMonster(trainer, monster)) {
            return false;
        }
        if (!trainer.getTeam().isFull() && !trainer.getTeam().containsMonster(monster)) {
            trainer.getTeam().addMonster(monster);
        }
        return true;
    }

    public boolean moveToTeam(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Team team = trainer.getTeam();
        if (!trainer.getCollection().contains(monster) || team.containsMonster(monster) || team.isFull()) {
            return false;
        }
        return team.addMonster(monster);
    }

    public boolean moveToStorage(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Team team = trainer.getTeam();
        if (!team.containsMonster(monster) || team.size() <= 1) {
            return false;
        }
        return team.removeMonster(monster);
    }

    public boolean releaseMonster(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (!trainer.getCollection().contains(monster) || trainer.getCollection().size() <= 1) {
            return false;
        }
        boolean removed = trainer.removeMonsterFromCollection(monster);
        if (removed && trainer.getTeam().isEmpty() && !trainer.getCollection().isEmpty()) {
            trainer.getTeam().addMonster(trainer.getCollection().getFirst());
        }
        return removed;
    }

    public List<Monster> getStorage(Trainer trainer) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Team team = trainer.getTeam();
        List<Monster> storage = new ArrayList<>();
        for (Monster monster : trainer.getCollection()) {
            if (!team.containsMonster(monster)) {
                storage.add(monster);
            }
        }
        return List.copyOf(storage);
    }

    public Optional<Monster> findById(Trainer trainer, String monsterId) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        if (monsterId == null || monsterId.isBlank()) {
            return Optional.empty();
        }
        return trainer.getCollection().stream()
                .filter(monster -> monster.getId().equals(monsterId))
                .findFirst();
    }

    public List<Monster> findBySpeciesId(Trainer trainer, String speciesId) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        if (speciesId == null || speciesId.isBlank()) {
            return List.of();
        }
        return trainer.getCollection().stream()
                .filter(monster -> monster.getSpecies().getId().equals(speciesId))
                .toList();
    }

    public void healAll(Trainer trainer) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        for (Monster monster : trainer.getCollection()) {
            monster.fullRestore();
        }
    }

    public boolean isCollectionFull(Trainer trainer) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        return trainer.getCollection().size() >= MAX_COLLECTION_SIZE;
    }
}
