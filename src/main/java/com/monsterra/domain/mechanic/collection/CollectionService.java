package com.monsterra.domain.mechanic.collection;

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

    /**
     * Adds a Monster to the Collection without changing the Active Team.
     *
     * @param trainer the owning Trainer
     * @param monster the Monster to add
     * @return true when the Monster was added
     */
    public boolean addMonster(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        if (trainer.getCollection().contains(monster) || isCollectionFull(trainer)) {
            return false;
        }
        return trainer.addMonsterToCollection(monster);
    }

    /**
     * Adds a newly captured Monster to the Collection and routes it to the Active Team when a slot is
     * available. When the Team is full the Monster remains in storage.
     *
     * @param trainer the owning Trainer
     * @param monster the captured Monster
     * @return true when the Monster was added
     */
    public boolean addCapturedMonster(Trainer trainer, Monster monster) {
        if (!addMonster(trainer, monster)) {
            return false;
        }
        if (!trainer.getTeam().isFull() && !trainer.getTeam().containsMonster(monster)) {
            trainer.getTeam().addMonster(monster);
        }
        return true;
    }

    /**
     * Moves an owned Monster from storage into the Active Team.
     *
     * @param trainer the owning Trainer
     * @param monster the Monster to promote
     * @return true when the Monster joined the Team
     */
    public boolean moveToTeam(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Team team = trainer.getTeam();
        if (!trainer.getCollection().contains(monster) || team.containsMonster(monster) || team.isFull()) {
            return false;
        }
        return team.addMonster(monster);
    }

    /**
     * Moves a Monster from the Active Team into storage. The last Team member cannot be moved out
     * because the Team must stay usable.
     *
     * @param trainer the owning Trainer
     * @param monster the Monster to demote
     * @return true when the Monster was moved to storage
     */
    public boolean moveToStorage(Trainer trainer, Monster monster) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        Objects.requireNonNull(monster, "Monster cannot be null.");
        Team team = trainer.getTeam();
        if (!team.containsMonster(monster) || team.size() <= 1) {
            return false;
        }
        return team.removeMonster(monster);
    }

    /**
     * Permanently releases a Monster from the Collection and Active Team. The Trainer must always keep
     * at least one Monster.
     *
     * @param trainer the owning Trainer
     * @param monster the Monster to release
     * @return true when the Monster was released
     */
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

    /**
     * Returns every owned Monster that is not currently on the Active Team.
     *
     * @param trainer the owning Trainer
     * @return the stored Monsters
     */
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

    /**
     * Finds an owned Monster by its stable identifier.
     *
     * @param trainer the owning Trainer
     * @param monsterId the Monster identifier
     * @return the Monster, or empty when it is not owned
     */
    public Optional<Monster> findById(Trainer trainer, String monsterId) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        if (monsterId == null || monsterId.isBlank()) {
            return Optional.empty();
        }
        return trainer.getCollection().stream()
                .filter(monster -> monster.getId().equals(monsterId))
                .findFirst();
    }

    /**
     * Returns every owned Monster of a given species.
     *
     * @param trainer the owning Trainer
     * @param speciesId the species identifier
     * @return the matching Monsters
     */
    public List<Monster> findBySpeciesId(Trainer trainer, String speciesId) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        if (speciesId == null || speciesId.isBlank()) {
            return List.of();
        }
        return trainer.getCollection().stream()
                .filter(monster -> monster.getSpecies().getId().equals(speciesId))
                .toList();
    }

    /**
     * Fully restores every owned Monster.
     *
     * @param trainer the owning Trainer
     */
    public void healAll(Trainer trainer) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        for (Monster monster : trainer.getCollection()) {
            monster.fullRestore();
        }
    }

    /**
     * @param trainer the owning Trainer
     * @return true when the Collection has reached its capacity
     */
    public boolean isCollectionFull(Trainer trainer) {
        Objects.requireNonNull(trainer, "Trainer cannot be null.");
        return trainer.getCollection().size() >= MAX_COLLECTION_SIZE;
    }
}
