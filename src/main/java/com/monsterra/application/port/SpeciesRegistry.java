package com.monsterra.application.port;

import com.monsterra.domain.model.monster.Species;

import java.util.Collection;
import java.util.Optional;

/**
 * Read-only lookup of all known Monster species.
 *
 * <p>Progression and evolution logic depend on this abstraction instead of a concrete data source so
 * the same rules can be exercised with seed data, test fixtures, or a future persistence layer.</p>
 */
public interface SpeciesRegistry {

    /**
     * Finds a species by its stable identifier.
     *
     * @param speciesId the species identifier
     * @return the matching species, or empty when the identifier is unknown
     */
    Optional<Species> findById(String speciesId);

    /**
     * Returns every registered species.
     *
     * @return an immutable snapshot of the registered species
     */
    Collection<Species> getAll();

    /**
     * Creates an empty registry, useful when evolution data is not available yet.
     *
     * @return an empty registry
     */
    static SpeciesRegistry empty() {
        return new SpeciesRegistry() {
            @Override
            public Optional<Species> findById(String speciesId) {
                return Optional.empty();
            }

            @Override
            public Collection<Species> getAll() {
                return java.util.List.of();
            }
        };
    }
}
