package com.monsterra.domain.model.monster;

import java.util.List;
import java.util.Objects;

/**
 * Combat ability that can be learned and executed by Monsters.
 */
public class Skill {
    private final String id;
    private final String name;
    private final Type type;
    private final int power;
    private final int accuracy;
    private final String description;
    private final SkillSlot slot;
    private final SkillCategory category;
    private final int initialCooldown;
    private final List<SkillEffect> effects;
    private int cooldown;

    public Skill(String id, String name, Type type, int power, int accuracy, String description) {
        this(id, name, type, power, accuracy, description,
                SkillSlot.SIGNATURE_SKILL, SkillCategory.ATTACK, 0);
    }

    public Skill(
            String id,
            String name,
            Type type,
            int power,
            int accuracy,
            String description,
            SkillSlot slot,
            SkillCategory category,
            int initialCooldown
    ) {
        this(id, name, type, power, accuracy, description, slot, category, initialCooldown, List.of());
    }

    public Skill(
            String id,
            String name,
            Type type,
            int power,
            int accuracy,
            String description,
            SkillSlot slot,
            SkillCategory category,
            int initialCooldown,
            List<SkillEffect> effects
    ) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Skill ID cannot be null or empty.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Skill name cannot be null or empty.");
        }
        if (type == null) {
            throw new IllegalArgumentException("Skill type cannot be null.");
        }
        if (accuracy < 80 || accuracy > 100) {
            throw new IllegalArgumentException("Skill accuracy must be between 80 and 100.");
        }
        if (initialCooldown < 0) {
            throw new IllegalArgumentException("Skill cooldown cannot be negative.");
        }

        this.id = id;
        this.name = name;
        this.type = type;
        this.power = Math.max(0, power);
        this.accuracy = accuracy;
        this.description = description != null ? description : "";
        this.slot = slot != null ? slot : SkillSlot.SIGNATURE_SKILL;
        this.category = category != null ? category : SkillCategory.ATTACK;
        this.initialCooldown = this.slot == SkillSlot.BASIC_ATTACK ? 0 : initialCooldown;
        this.effects = effects == null ? List.of() : List.copyOf(effects);
        if (this.slot == SkillSlot.BASIC_ATTACK
                && (this.accuracy != 100 || this.category != SkillCategory.ATTACK || !this.effects.isEmpty())) {
            throw new IllegalArgumentException("Basic Attack must be an effect-free 100% accuracy Attack skill.");
        }
        if (this.category == SkillCategory.SUPPORT && (this.power != 0 || this.effects.isEmpty())) {
            throw new IllegalArgumentException("Support skills require zero power and at least one effect.");
        }
        if (this.category == SkillCategory.ATTACK && this.power <= 0) {
            throw new IllegalArgumentException("Attack skills must have a positive damage multiplier.");
        }
        this.cooldown = 0;
    }


    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Type getType() {
        return type;
    }

    public int getPower() {
        return power;
    }

    public int getAccuracy() {
        return accuracy;
    }


    public String getDescription() {
        return description;
    }

    public SkillSlot getSlot() {
        return slot;
    }

    public SkillCategory getCategory() {
        return category;
    }

    public int getInitialCooldown() {
        return initialCooldown;
    }

    public List<SkillEffect> getEffects() {
        return effects;
    }

    public int getCooldown() {
        return cooldown;
    }

    public void setCooldown(int cooldown) {
        this.cooldown = Math.clamp(cooldown, 0, initialCooldown);
    }

    public void startCooldown() {
        cooldown = initialCooldown;
    }

    public void reduceCooldown() {
        cooldown = Math.max(0, cooldown - 1);
    }

    public void resetCooldown() {
        cooldown = 0;
    }

    public void initializeBattleCooldown() {
        cooldown = initialCooldown;
    }

    public boolean isUsable() {
        return cooldown == 0;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Skill skill = (Skill) o;
        return Objects.equals(id, skill.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Skill{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", type=" + type +
                ", power=" + power +
                ", accuracy=" + accuracy +
                ", cooldown=" + cooldown +
                '}';
    }
}
