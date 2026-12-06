package com.monsterra.infra.loader;

import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.model.monster.Species;

import java.util.Collection;
import java.util.Optional;

/**
 * Classpath-backed {@link SpeciesRegistry} that reads the bundled game catalog.
 *
 * <p>The species catalog is shared with {@link JsonGameCatalog} so that skills, ascension metadata,
 * starters, and areas all come from a single validated data source.</p>
 */
public final class JsonSpeciesRegistry implements SpeciesRegistry {

    private final SpeciesRegistry delegate;

    public JsonSpeciesRegistry() {
        this.delegate = JsonGameCatalog.loadDefault().getSpeciesRegistry();
    }

    @Override
    public Optional<Species> findById(String speciesId) {
        return delegate.findById(speciesId);
    }

    @Override
    public Collection<Species> getAll() {
        return delegate.getAll();
    }
}
