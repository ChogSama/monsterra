package com.monsterra.infra.loader;

import com.monsterra.application.port.SpeciesRegistry;

import com.monsterra.domain.model.monster.Species;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable, validating in-memory {@link SpeciesRegistry} used for seed data and tests.
 */
public class InMemorySpeciesRegistry implements SpeciesRegistry {

    private final Map<String, Species> speciesById;

    public InMemorySpeciesRegistry(Collection<Species> species) {
        Objects.requireNonNull(species, "Species collection cannot be null.");
        Map<String, Species> index = new LinkedHashMap<>();
        for (Species entry : species) {
            if (entry == null) {
                throw new IllegalArgumentException("Species registry cannot contain null entries.");
            }
            Species previous = index.putIfAbsent(entry.getId(), entry);
            if (previous != null) {
                throw new IllegalArgumentException("Duplicate species ID in registry: " + entry.getId());
            }
        }
        this.speciesById = Map.copyOf(index);
    }

    @Override
    public Optional<Species> findById(String speciesId) {
        if (speciesId == null || speciesId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(speciesById.get(speciesId));
    }

    @Override
    public Collection<Species> getAll() {
        return List.copyOf(speciesById.values());
    }
}
