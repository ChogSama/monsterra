package com.monsterra.domain.model.monster;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Defines the static attributes shared by all Monsters of a given species.
 */
public class Species {
    private final String id;
    private final String name;
    private final Stats baseStats;
    private final List<Type> types;
    private final List<Skill> learnableSkills;
    private final String description;
    private final Tier tier;

    public Species(String id, String name, Stats baseStats, List<Type> types,
                   List<Skill> learnableSkills, String description, Tier tier) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Species ID cannot be null or empty.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Species name cannot be null or empty.");
        }
        if (baseStats == null) {
            throw new IllegalArgumentException("Base stats cannot be null.");
        }
        if (types == null || types.size() != 1 || types.getFirst() == null) {
            throw new IllegalArgumentException("Species must have exactly one elemental type.");
        }

        this.id = id;
        this.name = name;
        this.baseStats = baseStats;
        this.types = List.copyOf(types);
        this.learnableSkills = learnableSkills != null ? List.copyOf(learnableSkills) : Collections.emptyList();
        this.description = description != null ? description : "";
        this.tier = tier != null ? tier : Tier.COMMON;
    }

    public Species(String id, String name, Stats baseStats, List<Type> types,
                   List<Skill> learnableSkills, String description) {
        this(id, name, baseStats, types, learnableSkills, description, Tier.COMMON);
    }

    public Species(String id, String name, Stats baseStats, List<Type> types) {
        this(id, name, baseStats, types, new ArrayList<>(), "", Tier.COMMON);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Stats getBaseStats() {
        return baseStats;
    }

    public List<Type> getTypes() {
        return types;
    }

    public Type getType() {
        return types.getFirst();
    }

    public List<Skill> getLearnableSkills() {
        return learnableSkills;
    }


    public String getDescription() {
        return description;
    }

    public Tier getTier() {
        return tier;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Species species = (Species) o;
        return Objects.equals(id, species.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Species{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", types=" + types +
                ", baseStats=" + baseStats +
                '}';
    }
}
