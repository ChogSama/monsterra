package com.monsterra.domain.mechanic.battle.engine;

import com.monsterra.domain.exception.BattleException;
import com.monsterra.domain.exception.InvalidActionException;
import com.monsterra.domain.mechanic.battle.ai.BattleAI;
import com.monsterra.domain.mechanic.battle.ai.BattleSnapshot;
import com.monsterra.domain.mechanic.battle.calculator.CaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.DamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.DamageResult;
import com.monsterra.domain.mechanic.battle.calculator.DefaultTurnOrderResolver;
import com.monsterra.domain.mechanic.battle.calculator.RunCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardCaptureCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardDamageCalculator;
import com.monsterra.domain.mechanic.battle.calculator.StandardRunCalculator;
import com.monsterra.domain.mechanic.battle.calculator.TurnOrderResolver;
import com.monsterra.domain.mechanic.battle.rules.BattleRulePolicy;
import com.monsterra.domain.mechanic.battle.rules.CaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.DefaultCaptureHandler;
import com.monsterra.domain.mechanic.battle.rules.InMemoryItemResolver;
import com.monsterra.domain.mechanic.battle.rules.ItemResolver;
import com.monsterra.domain.mechanic.battle.rules.LegalActionProvider;
import com.monsterra.domain.mechanic.battle.rules.StatusEffectProcessor;
import com.monsterra.domain.mechanic.battle.rules.VictoryConditionEvaluator;
import com.monsterra.domain.model.battle.ActionType;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.battle.BattleState;
import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Core pure-Java implementation of {@link BattleEngine}.
 * Coordinates validation, turn order, skill/damage resolution, status effects,
 * capture/run actions, forced switches, and terminal battle results with zero JavaFX dependencies.
 */
public class DefaultBattleEngine implements BattleEngine {
    public static final String EVENT_MONSTER_CAPTURED = BattleEvent.TYPE_MONSTER_CAPTURED;
    public static final String EVENT_ACTION_BLOCKED = BattleEvent.TYPE_ACTION_BLOCKED;
    public static final String EVENT_ATTACK_MISSED = BattleEvent.TYPE_ATTACK_MISSED;
    public static final String EVENT_ATTACK_IMMUNE = BattleEvent.TYPE_ATTACK_IMMUNE;

    private final BattleActionValidator validator;
    private final TurnOrderResolver turnOrderResolver;
    private final DamageCalculator damageCalculator;
    private final CaptureCalculator captureCalculator;
    private final RunCalculator runCalculator;
    private final StatusEffectProcessor statusEffectProcessor;
    private final VictoryConditionEvaluator victoryConditionEvaluator;
    private final LegalActionProvider legalActionProvider;
    private final ItemResolver itemResolver;
    private final CaptureHandler captureHandler;
    private final BattleAI fallbackAi;
    private final Random random;
    private final Map<String, BattleSessionContext> sessions = new HashMap<>();

    public DefaultBattleEngine() {
        this(new Random());
    }

    public DefaultBattleEngine(Random random) {
        this(
                new BattleRulePolicy(),
                new InMemoryItemResolver(),
                new StandardDamageCalculator(random),
                new DefaultTurnOrderResolver(random),
                new StandardCaptureCalculator(random),
                new StandardRunCalculator(random),
                new StatusEffectProcessor(random),
                new DefaultCaptureHandler(),
                null,
                random
        );
    }

    public DefaultBattleEngine(
            BattleRulePolicy rulePolicy,
            ItemResolver itemResolver,
            DamageCalculator damageCalculator,
            TurnOrderResolver turnOrderResolver,
            CaptureCalculator captureCalculator,
            RunCalculator runCalculator,
            StatusEffectProcessor statusEffectProcessor,
            CaptureHandler captureHandler,
            BattleAI fallbackAi
    ) {
        this(
                rulePolicy,
                itemResolver,
                damageCalculator,
                turnOrderResolver,
                captureCalculator,
                runCalculator,
                statusEffectProcessor,
                captureHandler,
                fallbackAi,
                new Random()
        );
    }

    public DefaultBattleEngine(
            BattleRulePolicy rulePolicy,
            ItemResolver itemResolver,
            DamageCalculator damageCalculator,
            TurnOrderResolver turnOrderResolver,
            CaptureCalculator captureCalculator,
            RunCalculator runCalculator,
            StatusEffectProcessor statusEffectProcessor,
            CaptureHandler captureHandler,
            BattleAI fallbackAi,
            Random random
    ) {
        Objects.requireNonNull(rulePolicy, "BattleRulePolicy cannot be null.");
        this.itemResolver = Objects.requireNonNull(itemResolver, "ItemResolver cannot be null.");
        this.validator = new DefaultBattleActionValidator(rulePolicy, itemResolver);
        this.damageCalculator = Objects.requireNonNull(damageCalculator, "DamageCalculator cannot be null.");
        this.turnOrderResolver = Objects.requireNonNull(turnOrderResolver, "TurnOrderResolver cannot be null.");
        this.captureCalculator = Objects.requireNonNull(captureCalculator, "CaptureCalculator cannot be null.");
        this.runCalculator = Objects.requireNonNull(runCalculator, "RunCalculator cannot be null.");
        this.statusEffectProcessor = Objects.requireNonNull(statusEffectProcessor, "StatusEffectProcessor cannot be null.");
        this.captureHandler = Objects.requireNonNull(captureHandler, "CaptureHandler cannot be null.");
        this.victoryConditionEvaluator = new VictoryConditionEvaluator();
        this.legalActionProvider = new LegalActionProvider(validator);
        this.fallbackAi = fallbackAi;
        this.random = Objects.requireNonNull(random, "Random cannot be null.");
    }

    public BattleActionValidator getValidator() {
        return validator;
    }

    public LegalActionProvider getLegalActionProvider() {
        return legalActionProvider;
    }

    public ItemResolver getItemResolver() {
        return itemResolver;
    }

    @Override
    public Battle startBattle(Battle battle) {
        if (battle == null) {
            throw new BattleException("Battle cannot be null.");
        }
        Team playerTeam = battle.getPlayerTrainer().getTeam();
        if (!playerTeam.hasAliveMonster()) {
            throw new BattleException("Player trainer has no alive monster to start battle.");
        }

        Monster playerActive = battle.getPlayerActiveMonster();
        if (playerActive == null || playerActive.isFainted()) {
            playerActive = playerTeam.getFirstAliveMonster()
                    .orElseThrow(() -> new BattleException("No alive monster found in player team."));
        }
        playerTeam.switchActiveMonster(playerActive);
        battle.setPlayerActiveMonster(playerActive);

        if (battle.isWild()) {
            Monster wild = battle.getWildMonster();
            if (wild == null || wild.isFainted()) {
                throw new BattleException("Wild battle requires a non-fainted wild monster.");
            }
            battle.setEnemyActiveMonster(wild);
        } else {
            Trainer enemyTrainer = battle.getEnemyTrainer();
            if (enemyTrainer == null || !enemyTrainer.getTeam().hasAliveMonster()) {
                throw new BattleException("Enemy trainer has no alive monster to start battle.");
            }
            Team enemyTeam = enemyTrainer.getTeam();
            Monster enemyActive = battle.getEnemyActiveMonster();
            if (enemyActive == null || enemyActive.isFainted()) {
                enemyActive = enemyTeam.getFirstAliveMonster()
                        .orElseThrow(() -> new BattleException("No alive monster found in enemy team."));
            }
            enemyTeam.switchActiveMonster(enemyActive);
            battle.setEnemyActiveMonster(enemyActive);
        }

        battle.setState(BattleState.PLAYER_TURN);
        BattleSessionContext context = new BattleSessionContext();
        Monster enemyActive = battle.getEnemyActiveMonster();
        context.addEvents(List.of(new BattleEvent(
                BattleEvent.TYPE_BATTLE_STARTED,
                playerActive.getId(),
                enemyActive != null ? enemyActive.getId() : null,
                battle.getPlayerTrainer().getName() + " entered battle with " + playerActive.getNickname() + "!"
        )));
        sessions.put(battle.getId(), context);
        return battle;
    }

    /**
     * Releases transient session state after post-battle processing has finished.
     */
    public void releaseBattleSession(String battleId) {
        if (battleId != null) {
            sessions.remove(battleId);
        }
    }

    @Override
    public BattleResult resolveTurn(Battle battle, BattleAction playerAction, BattleAction enemyAction) {
        if (battle == null) {
            throw new BattleException("Battle cannot be null.");
        }
        if (battle.isFinished()) {
            throw new BattleException("Battle '" + battle.getId() + "' is already finished.");
        }

        BattleSessionContext context = sessions.computeIfAbsent(battle.getId(), k -> new BattleSessionContext());

        if (playerAction == null || !validator.isValid(battle, playerAction)) {
            throw new InvalidActionException("Illegal player battle action: " + playerAction);
        }

        List<BattleEvent> turnEvents = new ArrayList<>();

        // Forced replacement turn when player's active monster fainted earlier:
        // Execute only the player's SWITCH and skip the opponent's attack this turn.
        boolean forcedPlayerSwitch = battle.getPlayerActiveMonster() != null
                && battle.getPlayerActiveMonster().isFainted()
                && playerAction.getType() == ActionType.SWITCH;
        if (forcedPlayerSwitch) {
            battle.setState(BattleState.RESOLVING);
            executeSwitch(battle, context, playerAction, true, turnEvents);
            battle.setState(BattleState.PLAYER_TURN);
            context.addEvents(turnEvents);
            return new BattleResult(battle.getState(), BattleOutcome.ONGOING, turnEvents);
        }

        BattleAction resolvedEnemyAction = resolveValidEnemyAction(battle, context, enemyAction);
        battle.setState(BattleState.RESOLVING);

        boolean playerFirst = isPlayerActingFirst(battle, context, playerAction, resolvedEnemyAction);

        if (playerFirst) {
            executeSingleAction(battle, context, playerAction, true, turnEvents);
            if (!context.isTerminal() && !battle.isFinished()) {
                executeSingleAction(battle, context, resolvedEnemyAction, false, turnEvents);
            }
        } else {
            executeSingleAction(battle, context, resolvedEnemyAction, false, turnEvents);
            if (!context.isTerminal() && !battle.isFinished()) {
                executeSingleAction(battle, context, playerAction, true, turnEvents);
            }
        }

        // End-of-turn status damage & terminal evaluation
        if (!context.isTerminal() && !battle.isFinished()) {
            applyEndOfTurnPhase(battle, context, turnEvents);
        }

        if (!context.isTerminal()) {
            BattleOutcome evaluated = victoryConditionEvaluator.evaluateOutcome(battle);
            if (evaluated != BattleOutcome.ONGOING) {
                finalizeBattle(battle, context, evaluated, turnEvents);
            } else {
                battle.incrementTurnNumber();
                battle.setState(BattleState.PLAYER_TURN);
            }
        }

        context.addEvents(turnEvents);
        return new BattleResult(battle.getState(), context.getOutcome(), turnEvents);
    }

    @Override
    public BattleResult getBattleResult(Battle battle) {
        if (battle == null) {
            throw new BattleException("Battle cannot be null.");
        }
        BattleSessionContext context = sessions.get(battle.getId());
        if (context != null) {
            return new BattleResult(battle.getState(), context.getOutcome(), context.getAllEvents());
        }
        BattleOutcome inferred = victoryConditionEvaluator.evaluateOutcome(battle);
        BattleState state = inferred != BattleOutcome.ONGOING ? BattleState.FINISHED : battle.getState();
        return new BattleResult(state, inferred);
    }

    private BattleAction resolveValidEnemyAction(
            Battle battle,
            BattleSessionContext context,
            BattleAction proposedAction
    ) {
        if (proposedAction != null && validator.isValid(battle, proposedAction)) {
            return proposedAction;
        }

        List<BattleAction> legalEnemyActions = legalActionProvider.getLegalActionsForEnemy(battle);
        if (legalEnemyActions.isEmpty()) {
            throw new BattleException("AI_NO_LEGAL_ACTIONS: No legal action available for opponent.");
        }

        if (fallbackAi != null) {
            BattleSnapshot snapshot = BattleSnapshot.fromBattle(
                    battle,
                    legalEnemyActions,
                    context.getAllEvents()
            );
            BattleAction aiCandidate = fallbackAi.chooseAction(snapshot);
            if (aiCandidate != null && validator.isValid(battle, aiCandidate)) {
                return aiCandidate;
            }
        }

        // Deterministic safe fallback: first legal SKILL, otherwise first legal action
        return legalEnemyActions.stream()
                .filter(action -> action.getType() == ActionType.SKILL)
                .findFirst()
                .orElse(legalEnemyActions.getFirst());
    }

    private boolean isPlayerActingFirst(
            Battle battle,
            BattleSessionContext context,
            BattleAction playerAction,
            BattleAction enemyAction
    ) {
        Monster playerActive = battle.getPlayerActiveMonster();
        Monster enemyActive = battle.getEnemyActiveMonster();
        double playerSpeedMod = playerActive != null ? context.getBoosts(playerActive.getId()).getSpeedMultiplier() : 1.0;
        double enemySpeedMod = enemyActive != null ? context.getBoosts(enemyActive.getId()).getSpeedMultiplier() : 1.0;

        return turnOrderResolver.isPlayerFirst(battle, playerAction, enemyAction, playerSpeedMod, enemySpeedMod);
    }

    private void executeSingleAction(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            boolean isPlayer,
            List<BattleEvent> turnEvents
    ) {
        if (action == null || context.isTerminal() || battle.isFinished()) {
            return;
        }

        Monster actor = isPlayer ? battle.getPlayerActiveMonster() : battle.getEnemyActiveMonster();
        if (actor == null || actor.isFainted() || !actor.getId().equals(action.getActorMonsterId())) {
            // A monster defeated or replaced earlier in this turn must not execute a stale queued action.
            return;
        }

        switch (action.getType()) {
            case SKILL -> executeSkill(battle, context, action, isPlayer, turnEvents);
            case SWITCH -> executeSwitch(battle, context, action, isPlayer, turnEvents);
            case ITEM -> executeItem(battle, context, action, isPlayer, turnEvents);
            case RUN -> executeRun(battle, context, action, turnEvents);
        }
    }

    private void executeSkill(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            boolean isPlayer,
            List<BattleEvent> turnEvents
    ) {
        Monster attacker = isPlayer ? battle.getPlayerActiveMonster() : battle.getEnemyActiveMonster();
        Monster defender = isPlayer ? battle.getEnemyActiveMonster() : battle.getPlayerActiveMonster();
        if (attacker == null || defender == null || defender.isFainted()) {
            return;
        }

        if (!statusEffectProcessor.canActThisTurn(attacker, turnEvents)) {
            turnEvents.add(new BattleEvent(
                    EVENT_ACTION_BLOCKED,
                    attacker.getId(),
                    attacker.getId(),
                    attacker.getNickname() + " could not move due to " + attacker.getStatusEffect().name() + "."
            ));
            return;
        }

        Skill skill = attacker.getSkills().stream()
                .filter(s -> s.getId().equals(action.getSkillId()))
                .findFirst()
                .orElseThrow(() -> new InvalidActionException("Skill not found: " + action.getSkillId()));

        if (!skill.consumePp()) {
            throw new InvalidActionException("Skill '" + skill.getName() + "' has no PP left.");
        }

        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_SKILL_USED,
                attacker.getId(),
                defender.getId(),
                attacker.getNickname() + " used " + skill.getName() + "!"
        ));

        double attackMod = context.getBoosts(attacker.getId()).getAttackMultiplier();
        double defenseMod = context.getBoosts(defender.getId()).getDefenseMultiplier();
        DamageResult result = damageCalculator.calculate(attacker, defender, skill, attackMod, defenseMod);

        if (!result.hit()) {
            turnEvents.add(new BattleEvent(
                    EVENT_ATTACK_MISSED,
                    attacker.getId(),
                    defender.getId(),
                    attacker.getNickname() + "'s " + skill.getName() + " missed!"
            ));
            return;
        }

        if (result.immune()) {
            turnEvents.add(new BattleEvent(
                    EVENT_ATTACK_IMMUNE,
                    attacker.getId(),
                    defender.getId(),
                    "It doesn't affect " + defender.getNickname() + "..."
            ));
            return;
        }

        if (result.damage() > 0) {
            int actualDamage = defender.takeDamage(result.damage());
            StringBuilder desc = new StringBuilder();
            desc.append(defender.getNickname()).append(" took ").append(actualDamage).append(" damage");
            if (result.critical()) {
                desc.append(" (Critical hit!)");
            }
            if (result.typeMultiplier() > 1.0) {
                desc.append(" It's super effective!");
            } else if (result.typeMultiplier() < 1.0) {
                desc.append(" It's not very effective...");
            }
            turnEvents.add(new BattleEvent(
                    BattleEvent.TYPE_DAMAGE_DEALT,
                    attacker.getId(),
                    defender.getId(),
                    desc.toString()
            ));

            if (defender.isFainted()) {
                handleDefenderFainted(battle, context, attacker, defender, isPlayer, turnEvents);
            } else {
                tryApplySkillStatus(defender, skill, turnEvents);
            }
        } else {
            tryApplySkillStatus(defender, skill, turnEvents);
        }
    }

    private void tryApplySkillStatus(Monster defender, Skill skill, List<BattleEvent> turnEvents) {
        StatusEffect effect = skill.getInflictedStatus();
        int chance = skill.getStatusChance();
        if (defender == null || defender.isFainted() || effect == null || effect == StatusEffect.NONE || chance <= 0) {
            return;
        }
        if (chance >= 100 || random.nextInt(100) < chance) {
            statusEffectProcessor.tryApplyStatus(defender, effect, turnEvents);
        }
    }

    private void handleDefenderFainted(
            Battle battle,
            BattleSessionContext context,
            Monster attacker,
            Monster defender,
            boolean attackerIsPlayer,
            List<BattleEvent> turnEvents
    ) {
        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_MONSTER_DEFEATED,
                attacker != null ? attacker.getId() : null,
                defender.getId(),
                defender.getNickname() + " fainted!"
        ));
        context.clearBoosts(defender.getId());

        if (attackerIsPlayer && !battle.isWild() && battle.getEnemyTrainer() != null) {
            Team enemyTeam = battle.getEnemyTrainer().getTeam();
            if (enemyTeam.hasAliveMonster()) {
                Monster nextEnemy = enemyTeam.getFirstAliveMonster().orElse(null);
                if (nextEnemy != null) {
                    enemyTeam.switchActiveMonster(nextEnemy);
                    battle.setEnemyActiveMonster(nextEnemy);
                    turnEvents.add(new BattleEvent(
                            BattleEvent.TYPE_MONSTER_SWITCHED,
                            defender.getId(),
                            nextEnemy.getId(),
                            battle.getEnemyTrainer().getName() + " sent out " + nextEnemy.getNickname() + "!"
                    ));
                }
            }
        }
    }

    private void executeSwitch(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            boolean isPlayer,
            List<BattleEvent> turnEvents
    ) {
        Trainer trainer = isPlayer ? battle.getPlayerTrainer() : battle.getEnemyTrainer();
        Monster currentActive = isPlayer ? battle.getPlayerActiveMonster() : battle.getEnemyActiveMonster();
        if (trainer == null) {
            return;
        }

        Monster target = trainer.getTeam().findMonsterById(action.getTargetMonsterId())
                .orElseThrow(() -> new InvalidActionException("Switch target not found: " + action.getTargetMonsterId()));

        if (!trainer.getTeam().switchActiveMonster(target)) {
            throw new InvalidActionException("Cannot switch to fainted monster: " + target.getId());
        }

        if (isPlayer) {
            battle.setPlayerActiveMonster(target);
        } else {
            battle.setEnemyActiveMonster(target);
        }

        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_MONSTER_SWITCHED,
                currentActive != null ? currentActive.getId() : null,
                target.getId(),
                trainer.getName() + " switched to " + target.getNickname() + "!"
        ));
    }

    private void executeItem(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            boolean isPlayer,
            List<BattleEvent> turnEvents
    ) {
        Trainer owner = isPlayer ? battle.getPlayerTrainer() : battle.getEnemyTrainer();
        Monster actor = isPlayer ? battle.getPlayerActiveMonster() : battle.getEnemyActiveMonster();
        if (owner == null || actor == null) {
            return;
        }

        Item item = itemResolver.findById(action.getItemId())
                .orElseThrow(() -> new InvalidActionException("Unknown item: " + action.getItemId()));

        if (!owner.getInventory().removeItem(item.getId(), 1)) {
            throw new InvalidActionException("Insufficient item quantity: " + item.getId());
        }

        switch (item.getType()) {
            case POTION -> {
                Monster target = owner.getTeam().findMonsterById(action.getTargetMonsterId())
                        .orElseThrow(() -> new InvalidActionException("Invalid heal target."));
                int healed = target.heal(item.getEffectValue());
                turnEvents.add(new BattleEvent(
                        BattleEvent.TYPE_ITEM_USED,
                        actor.getId(),
                        target.getId(),
                        owner.getName() + " used " + item.getName() + ", restoring " + healed + " HP to " + target.getNickname() + "."
                ));
            }
            case STATUS_CURE -> {
                Monster target = owner.getTeam().findMonsterById(action.getTargetMonsterId())
                        .orElseThrow(() -> new InvalidActionException("Invalid cure target."));
                turnEvents.add(new BattleEvent(
                        BattleEvent.TYPE_ITEM_USED,
                        actor.getId(),
                        target.getId(),
                        owner.getName() + " used " + item.getName() + " on " + target.getNickname() + "."
                ));
                statusEffectProcessor.clearStatus(
                        target,
                        turnEvents,
                        target.getNickname() + " was cured by " + item.getName() + "!"
                );
            }
            case STAT_BOOST -> {
                int statKey = item.getEffectValue();
                if (statKey == 2) {
                    context.boostDefense(actor.getId());
                } else if (statKey == 3) {
                    context.boostSpeed(actor.getId());
                } else {
                    context.boostAttack(actor.getId());
                }
                turnEvents.add(new BattleEvent(
                        BattleEvent.TYPE_ITEM_USED,
                        actor.getId(),
                        actor.getId(),
                        owner.getName() + " used " + item.getName() + " on " + actor.getNickname() + "!"
                ));
            }
            case POKEBALL -> {
                Monster wild = battle.getWildMonster();
                turnEvents.add(new BattleEvent(
                        BattleEvent.TYPE_ITEM_USED,
                        actor.getId(),
                        wild != null ? wild.getId() : null,
                        owner.getName() + " threw " + item.getName() + "!"
                ));
                if (wild != null && captureCalculator.attemptCapture(wild, item)) {
                    CaptureHandler.CapturePlacement placement = captureHandler.handleCapture(owner, wild);
                    turnEvents.add(new BattleEvent(
                            BattleEvent.TYPE_MONSTER_CAPTURED,
                            actor.getId(),
                            wild.getId(),
                            wild.getNickname() + " was captured! Placement: " + placement.name()
                    ));
                    finalizeBattle(battle, context, BattleOutcome.CAPTURED, turnEvents);
                }
            }
            case KEY_ITEM -> throw new InvalidActionException("Key items cannot be used in battle.");
        }
    }

    private void executeRun(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            List<BattleEvent> turnEvents
    ) {
        Monster playerActive = battle.getPlayerActiveMonster();
        Monster enemyActive = battle.getEnemyActiveMonster();
        int attempt = context.incrementEscapeAttempts();
        boolean escaped = runCalculator.canEscape(playerActive, enemyActive, attempt);

        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_RUN_ATTEMPTED,
                action.getActorMonsterId(),
                enemyActive != null ? enemyActive.getId() : null,
                escaped ? "Got away safely!" : "Can't escape!"
        ));

        if (escaped) {
            finalizeBattle(battle, context, BattleOutcome.ESCAPED, turnEvents);
        }
    }

    private void applyEndOfTurnPhase(
            Battle battle,
            BattleSessionContext context,
            List<BattleEvent> turnEvents
    ) {
        Monster playerActive = battle.getPlayerActiveMonster();
        if (playerActive != null && playerActive.canFight()) {
            statusEffectProcessor.applyEndOfTurnEffects(playerActive, turnEvents);
            if (playerActive.isFainted()) {
                context.clearBoosts(playerActive.getId());
            }
        }

        Monster enemyActive = battle.getEnemyActiveMonster();
        if (enemyActive != null && enemyActive.canFight()) {
            statusEffectProcessor.applyEndOfTurnEffects(enemyActive, turnEvents);
            if (enemyActive.isFainted()) {
                context.clearBoosts(enemyActive.getId());
                if (!battle.isWild() && battle.getEnemyTrainer() != null) {
                    Team enemyTeam = battle.getEnemyTrainer().getTeam();
                    if (enemyTeam.hasAliveMonster()) {
                        enemyTeam.getFirstAliveMonster().ifPresent(nextEnemy -> {
                            enemyTeam.switchActiveMonster(nextEnemy);
                            battle.setEnemyActiveMonster(nextEnemy);
                            turnEvents.add(new BattleEvent(
                                    BattleEvent.TYPE_MONSTER_SWITCHED,
                                    enemyActive.getId(),
                                    nextEnemy.getId(),
                                    battle.getEnemyTrainer().getName() + " sent out " + nextEnemy.getNickname() + "!"
                            ));
                        });
                    }
                }
            }
        }
    }

    private void finalizeBattle(
            Battle battle,
            BattleSessionContext context,
            BattleOutcome outcome,
            List<BattleEvent> turnEvents
    ) {
        battle.setState(BattleState.FINISHED);
        context.setOutcome(outcome);
        context.markTerminal();

        if (outcome == BattleOutcome.PLAYER_WIN) {
            turnEvents.add(new BattleEvent(
                    BattleEvent.TYPE_BATTLE_WON,
                    battle.getPlayerActiveMonster() != null ? battle.getPlayerActiveMonster().getId() : null,
                    battle.getEnemyActiveMonster() != null ? battle.getEnemyActiveMonster().getId() : null,
                    battle.getPlayerTrainer().getName() + " won the battle!"
            ));
        } else if (outcome == BattleOutcome.PLAYER_LOSE) {
            turnEvents.add(new BattleEvent(
                    BattleEvent.TYPE_BATTLE_LOST,
                    battle.getPlayerActiveMonster() != null ? battle.getPlayerActiveMonster().getId() : null,
                    battle.getEnemyActiveMonster() != null ? battle.getEnemyActiveMonster().getId() : null,
                    battle.getPlayerTrainer().getName() + " has no usable monsters left!"
            ));
        }
    }
}
