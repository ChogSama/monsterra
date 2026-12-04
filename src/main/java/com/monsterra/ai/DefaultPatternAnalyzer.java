package com.monsterra.ai;

import com.monsterra.model.battle.BattleEvent;
import com.monsterra.model.monster.Type;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Analyzes recent combat events to model player tendencies such as aggression,
 * switching frequency, and most-used skill.
 */
public class DefaultPatternAnalyzer implements PatternAnalyzer {

    private static final int MAX_HISTORY_WINDOW = 30;

    @Override
    public PlayerPattern analyze(List<BattleEvent> history) {
        if (history == null || history.isEmpty()) {
            return new PlayerPattern(null, null, 0.0, 0.5);
        }

        int startIndex = Math.max(0, history.size() - MAX_HISTORY_WINDOW);
        List<BattleEvent> window = history.subList(startIndex, history.size());

        int skillCount = 0;
        int switchCount = 0;
        int itemCount = 0;
        Map<String, Integer> skillNameCounts = new HashMap<>();

        for (BattleEvent event : window) {
            if (event == null) {
                continue;
            }
            switch (event.getEventType()) {
                case BattleEvent.TYPE_SKILL_USED -> {
                    skillCount++;
                    String skillName = extractSkillName(event.getDescription());
                    if (skillName != null) {
                        skillNameCounts.merge(skillName, 1, Integer::sum);
                    }
                }
                case BattleEvent.TYPE_MONSTER_SWITCHED -> switchCount++;
                case BattleEvent.TYPE_ITEM_USED -> itemCount++;
                default -> {
                    // Other informational events do not shift action-frequency ratios
                }
            }
        }

        int totalActions = skillCount + switchCount + itemCount;
        if (totalActions == 0) {
            return new PlayerPattern(null, null, 0.0, 0.5);
        }

        double switchFrequency = (double) switchCount / totalActions;
        double aggressionScore = (double) skillCount / totalActions;
        String preferredSkill = skillNameCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        Type preferredType = inferTypeFromSkillName(preferredSkill);
        return new PlayerPattern(preferredType, preferredSkill, switchFrequency, aggressionScore);
    }

    private static String extractSkillName(String description) {
        if (description == null) {
            return null;
        }
        int usedIdx = description.indexOf(" used ");
        if (usedIdx < 0) {
            return null;
        }
        String tail = description.substring(usedIdx + " used ".length()).trim();
        if (tail.endsWith("!")) {
            tail = tail.substring(0, tail.length() - 1).trim();
        }
        return tail.isBlank() ? null : tail;
    }

    private static Type inferTypeFromSkillName(String skillName) {
        if (skillName == null) {
            return null;
        }
        String lower = skillName.toLowerCase();
        if (lower.contains("flame") || lower.contains("ember") || lower.contains("fire") || lower.contains("blaze")) {
            return Type.FIRE;
        }
        if (lower.contains("aqua") || lower.contains("water") || lower.contains("hydro") || lower.contains("tidal")) {
            return Type.WATER;
        }
        if (lower.contains("leaf") || lower.contains("vine") || lower.contains("thorn") || lower.contains("grass")) {
            return Type.GRASS;
        }
        if (lower.contains("spark") || lower.contains("thunder") || lower.contains("volt") || lower.contains("storm")) {
            return Type.ELECTRIC;
        }
        if (lower.contains("rock") || lower.contains("quake") || lower.contains("earth") || lower.contains("stone")) {
            return Type.EARTH;
        }
        if (lower.contains("gust") || lower.contains("wind") || lower.contains("aero") || lower.contains("gale")) {
            return Type.AIR;
        }
        if (lower.contains("light") || lower.contains("flash") || lower.contains("radiant")) {
            return Type.LIGHT;
        }
        if (lower.contains("shadow") || lower.contains("dark") || lower.contains("night")) {
            return Type.DARK;
        }
        return null;
    }
}
