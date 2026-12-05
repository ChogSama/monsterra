package com.monsterra.infra.loader;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.model.monster.Species;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class JsonSpeciesRegistry implements SpeciesRegistry {
    private static final String SPECIES_RESOURCE = "/data/entity/species.json";
    private static final Type SPECIES_LIST_TYPE = new TypeToken<List<Species>>() { }.getType();

    private final InMemorySpeciesRegistry delegate;

    public JsonSpeciesRegistry() {
        try (InputStream input = JsonSpeciesRegistry.class.getResourceAsStream(SPECIES_RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Species data resource is missing: " + SPECIES_RESOURCE);
            }
            List<Species> species = new Gson().fromJson(
                    new InputStreamReader(input, StandardCharsets.UTF_8), SPECIES_LIST_TYPE);
            if (species == null || species.isEmpty()) {
                throw new IllegalStateException("Species data resource contains no species: " + SPECIES_RESOURCE);
            }
            delegate = new InMemorySpeciesRegistry(species);
        } catch (IOException | JsonParseException exception) {
            throw new IllegalStateException("Could not load species data from " + SPECIES_RESOURCE + ".", exception);
        }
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