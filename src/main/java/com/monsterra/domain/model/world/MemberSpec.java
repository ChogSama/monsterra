package com.monsterra.domain.model.world;

/**
 * Static blueprint of one Monster that belongs to a curated Gym/Boss team.
 *
 * <p>The catalog stores species identifiers and levels only; runtime {@code Monster}
 * instances are built through the progression factory when a challenge starts.</p>
 */
public record MemberSpec(String speciesId, int level) {

    public MemberSpec {
        if (speciesId == null || speciesId.isBlank()) {
            throw new IllegalArgumentException("Member speciesId cannot be null or blank.");
        }
        if (level < 1) {
            throw new IllegalArgumentException("Member level must be at least 1.");
        }
    }
}
