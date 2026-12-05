package com.monsterra.domain.mechanic.battle.calculator;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;

/**
 * Strategy interface for determining whether a skill hits its target.
 */
public interface AccuracyCalculator {

    /**
     * Evaluates whether an attack by {@code attacker} using {@code skill} hits {@code defender}.
     *
     * @param attacker attacking monster
     * @param defender defending monster
     * @param skill skill being executed
     * @return true if the skill hits, false if it misses
     */
    boolean isHit(Monster attacker, Monster defender, Skill skill);
}
