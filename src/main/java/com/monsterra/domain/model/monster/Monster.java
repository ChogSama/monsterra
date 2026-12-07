package com.monsterra.domain.model.monster;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Represents an individual Monster instance owned by a Trainer or encountered in the wild.
 */
public class Monster {
    public static final int MAX_SKILLS = 3;

    private final String id;
    private Species species;
    private String nickname;
    private int level;
    private int ascensionPhase;
    private int experience;
    private int currentHp;
    private Stats stats;
    private final List<Skill> skills;
    private final Map<StatusEffect, Integer> statusEffects = new EnumMap<>(StatusEffect.class);
    private final Map<StatusEffect, Double> statusEffectValues = new EnumMap<>(StatusEffect.class);

    public Monster(String id, Species species, String nickname, int level, int experience, Stats stats, List<Skill> initialSkills) {
        this(id, species, nickname, level, experience, stats, initialSkills, 0);
    }

    public Monster(String id, Species species, String nickname, int level, int experience, Stats stats,
                   List<Skill> initialSkills, int ascensionPhase) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Monster ID cannot be null or empty.");
        }
        if (species == null) {
            throw new IllegalArgumentException("Species cannot be null.");
        }
        if (level < 1) {
            throw new IllegalArgumentException("Monster level must be at least 1.");
        }

        this.id = id;
        this.species = species;
        this.nickname = (nickname != null && !nickname.isBlank()) ? nickname : species.getName();
        this.level = level;
        setAscensionPhase(ascensionPhase);
        this.experience = Math.max(0, experience);
        this.stats = stats != null ? stats : species.getBaseStats();
        this.currentHp = this.stats.getMaxHp();
        this.skills = new ArrayList<>();
        if (initialSkills != null) {
            for (Skill skill : initialSkills) {
                if (this.skills.size() < MAX_SKILLS && skill != null
                        && (skill.getSlot() != SkillSlot.SPECIES_SKILL || this.ascensionPhase >= 1)) {
                    this.skills.add(copySkill(skill));
                }
            }
        }
    }

    public Monster createBattleInstance() {
        List<Skill> templateSkills = species.getLearnableSkills().stream()
                .map(Monster::copySkill)
                .toList();
        Species battleSpecies = new Species(
                species.getId(),
                species.getName(),
                species.getBaseStats(),
                species.getTypes(),
                templateSkills,
                species.getDescription(),
                species.getTier()
        );
        List<Skill> battleSkills = skills.stream()
                .map(Monster::copySkill)
                .toList();
        Monster copy = new Monster(id, battleSpecies, nickname, level, experience, stats, battleSkills, ascensionPhase);
        copy.currentHp = currentHp; // the fight starts with the HP the monster really has
        return copy;
    }

    private static Skill copySkill(Skill skill) {
        Skill copiedSkill = new Skill(
                skill.getId(),
                skill.getName(),
                skill.getType(),
                skill.getPower(),
                skill.getAccuracy(),
                skill.getDescription(),
                skill.getSlot(),
                skill.getCategory(),
                skill.getInitialCooldown(),
                skill.getEffects()
        );
        copiedSkill.setCooldown(skill.getCooldown());
        return copiedSkill;
    }

    public Monster(String id, Species species, int level) {
        this(id, species, species.getName(), level, 0, species.getBaseStats(), species.getLearnableSkills());
    }

    public String getId() {
        return id;
    }

    public Species getSpecies() {
        return species;
    }

    public void setSpecies(Species species) {
        if (species != null) {
            this.species = species;
        }
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        if (nickname != null && !nickname.isBlank()) {
            this.nickname = nickname;
        }
    }

    public int getLevel() {
        return level;
    }

    public int getAscensionPhase() {
        return ascensionPhase;
    }

    public void setAscensionPhase(int ascensionPhase) {
        if (ascensionPhase < 0 || ascensionPhase > 5) {
            throw new IllegalArgumentException("Ascension phase must be between 0 and 5.");
        }
        this.ascensionPhase = ascensionPhase;
        if (this.skills != null && ascensionPhase >= 1
                && this.skills.stream().noneMatch(skill -> skill.getSlot() == SkillSlot.SPECIES_SKILL)) {
            species.getLearnableSkills().stream()
                    .filter(skill -> skill.getSlot() == SkillSlot.SPECIES_SKILL)
                    .findFirst()
                    .filter(skill -> this.skills.size() < MAX_SKILLS)
                    .map(Monster::copySkill)
                    .ifPresent(this.skills::add);
        }
    }

    public int getLevelCap() {
        return ascensionPhase == 5 ? 100 : (ascensionPhase + 1) * 20;
    }

    public void setLevel(int level) {
        if (level >= 1) {
            this.level = level;
        }
    }

    public int getExperience() {
        return experience;
    }

    public void setExperience(int experience) {
        this.experience = Math.max(0, experience);
    }

    public void addExperience(int amount) {
        if (amount > 0) {
            this.experience += amount;
        }
    }

    public int getCurrentHp() {
        return currentHp;
    }

    public void setCurrentHp(int currentHp) {
        this.currentHp = Math.clamp(currentHp, 0, stats.getMaxHp());
    }

    public void setCurrentHp(int currentHp, int effectiveMaxHp) {
        this.currentHp = Math.clamp(currentHp, 0, Math.max(0, effectiveMaxHp));
    }

    public int getMaxHp() {
        return stats.getMaxHp();
    }

    public Stats getStats() {
        return stats;
    }

    public void setStats(Stats stats) {
        if (stats != null) {
            this.stats = stats;
            if (this.currentHp > stats.getMaxHp()) {
                this.currentHp = stats.getMaxHp();
            }
        }
    }

    public List<Skill> getSkills() {
        return Collections.unmodifiableList(skills);
    }

    public boolean learnSkill(Skill skill) {
        if (skill == null || skills.contains(skill)) {
            return false;
        }
        if (skill.getSlot() == SkillSlot.SPECIES_SKILL && ascensionPhase < 1) {
            return false;
        }
        if (skills.size() < MAX_SKILLS) {
            return skills.add(skill);
        }
        return false;
    }

    public boolean replaceSkill(int slotIndex, Skill newSkill) {
        if (slotIndex >= 0 && slotIndex < skills.size() && newSkill != null
                && newSkill.getSlot() == skills.get(slotIndex).getSlot()
                && (newSkill.getSlot() != SkillSlot.SPECIES_SKILL || ascensionPhase >= 1)) {
            skills.set(slotIndex, newSkill);
            return true;
        }
        return false;
    }

    public boolean equipSpeciesSkill(String skillId) {
        if (ascensionPhase < 1 || skillId == null || skillId.isBlank()) {
            return false;
        }
        Skill speciesSkill = species.getLearnableSkills().stream()
                .filter(skill -> skill.getSlot() == SkillSlot.SPECIES_SKILL && skill.getId().equals(skillId))
                .findFirst()
                .orElse(null);
        if (speciesSkill == null) {
            return false;
        }
        int existingSlot = -1;
        for (int i = 0; i < skills.size(); i++) {
            if (skills.get(i).getSlot() == SkillSlot.SPECIES_SKILL) {
                existingSlot = i;
                break;
            }
        }
        Skill equippedSkill = copySkill(speciesSkill);
        if (existingSlot >= 0) {
            skills.set(existingSlot, equippedSkill);
            return true;
        }
        return skills.size() < MAX_SKILLS && skills.add(equippedSkill);
    }

    public boolean forgetSkill(String skillId) {
        return skills.removeIf(skill -> skill.getId().equals(skillId));
    }

    public StatusEffect getStatusEffect() {
        return statusEffects.keySet().stream().findFirst().orElse(StatusEffect.NONE);
    }

    public void setStatusEffect(StatusEffect statusEffect) {
        this.statusEffects.clear();
        if (statusEffect != null && statusEffect != StatusEffect.NONE) {
            this.statusEffects.put(statusEffect, -1);
            this.statusEffectValues.put(statusEffect, 0.0);
        }
    }

    public Set<StatusEffect> getStatusEffects() {
        if (statusEffects.isEmpty()) {
            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(statusEffects.keySet()));
    }

    public boolean hasStatusEffect(StatusEffect statusEffect) {
        return statusEffect != null && statusEffects.containsKey(statusEffect);
    }

    public int getStatusEffectDuration(StatusEffect statusEffect) {
        return statusEffects.getOrDefault(statusEffect, 0);
    }

    public double getStatusEffectValue(StatusEffect statusEffect) {
        return statusEffectValues.getOrDefault(statusEffect, 0.0);
    }

    public boolean addStatusEffect(StatusEffect statusEffect, int duration) {
        return addStatusEffect(statusEffect, duration, 0.0);
    }

    public boolean addStatusEffect(StatusEffect statusEffect, int duration, double value) {
        if (statusEffect == null || statusEffect == StatusEffect.NONE || duration == 0 || duration < -1
                || value < 0.0 || statusEffects.containsKey(statusEffect)) {
            return false;
        }
        statusEffects.put(statusEffect, duration);
        statusEffectValues.put(statusEffect, value);
        return true;
    }

    public boolean removeStatusEffect(StatusEffect statusEffect) {
        statusEffectValues.remove(statusEffect);
        return statusEffects.remove(statusEffect) != null;
    }

    public void decrementStatusEffectDurations() {
        statusEffects.replaceAll((effect, duration) -> duration > 0 ? duration - 1 : duration);
        statusEffects.entrySet().removeIf(entry -> {
            if (entry.getValue() != 0) {
                return false;
            }
            statusEffectValues.remove(entry.getKey());
            return true;
        });
    }

    public boolean isFainted() {
        return currentHp <= 0;
    }

    public boolean canFight() {
        return !isFainted();
    }

    public int takeDamage(int damage) {
        if (damage <= 0) {
            return 0;
        }
        int effectiveDamage = Math.min(currentHp, damage);
        currentHp -= effectiveDamage;
        return effectiveDamage;
    }

    public int heal(int amount) {
        return heal(amount, stats.getMaxHp());
    }

    public int heal(int amount, int effectiveMaxHp) {
        if (amount <= 0 || isFainted()) {
            return 0;
        }
        int initialHp = currentHp;
        currentHp = Math.min(Math.max(0, effectiveMaxHp), currentHp + amount);
        return currentHp - initialHp;
    }

    /**
     * Takes back what happened to this monster's battle copy: its remaining HP carries over, while
     * statuses and skill cooldowns end with the battle. Nothing heals just because a battle ended.
     */
    public void syncFromBattle(Monster battleCopy) {
        currentHp = Math.clamp(battleCopy.getCurrentHp(), 0, stats.getMaxHp());
        statusEffects.clear();
        statusEffectValues.clear();
        for (Skill skill : skills) {
            skill.resetCooldown();
        }
    }

    public void fullRestore() {
        currentHp = stats.getMaxHp();
        statusEffects.clear();
        statusEffectValues.clear();
        for (Skill skill : skills) {
            skill.resetCooldown();
        }
    }

    public List<Type> getTypes() {
        return species.getTypes();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Monster monster = (Monster) o;
        return Objects.equals(id, monster.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Monster{" +
                "id='" + id + '\'' +
                ", nickname='" + nickname + '\'' +
                ", species=" + species.getName() +
                ", level=" + level +
                ", hp=" + currentHp + "/" + stats.getMaxHp() +
                ", status=" + statusEffects +
                '}';
    }
}
