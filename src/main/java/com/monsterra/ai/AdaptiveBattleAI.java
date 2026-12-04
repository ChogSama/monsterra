package com.monsterra.ai;

import com.monsterra.exception.BattleException;
import com.monsterra.model.battle.BattleAction;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Adaptive {@link BattleAI} implementation supporting {@link Difficulty} profiles,
 * player behavior analysis via {@link PatternAnalyzer}, and deterministic fallback safety.
 */
public class AdaptiveBattleAI implements BattleAI {

    private final Difficulty defaultDifficulty;
    private final PatternAnalyzer patternAnalyzer;
    private final ActionEvaluator actionEvaluator;
    private final Random random;

    public AdaptiveBattleAI() {
        this(Difficulty.NORMAL, new DefaultPatternAnalyzer(), new ActionEvaluator(), new Random());
    }

    public AdaptiveBattleAI(Difficulty defaultDifficulty) {
        this(defaultDifficulty, new DefaultPatternAnalyzer(), new ActionEvaluator(), new Random());
    }

    public AdaptiveBattleAI(Difficulty defaultDifficulty, Random random) {
        this(defaultDifficulty, new DefaultPatternAnalyzer(), new ActionEvaluator(), random);
    }

    public AdaptiveBattleAI(
            Difficulty defaultDifficulty,
            PatternAnalyzer patternAnalyzer,
            ActionEvaluator actionEvaluator,
            Random random
    ) {
        this.defaultDifficulty = defaultDifficulty != null ? defaultDifficulty : Difficulty.NORMAL;
        this.patternAnalyzer = Objects.requireNonNull(patternAnalyzer, "PatternAnalyzer cannot be null.");
        this.actionEvaluator = Objects.requireNonNull(actionEvaluator, "ActionEvaluator cannot be null.");
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    @Override
    public BattleAction chooseAction(BattleSnapshot snapshot) {
        if (snapshot == null || snapshot.getLegalActions() == null || snapshot.getLegalActions().isEmpty()) {
            throw new BattleException("AI_NO_LEGAL_ACTIONS: No legal actions provided to BattleAI.");
        }

        List<BattleAction> legalActions = snapshot.getLegalActions();
        Difficulty effectiveDifficulty = snapshot.getDifficulty() != null ? snapshot.getDifficulty() : defaultDifficulty;

        try {
            return switch (effectiveDifficulty) {
                case EASY -> chooseEasy(legalActions);
                case NORMAL -> chooseScored(snapshot, legalActions, null, false);
                case HARD, BOSS -> chooseAdaptive(snapshot, legalActions);
            };
        } catch (RuntimeException ex) {
            return actionEvaluator.deterministicFallback(legalActions);
        }
    }

    private BattleAction chooseEasy(List<BattleAction> legalActions) {
        if (legalActions.size() == 1) {
            return legalActions.getFirst();
        }
        int index = random.nextInt(legalActions.size());
        return legalActions.get(index);
    }

    private BattleAction chooseAdaptive(BattleSnapshot snapshot, List<BattleAction> legalActions) {
        PlayerPattern pattern = patternAnalyzer.analyze(snapshot.getBattleHistory());
        return chooseScored(snapshot, legalActions, pattern, true);
    }

    private BattleAction chooseScored(
            BattleSnapshot snapshot,
            List<BattleAction> legalActions,
            PlayerPattern pattern,
            boolean hardMode
    ) {
        return legalActions.stream()
                .max(Comparator.comparingDouble(action -> actionEvaluator.score(snapshot, action, pattern, hardMode)))
                .orElseGet(() -> actionEvaluator.deterministicFallback(legalActions));
    }

    public Difficulty getDefaultDifficulty() {
        return defaultDifficulty;
    }
}
