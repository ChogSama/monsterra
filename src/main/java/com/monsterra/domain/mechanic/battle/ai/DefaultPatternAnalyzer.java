package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Type;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Default {@link PatternAnalyzer} that inspects recent observable {@link BattleEvent}s
 * to model player tendencies (preferred skill, preferred elemental type, switch frequency,
 * and aggression score) within a bounded history window.
 */
public class DefaultPatternAnalyzer implements PatternAnalyzer {
    public static final int DEFAULT_MAX_HISTORY_EVENTS = 30;
    private static final String USED_MARKER = " used ";

    private final int maxHistoryEvents;
    private final Map<String, Skill> knownSkillsByName;

    public DefaultPatternAnalyzer() {
        this(DEFAULT_MAX_HISTORY_EVENTS, List.of());
    }

    public DefaultPatternAnalyzer(int maxHistoryEvents, Collection<Skill> knownSkills) {
        this.maxHistoryEvents = Math.max(1, maxHistoryEvents);
        this.knownSkillsByName = new HashMap<>();
        registerSkills(knownSkills);
    }

    private void registerSkills(Collection<Skill> skills) {
        if (skills == null) {
            return;
        }
        for (Skill skill : skills) {
            if (skill != null && skill.getName() != null) {
                knownSkillsByName.put(normalizeKey(skill.getName()), skill);
            }
        }
    }

    @Override
    public PlayerPattern analyze(List<BattleEvent> history) {
        return analyze(history, Set.of(), Set.of(), Map.of());
    }

    /**
     * Snapshot-aware analysis that excludes AI-owned monster events and uses observable
     * active player skills to resolve skill IDs and elemental types accurately.
     *
     * @param snapshot read-only battle snapshot
     * @return recognized player pattern (neutral pattern when history is insufficient)
     */
    public PlayerPattern analyze(BattleSnapshot snapshot) {
        if (snapshot == null) {
            return new PlayerPattern(null, null, 0.0, 0.0);
        }

        Set<String> playerIds = new HashSet<>();
        Map<String, Skill> observableSkills = new HashMap<>(knownSkillsByName);
        Monster player = snapshot.getPlayerMonster();
        if (player != null) {
            playerIds.add(player.getId());
            for (Skill skill : player.getSkills()) {
                if (skill != null && skill.getName() != null) {
                    observableSkills.put(normalizeKey(skill.getName()), skill);
                }
            }
        }

        Set<String> enemyIds = new HashSet<>();
        if (snapshot.getEnemyMonster() != null) {
            enemyIds.add(snapshot.getEnemyMonster().getId());
        }
        for (Monster ally : snapshot.getEnemyTeam()) {
            if (ally != null) {
                enemyIds.add(ally.getId());
            }
        }

        return analyze(snapshot.getBattleHistory(), playerIds, enemyIds, observableSkills);
    }

    /**
     * Analyzes a bounded tail of {@code history}, optionally filtering by known side IDs
     * and resolving skill metadata from {@code extraSkillsByName}.
     */
    public PlayerPattern analyze(
            List<BattleEvent> history,
            Set<String> playerMonsterIds,
            Set<String> enemyMonsterIds,
            Map<String, Skill> extraSkillsByName
    ) {
        if (history == null || history.isEmpty()) {
            return new PlayerPattern(null, null, 0.0, 0.0);
        }

        Map<String, Skill> skillLookup = new HashMap<>(knownSkillsByName);
        if (extraSkillsByName != null) {
            skillLookup.putAll(extraSkillsByName);
        }

        int start = Math.max(0, history.size() - maxHistoryEvents);
        List<BattleEvent> window = history.subList(start, history.size());

        int skillUses = 0;
        int switches = 0;
        int items = 0;
        int escapes = 0;

        Map<String, Integer> skillCounts = new HashMap<>();
        Map<Type, Integer> typeCounts = new HashMap<>();
        String mostRecentTopSkill = null;
        Type mostRecentTopType = null;
        int highestSkillCount = 0;
        int highestTypeCount = 0;

        for (BattleEvent event : window) {
            if (event == null) {
                continue;
            }
            if (isEnemyEvent(event, playerMonsterIds, enemyMonsterIds)) {
                continue;
            }

            switch (event.getEventType()) {
                case BattleEvent.TYPE_SKILL_USED -> {
                    skillUses++;
                    String extractedName = extractSkillName(event.getDescription());
                    if (extractedName != null) {
                        Skill resolved = skillLookup.get(normalizeKey(extractedName));
                        String skillKey = resolved != null ? resolved.getId() : extractedName;
                        int count = skillCounts.merge(skillKey, 1, Integer::sum);
                        if (count >= highestSkillCount) {
                            highestSkillCount = count;
                            mostRecentTopSkill = skillKey;
                        }

                        if (resolved != null) {
                            int tCount = typeCounts.merge(resolved.getType(), 1, Integer::sum);
                            if (tCount >= highestTypeCount) {
                                highestTypeCount = tCount;
                                mostRecentTopType = resolved.getType();
                            }
                        }
                    }
                }
                case BattleEvent.TYPE_MONSTER_SWITCHED -> {
                    if (isVoluntarySwitch(event)) {
                        switches++;
                    }
                }
                case BattleEvent.TYPE_ITEM_USED -> items++;
                case BattleEvent.TYPE_ESCAPE_ATTEMPTED -> escapes++;
                default -> {
                    // Outcome/status log events do not represent separate player action choices.
                }
            }
        }

        int totalDecisions = skillUses + switches + items + escapes;
        if (totalDecisions == 0) {
            return new PlayerPattern(null, null, 0.0, 0.0);
        }

        double switchFrequency = (double) switches / totalDecisions;
        double aggressionScore = (double) skillUses / totalDecisions;
        return new PlayerPattern(mostRecentTopType, mostRecentTopSkill, switchFrequency, aggressionScore);
    }

    /**
     * Counts how many player decision events exist inside the current observation window.
     */
    public int countObservedPlayerActions(BattleSnapshot snapshot) {
        if (snapshot == null || snapshot.getBattleHistory().isEmpty()) {
            return 0;
        }
        Set<String> playerIds = new HashSet<>();
        if (snapshot.getPlayerMonster() != null) {
            playerIds.add(snapshot.getPlayerMonster().getId());
        }
        Set<String> enemyIds = new HashSet<>();
        if (snapshot.getEnemyMonster() != null) {
            enemyIds.add(snapshot.getEnemyMonster().getId());
        }
        for (Monster ally : snapshot.getEnemyTeam()) {
            if (ally != null) {
                enemyIds.add(ally.getId());
            }
        }

        List<BattleEvent> history = snapshot.getBattleHistory();
        int start = Math.max(0, history.size() - maxHistoryEvents);
        int count = 0;
        for (BattleEvent event : history.subList(start, history.size())) {
            if (event == null || isEnemyEvent(event, playerIds, enemyIds)) {
                continue;
            }
            switch (event.getEventType()) {
                case BattleEvent.TYPE_SKILL_USED, BattleEvent.TYPE_ITEM_USED, BattleEvent.TYPE_ESCAPE_ATTEMPTED -> count++;
                case BattleEvent.TYPE_MONSTER_SWITCHED -> {
                    if (isVoluntarySwitch(event)) {
                        count++;
                    }
                }
                default -> {
                    // Ignored
                }
            }
        }
        return count;
    }

    private boolean isEnemyEvent(BattleEvent event, Set<String> playerIds, Set<String> enemyIds) {
        String source = event.getSourceMonsterId();
        String target = event.getTargetMonsterId();
        if (BattleEvent.TYPE_MONSTER_SWITCHED.equals(event.getEventType())) {
            if (target != null && !enemyIds.isEmpty() && enemyIds.contains(target)) {
                return true;
            }
            return source != null && !enemyIds.isEmpty() && enemyIds.contains(source);
        }
        if (source != null && !enemyIds.isEmpty() && enemyIds.contains(source)) {
            return true;
        }
        // If playerIds is known and enemyIds wasn't complete, rely on enemyIds exclusion rather than
        // dropping earlier switched-out player monsters whose IDs aren't currently active.
        return false;
    }

    private boolean isVoluntarySwitch(BattleEvent event) {
        String desc = event.getDescription();
        if (desc == null || desc.isBlank()) {
            return true;
        }
        String lower = desc.toLowerCase(Locale.ROOT);
        // Forced replacement after faint emits "<Trainer> sent out <Monster>!"
        return !lower.contains("sent out ");
    }

    static String extractSkillName(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        int markerIdx = description.indexOf(USED_MARKER);
        if (markerIdx < 0) {
            return null;
        }
        String raw = description.substring(markerIdx + USED_MARKER.length()).trim();
        while (raw.endsWith("!") || raw.endsWith(".")) {
            raw = raw.substring(0, raw.length() - 1).trim();
        }
        return raw.isEmpty() ? null : raw;
    }

    private static String normalizeKey(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
