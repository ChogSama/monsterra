package com.monsterra.domain.mechanic.progression;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Creates valid {@link Monster} instances with level-scaled stats and independent {@link Skill} copies.
 */
public class MonsterFactory {

    private final ProgressionService progressionService;

    public MonsterFactory(ProgressionService progressionService) {
        this.progressionService = Objects.requireNonNull(progressionService, "ProgressionService cannot be null.");
    }

    public Monster createMonster(Species species, int level) {
        return createMonster("mon-" + UUID.randomUUID().toString().substring(0, 8), species, species.getName(), level);
    }

    public Monster createMonster(String monsterId, Species species, String nickname, int level) {
        Objects.requireNonNull(species, "Species cannot be null.");
        Stats derivedStats = progressionService.statsForLevel(species, level);
        List<Skill> freshSkills = copyUpToMaxSkills(species.getLearnableSkills());
        return new Monster(monsterId, species, nickname, level, 0, derivedStats, freshSkills);
    }

    public static List<Skill> copyUpToMaxSkills(List<Skill> sourceSkills) {
        if (sourceSkills == null || sourceSkills.isEmpty()) {
            return List.of();
        }
        List<Skill> copies = new ArrayList<>();
        for (Skill skill : sourceSkills) {
            if (skill == null) {
                continue;
            }
            if (copies.size() >= Monster.MAX_SKILLS) {
                break;
            }
            copies.add(copySkill(skill));
        }
        return copies;
    }

    public static Skill copySkill(Skill source) {
        Skill copy = new Skill(
                source.getId(),
                source.getName(),
                source.getType(),
                source.getPower(),
                source.getAccuracy(),
                source.getDescription(),
                source.getSlot(),
                source.getCategory(),
                source.getInitialCooldown(),
                source.getEffects()
        );
        copy.setCooldown(source.getCooldown());
        return copy;
    }
}
