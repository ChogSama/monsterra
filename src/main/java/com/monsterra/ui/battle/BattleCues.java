package com.monsterra.ui.battle;

import com.monsterra.domain.model.battle.BattleEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the events of a turn that the real engine already resolved into an ordered list of screen
 * cues, with the engine's English descriptions rewritten in Vietnamese. Pure logic (no JavaFX).
 * HP bars are stepped from the amounts named in the descriptions, so the screen can replay the
 * turn even though the monsters already hold their final HP.
 */
final class BattleCues {
    sealed interface Cue {
        record Say(String text) implements Cue {
        }

        /** {@code type} is the move's type, or null when unknown (plain lunge). */
        record Lunge(String actorId, com.monsterra.domain.model.monster.Type type) implements Cue {
            Lunge(String actorId) {
                this(actorId, null);
            }
        }

        record Hit(String targetId) implements Cue {
        }

        record Hp(String monsterId, int hp) implements Cue {
        }

        record Faint(String monsterId) implements Cue {
        }

        record SendOut(String monsterId) implements Cue {
        }

        record BallThrow(boolean caught) implements Cue {
        }

        record Flee() implements Cue {
        }
    }

    private static final Pattern USED = Pattern.compile("^(.+) used (.+)!$");
    private static final Pattern TOOK = Pattern.compile("^(.+) took (\\d+) damage(.*)$");
    private static final Pattern EFFECT_DMG = Pattern.compile("^(.+) took (\\d+) (?:effect damage|damage from (\\w+))\\.$");
    private static final Pattern RESTORED = Pattern.compile("restored (\\d+) HP");
    private static final Pattern SWITCHED = Pattern.compile("^(.+) switched to (.+)!$");
    private static final Pattern SENT_OUT = Pattern.compile("^(.+) sent out (.+)!$");
    private static final Pattern ITEM_HEAL = Pattern.compile("^(.+) used (.+), restoring (\\d+) HP to (.+)\\.$");
    private static final Pattern ITEM_ON = Pattern.compile("^(.+) used (.+) on (.+?)[.!]$");
    private static final Pattern THREW = Pattern.compile("^(.+) threw (.+)!$");
    private static final Pattern CAPTURED = Pattern.compile("^(.+) was captured!.*$");
    private static final Pattern MISSED = Pattern.compile("^(.+)'s (.+) missed!$");
    private static final Pattern IMMUNE = Pattern.compile("^It doesn't affect (.+)\\.\\.\\.$");
    private static final Pattern BLOCKED_STATUS = Pattern.compile("^(.+) could not act due to (\\w+)\\.$");
    private static final Pattern SILENCED = Pattern.compile("^(.+) cannot use (.+) while silenced\\.$");
    private static final Pattern SHIELD_ABSORB = Pattern.compile("^(.+)'s shield absorbed (\\d+) damage\\.$");
    private static final Pattern SHIELD_GAIN = Pattern.compile("^(.+) gained a (\\d+) HP shield\\.$");
    private static final Pattern RECOVERED = Pattern.compile("^(.+) recovered from (\\w+)\\.$");
    private static final Pattern STAT_CHANGE = Pattern.compile("^(.+)'s (.+) changed for (.+)\\.$");
    private static final Pattern FAINT_STATUS = Pattern.compile("^(.+) fainted due to (\\w+)\\.$");

    private BattleCues() {
    }

    /**
     * @param events      events of the resolved turn, in order
     * @param hpBefore    HP of every monster that can appear, before the turn
     * @param hpMax       max HP of the same monsters (heals stop there)
     * @param escaped     the turn ended with the player getting away
     */
    static List<Cue> build(List<BattleEvent> events, Map<String, Integer> hpBefore, Map<String, Integer> hpMax,
                           boolean escaped) {
        return build(events, hpBefore, hpMax, escaped, (monsterId, skillName) -> null);
    }

    /** @param typeOf looks up the type of the named skill of a monster (null when unknown) */
    static List<Cue> build(List<BattleEvent> events, Map<String, Integer> hpBefore, Map<String, Integer> hpMax,
                           boolean escaped, java.util.function.BiFunction<String, String, com.monsterra.domain.model.monster.Type> typeOf) {
        List<Cue> cues = new ArrayList<>();
        Map<String, Integer> shown = new HashMap<>(hpBefore);
        boolean captured = events.stream().anyMatch(e -> BattleEvent.TYPE_MONSTER_CAPTURED.equals(e.getEventType()));
        for (int i = 0; i < events.size(); i++) {
            BattleEvent e = events.get(i);
            BattleEvent next = i + 1 < events.size() ? events.get(i + 1) : null;
            String d = e.getDescription() == null ? "" : e.getDescription();
            switch (e.getEventType()) {
                case BattleEvent.TYPE_SKILL_USED -> {
                    cues.add(new Cue.Say(skillUsed(d)));
                    if (next != null && BattleEvent.TYPE_DAMAGE_DEALT.equals(next.getEventType())
                            && e.getSourceMonsterId() != null) {
                        Matcher um = USED.matcher(d);
                        var type = um.matches() ? typeOf.apply(e.getSourceMonsterId(), um.group(2)) : null;
                        cues.add(new Cue.Lunge(e.getSourceMonsterId(), type));
                    }
                }
                case BattleEvent.TYPE_DAMAGE_DEALT -> {
                    String target = e.getTargetMonsterId();
                    cues.add(new Cue.Hit(target));
                    int amount = firstInt(d);
                    int now = Math.max(0, shown.getOrDefault(target, 0) - amount);
                    shown.put(target, now);
                    cues.add(new Cue.Hp(target, now));
                    cues.add(new Cue.Say(damage(d)));
                }
                case BattleEvent.TYPE_HEAL -> {
                    String target = e.getTargetMonsterId();
                    Matcher m = RESTORED.matcher(d);
                    int amount = m.find() ? Integer.parseInt(m.group(1)) : 0;
                    int now = Math.min(shown.getOrDefault(target, 0) + amount, hpMax.getOrDefault(target, Integer.MAX_VALUE));
                    shown.put(target, now);
                    cues.add(new Cue.Hp(target, now));
                    cues.add(new Cue.Say(d.replaceAll("^(.+) restored (\\d+) HP\\.$", "$1 hồi phục $2 HP.")));
                }
                case BattleEvent.TYPE_MONSTER_DEFEATED -> {
                    String target = e.getTargetMonsterId();
                    shown.put(target, 0);
                    cues.add(new Cue.Faint(target));
                    cues.add(new Cue.Say(d.replaceAll("^(.+) fainted!$", "$1 đã kiệt sức!")));
                }
                case BattleEvent.TYPE_MONSTER_SWITCHED -> {
                    cues.add(new Cue.Say(switched(d)));
                    cues.add(new Cue.SendOut(e.getTargetMonsterId()));
                }
                case BattleEvent.TYPE_ITEM_USED -> itemUsed(e, d, captured, shown, hpMax, cues);
                case BattleEvent.TYPE_MONSTER_CAPTURED -> cues.add(new Cue.Say(
                        CAPTURED.matcher(d).replaceAll("$1 đã bị thu phục!")));
                case BattleEvent.TYPE_ESCAPE_ATTEMPTED -> {
                    cues.add(new Cue.Say(d.startsWith("Got away") ? "Bạn đã chạy thoát an toàn!" : "Không thể chạy thoát!"));
                    if (escaped) {
                        cues.add(new Cue.Flee());
                    }
                }
                case BattleEvent.TYPE_ATTACK_MISSED -> cues.add(new Cue.Say(
                        MISSED.matcher(d).replaceAll("Đòn $2 của $1 đã trượt!")));
                case BattleEvent.TYPE_ATTACK_IMMUNE -> cues.add(new Cue.Say(
                        IMMUNE.matcher(d).replaceAll("Không có tác dụng với $1...")));
                case BattleEvent.TYPE_ACTION_BLOCKED -> cues.add(new Cue.Say(blocked(d)));
                case BattleEvent.TYPE_SHIELD_ABSORBED -> cues.add(new Cue.Say(
                        SHIELD_ABSORB.matcher(d).replaceAll("Khiên của $1 hấp thụ $2 sát thương!")));
                case BattleEvent.TYPE_STATUS_APPLIED -> cues.add(new Cue.Say(statusApplied(d)));
                case BattleEvent.TYPE_STATUS_REMOVED -> cues.add(new Cue.Say(
                        RECOVERED.matcher(d).replaceAll("$1 đã hết hiệu ứng $2.")));
                default -> {
                    // BATTLE_STARTED / WON / LOST are handled by the flow itself
                }
            }
        }
        return cues;
    }

    private static void itemUsed(BattleEvent e, String d, boolean captured, Map<String, Integer> shown,
                                 Map<String, Integer> hpMax, List<Cue> cues) {
        Matcher threw = THREW.matcher(d);
        if (threw.matches()) {
            cues.add(new Cue.Say(threw.group(1) + " đã ném " + threw.group(2) + "!"));
            cues.add(new Cue.BallThrow(captured));
            if (!captured) {
                cues.add(new Cue.Say("Quái thú đã thoát ra khỏi cầu!"));
            }
            return;
        }
        Matcher heal = ITEM_HEAL.matcher(d);
        if (heal.matches()) {
            String target = e.getTargetMonsterId();
            int now = Math.min(shown.getOrDefault(target, 0) + Integer.parseInt(heal.group(3)),
                    hpMax.getOrDefault(target, Integer.MAX_VALUE));
            shown.put(target, now);
            cues.add(new Cue.Say(heal.group(1) + " dùng " + heal.group(2) + ", hồi " + heal.group(3)
                    + " HP cho " + heal.group(4) + "."));
            cues.add(new Cue.Hp(target, now));
            return;
        }
        Matcher on = ITEM_ON.matcher(d);
        cues.add(new Cue.Say(on.matches()
                ? on.group(1) + " dùng " + on.group(2) + " cho " + on.group(3) + "."
                : d));
    }

    private static String skillUsed(String d) {
        Matcher m = USED.matcher(d);
        return m.matches() ? m.group(1) + " dùng " + skillName(m.group(2)) + "!" : d;
    }

    /** Names of the generated skills that have no Vietnamese name in the data. */
    static String skillName(String name) {
        return name; // skill names are shown as the data defines them (English)
    }

    private static String damage(String d) {
        Matcher m = TOOK.matcher(d);
        if (m.matches() && !m.group(3).startsWith(" effect") && !m.group(3).startsWith(" from")) {
            String tail = m.group(3);
            StringBuilder s = new StringBuilder(m.group(1) + " mất " + m.group(2) + " HP.");
            if (tail.contains("Critical")) {
                s.append(" Đòn chí mạng!");
            }
            if (tail.contains("super effective")) {
                s.append(" Rất hiệu quả!");
            } else if (tail.contains("not very effective")) {
                s.append(" Không hiệu quả lắm...");
            }
            return s.toString();
        }
        Matcher fx = EFFECT_DMG.matcher(d);
        if (fx.matches()) {
            return fx.group(3) == null
                    ? fx.group(1) + " mất " + fx.group(2) + " HP do hiệu ứng."
                    : fx.group(1) + " mất " + fx.group(2) + " HP vì " + fx.group(3).toLowerCase() + ".";
        }
        return d;
    }

    private static String switched(String d) {
        Matcher m = SWITCHED.matcher(d);
        if (m.matches()) {
            return m.group(1) + " đã đổi sang " + m.group(2) + "!";
        }
        Matcher s = SENT_OUT.matcher(d);
        return s.matches() ? s.group(1) + " gọi " + s.group(2) + " ra trận!" : d;
    }

    private static String blocked(String d) {
        Matcher m = BLOCKED_STATUS.matcher(d);
        if (m.matches()) {
            return m.group(1) + " không thể hành động vì " + m.group(2).toLowerCase() + "!";
        }
        Matcher s = SILENCED.matcher(d);
        return s.matches() ? s.group(1) + " bị câm lặng, không dùng được " + s.group(2) + "!" : d;
    }

    private static String statusApplied(String d) {
        Matcher g = SHIELD_GAIN.matcher(d);
        if (g.matches()) {
            return g.group(1) + " nhận được khiên " + g.group(2) + " HP!";
        }
        Matcher c = STAT_CHANGE.matcher(d);
        return c.matches() ? "Chỉ số của " + c.group(1) + " đã thay đổi!" : d;
    }

    private static int firstInt(String s) {
        Matcher m = Pattern.compile("(\\d+)").matcher(s);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
}
