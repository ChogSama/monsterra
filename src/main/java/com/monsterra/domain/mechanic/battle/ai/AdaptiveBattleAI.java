package com.monsterra.domain.mechanic.battle.ai;

import com.monsterra.domain.exception.BattleException;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleType;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Adaptive {@link BattleAI} supporting MONSTERRA's encounter tiers:
 * <ul>
 *   <li>Wild Monsters ({@link BattleType#WILD} / {@link Difficulty#EASY}): instinctual skill selection with randomness.</li>
 *   <li>NPC Trainers ({@link BattleType#TRAINER} / {@link Difficulty#NORMAL}): tactical HP, type, STAB, item, and basic switch logic.</li>
 *   <li>Gym Leaders &amp; Bosses ({@link BattleType#GYM} / {@link Difficulty#HARD}, {@link BattleType#BOSS} / {@link Difficulty#BOSS}):
 *       full adaptive play combining {@link PatternAnalyzer} counter-prediction, tactical switching, and lethal optimization.</li>
 * </ul>
 */
public class AdaptiveBattleAI implements BattleAI {
    private static final double VIABLE_SCORE_THRESHOLD = -400.0;

    private final Difficulty defaultDifficulty;
    private final boolean inferDifficultyFromBattleType;
    private final PatternAnalyzer patternAnalyzer;
    private final ActionEvaluator actionEvaluator;
    private final Random random;

    /**
     * Creates an adaptive AI that dynamically selects its difficulty profile from
     * {@link BattleSnapshot#getBattleType()} (falling back to {@link Difficulty#NORMAL} if unset).
     */
    public AdaptiveBattleAI() {
        this(Difficulty.NORMAL, true, new DefaultPatternAnalyzer(), new DefaultActionEvaluator(), new Random());
    }

    /**
     * Creates an adaptive AI pinned to a specific {@link Difficulty}.
     */
    public AdaptiveBattleAI(Difficulty difficulty) {
        this(difficulty, false, new DefaultPatternAnalyzer(), new DefaultActionEvaluator(), new Random());
    }

    public AdaptiveBattleAI(Difficulty difficulty, Random random) {
        this(difficulty, false, new DefaultPatternAnalyzer(), new DefaultActionEvaluator(), random);
    }

    public AdaptiveBattleAI(
            Difficulty defaultDifficulty,
            boolean inferDifficultyFromBattleType,
            PatternAnalyzer patternAnalyzer,
            ActionEvaluator actionEvaluator,
            Random random
    ) {
        this.defaultDifficulty = Objects.requireNonNull(defaultDifficulty, "Default difficulty cannot be null.");
        this.inferDifficultyFromBattleType = inferDifficultyFromBattleType;
        this.patternAnalyzer = Objects.requireNonNull(patternAnalyzer, "PatternAnalyzer cannot be null.");
        this.actionEvaluator = Objects.requireNonNull(actionEvaluator, "ActionEvaluator cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public BattleAction chooseAction(BattleSnapshot snapshot) {
        return evaluateAndSelect(snapshot).action();
    }

    /**
     * Evaluates the snapshot and returns the chosen {@link ActionScore} including score and diagnostic reason.
     */
    public ActionScore evaluateAndSelect(BattleSnapshot snapshot) {
        if (snapshot == null || snapshot.getLegalActions().isEmpty()) {
            throw new BattleException("AI_NO_LEGAL_ACTIONS: Cannot choose an action when legal actions are empty.");
        }

        List<BattleAction> legalActions = snapshot.getLegalActions();
        Difficulty effectiveDifficulty = resolveDifficulty(snapshot);
        AIStrategyProfile profile = AIStrategyProfile.forDifficulty(effectiveDifficulty);

        try {
            PlayerPattern pattern = resolvePattern(snapshot, profile);
            List<ActionScore> scored = actionEvaluator.evaluate(snapshot, pattern, profile);
            if (scored == null || scored.isEmpty()) {
                BattleAction fallback = selectDeterministicFallback(legalActions);
                return new ActionScore(fallback, 0.0, "Fallback: evaluator returned empty list.");
            }
            return selectFromScored(scored, legalActions, profile);
        } catch (RuntimeException ex) {
            BattleAction fallback = selectDeterministicFallback(legalActions);
            return new ActionScore(fallback, 0.0, "Fallback due to evaluator failure: " + ex.getMessage());
        }
    }

    public Difficulty getDefaultDifficulty() {
        return defaultDifficulty;
    }

    public Difficulty resolveDifficulty(BattleSnapshot snapshot) {
        if (!inferDifficultyFromBattleType || snapshot == null || snapshot.getBattleType() == null) {
            return defaultDifficulty;
        }
        return mapBattleTypeToDifficulty(snapshot.getBattleType());
    }

    public static Difficulty mapBattleTypeToDifficulty(BattleType battleType) {
        if (battleType == null) {
            return Difficulty.NORMAL;
        }
        return switch (battleType) {
            case WILD -> Difficulty.EASY;
            case TRAINER -> Difficulty.NORMAL;
            case GYM -> Difficulty.HARD;
            case BOSS -> Difficulty.BOSS;
        };
    }

    private PlayerPattern resolvePattern(BattleSnapshot snapshot, AIStrategyProfile profile) {
        if (profile.getPatternWeight() <= 0.0 || snapshot.getBattleHistory().isEmpty()) {
            return new PlayerPattern(null, null, 0.0, 0.0);
        }

        if (patternAnalyzer instanceof DefaultPatternAnalyzer defaultAnalyzer) {
            int observedActions = defaultAnalyzer.countObservedPlayerActions(snapshot);
            if (observedActions < profile.getMinHistoryForAdaptation()) {
                return new PlayerPattern(null, null, 0.0, 0.0);
            }
            return defaultAnalyzer.analyze(snapshot);
        }

        if (snapshot.getBattleHistory().size() < profile.getMinHistoryForAdaptation()) {
            return new PlayerPattern(null, null, 0.0, 0.0);
        }
        return patternAnalyzer.analyze(snapshot.getBattleHistory());
    }

    private ActionScore selectFromScored(
            List<ActionScore> scored,
            List<BattleAction> legalActions,
            AIStrategyProfile profile
    ) {
        List<ActionScore> legalScored = scored.stream()
                .filter(item -> item != null && legalActions.contains(item.action()))
                .toList();

        if (legalScored.isEmpty()) {
            BattleAction fallback = selectDeterministicFallback(legalActions);
            return new ActionScore(fallback, 0.0, "Fallback: no evaluated action matched legalActions.");
        }

        // For Wild/EASY monsters, constrain to SKILL actions whenever available so wild encounters stay instinctual.
        List<ActionScore> tierPool = legalScored;
        if (profile.getDifficulty() == Difficulty.EASY) {
            List<ActionScore> skillsOnly = legalScored.stream()
                    .filter(s -> s.action().getType() == ActionType.SKILL)
                    .toList();
            if (!skillsOnly.isEmpty()) {
                tierPool = skillsOnly;
            }
        }

        List<ActionScore> viable = tierPool.stream()
                .filter(s -> s.score() > VIABLE_SCORE_THRESHOLD)
                .toList();
        if (viable.isEmpty()) {
            viable = tierPool;
        }

        if (profile.getRandomness() <= 0.0 || viable.size() == 1) {
            return viable.getFirst();
        }

        ActionScore top = viable.getFirst();
        ActionScore second = viable.get(1);

        return switch (profile.getDifficulty()) {
            case EASY -> sampleSoftmax(viable, 45.0 * profile.getRandomness());
            case NORMAL -> {
                if ((top.score() - second.score()) >= 18.0) {
                    yield top;
                }
                List<ActionScore> topPair = viable.subList(0, Math.min(2, viable.size()));
                yield sampleSoftmax(topPair, 12.0 * profile.getRandomness() + 2.0);
            }
            case HARD -> {
                if ((top.score() - second.score()) >= 3.0) {
                    yield top;
                }
                List<ActionScore> topPair = viable.subList(0, Math.min(2, viable.size()));
                yield sampleSoftmax(topPair, 2.5);
            }
            case BOSS -> top;
        };
    }

    private ActionScore sampleSoftmax(List<ActionScore> candidates, double temperature) {
        double safeTemp = Math.max(0.5, temperature);
        double maxScore = candidates.getFirst().score();
        double[] weights = new double[candidates.size()];
        double totalWeight = 0.0;

        for (int i = 0; i < candidates.size(); i++) {
            double exponent = Math.clamp((candidates.get(i).score() - maxScore) / safeTemp, -20.0, 0.0);
            weights[i] = Math.exp(exponent);
            totalWeight += weights[i];
        }

        if (totalWeight <= 0.0 || !Double.isFinite(totalWeight)) {
            return candidates.getFirst();
        }

        double roll = random.nextDouble() * totalWeight;
        double cumulative = 0.0;
        for (int i = 0; i < candidates.size(); i++) {
            cumulative += weights[i];
            if (roll <= cumulative) {
                return candidates.get(i);
            }
        }
        return candidates.getFirst();
    }

    static BattleAction selectDeterministicFallback(List<BattleAction> legalActions) {
        return legalActions.stream()
                .filter(action -> action != null && action.getType() == ActionType.SKILL)
                .findFirst()
                .orElse(legalActions.getFirst());
    }
}
