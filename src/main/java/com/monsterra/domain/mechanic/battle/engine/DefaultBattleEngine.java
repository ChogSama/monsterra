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
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.SkillCategory;
import com.monsterra.domain.model.monster.SkillEffect;
import com.monsterra.domain.model.monster.SkillEffectCategory;
import com.monsterra.domain.model.monster.SkillEffectModifier;
import com.monsterra.domain.model.monster.SkillEffectTarget;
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
        Team playerTeam = battle.getPlayerBattleTeam();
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
        initializeBattleCooldowns(playerTeam);

        if (battle.isWild()) {
            Monster wild = battle.getWildMonster();
            if (wild == null || wild.isFainted()) {
                throw new BattleException("Wild battle requires a non-fainted wild monster.");
            }
            battle.setEnemyActiveMonster(wild);
            initializeBattleCooldowns(battle.getEnemyBattleTeam());
        } else {
            Trainer enemyTrainer = battle.getEnemyTrainer();
            if (enemyTrainer == null || !battle.getEnemyBattleTeam().hasAliveMonster()) {
                throw new BattleException("Enemy trainer has no alive monster to start battle.");
            }
            Team enemyTeam = battle.getEnemyBattleTeam();
            Monster enemyActive = battle.getEnemyActiveMonster();
            if (enemyActive == null || enemyActive.isFainted()) {
                enemyActive = enemyTeam.getFirstAliveMonster()
                        .orElseThrow(() -> new BattleException("No alive monster found in enemy team."));
            }
            enemyTeam.switchActiveMonster(enemyActive);
            battle.setEnemyActiveMonster(enemyActive);
            initializeBattleCooldowns(enemyTeam);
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
        double playerSpeedMod = playerActive != null
                ? context.getStatMultiplier(playerActive.getId(), "SPD") : 1.0;
        double enemySpeedMod = enemyActive != null
                ? context.getStatMultiplier(enemyActive.getId(), "SPD") : 1.0;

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
        if (!statusEffectProcessor.canActThisTurn(actor, turnEvents)) {
            turnEvents.add(new BattleEvent(
                    EVENT_ACTION_BLOCKED,
                    actor.getId(),
                    actor.getId(),
                    actor.getNickname() + " could not act due to " + actor.getStatusEffect().name() + "."
            ));
            return;
        }

        switch (action.getType()) {
            case SKILL -> executeSkill(battle, context, action, isPlayer, turnEvents);
            case SWITCH -> executeSwitch(battle, context, action, isPlayer, turnEvents);
            case CATCH -> executeCatch(battle, context, action, isPlayer, turnEvents);
            case ITEM -> executeItem(battle, context, action, isPlayer, turnEvents);
            case ESCAPE -> executeEscape(battle, context, action, turnEvents);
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

        Skill skill = attacker.getSkills().stream()
                .filter(s -> s.getId().equals(action.getSkillId()))
                .findFirst()
                .orElseThrow(() -> new InvalidActionException("Skill not found: " + action.getSkillId()));

        if (!skill.isUsable()) {
            throw new InvalidActionException("Skill '" + skill.getName() + "' is on cooldown.");
        }
        if (!statusEffectProcessor.canUseSkill(attacker, skill)) {
            turnEvents.add(new BattleEvent(
                    EVENT_ACTION_BLOCKED,
                    attacker.getId(),
                    attacker.getId(),
                    attacker.getNickname() + " cannot use " + skill.getName() + " while silenced."
            ));
            return;
        }
        skill.startCooldown();

        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_SKILL_USED,
                attacker.getId(),
                defender.getId(),
                attacker.getNickname() + " used " + skill.getName() + "!"
        ));

        applySkillEffects(skill, SkillEffectTarget.SELF, attacker, attacker, defender,
                battle, context, isPlayer, turnEvents, 0);
        if (attacker.isFainted()) {
            handleDefenderFainted(battle, context, defender, attacker, !isPlayer, turnEvents);
            return;
        }
        if (skill.getCategory() == SkillCategory.SUPPORT
                && skill.getEffects().stream().noneMatch(effect -> effect.target() == SkillEffectTarget.ENEMY)) {
            return;
        }

        double attackMod = context.getStatMultiplier(attacker.getId(), "ATK");
        double defenseMod = context.getStatMultiplier(defender.getId(), "DEF");
        double critRateMod = context.getStatMultiplier(attacker.getId(), "CR");
        double critDamageMod = context.getStatMultiplier(attacker.getId(), "CD");
        DamageResult result = damageCalculator.calculate(
                attacker, defender, skill, attackMod, defenseMod, critRateMod, critDamageMod
        );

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

        int directDamage = 0;
        if (result.damage() > 0) {
            directDamage = applyBattleDamage(defender, result.damage(), context, turnEvents, attacker,
                    false, true);
            StringBuilder desc = new StringBuilder();
            desc.append(defender.getNickname()).append(" took ").append(directDamage).append(" damage");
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
            }
        }
        if (result.hit() && !result.immune() && defender.canFight()) {
            applySkillEffects(skill, SkillEffectTarget.ENEMY, defender, attacker, defender,
                    battle, context, isPlayer, turnEvents, directDamage);
        }
    }

    private void applySkillEffects(
            Skill skill,
            SkillEffectTarget targetType,
            Monster target,
            Monster attacker,
            Monster defender,
            Battle battle,
            BattleSessionContext context,
            boolean attackerIsPlayer,
            List<BattleEvent> events,
            int triggeringDamage
    ) {
        for (SkillEffect effect : skill.getEffects()) {
            if (effect.target() != targetType || !statusEffectProcessor.rollChance(effect.chance())) {
                continue;
            }
            switch (effect.category()) {
                case STAT_BUFF, STAT_DEBUFF -> {
                    double modifier = effect.value() / 100.0;
                    if (effect.category() == SkillEffectCategory.STAT_DEBUFF) {
                        modifier = -modifier;
                    }
                    context.addTimedModifier(target, effect.modifier().name(), modifier, effect.duration());
                    events.add(new BattleEvent(BattleEvent.TYPE_STATUS_APPLIED, attacker.getId(), target.getId(),
                            target.getNickname() + "'s " + effect.modifier() + " changed for "
                                    + (effect.duration() == -1 ? "the rest of the battle" : effect.duration() + " turns")
                                    + "."));
                }
                case STATUS_CONDITION -> {
                    StatusEffect status = statusEffectFor(effect.modifier());
                    statusEffectProcessor.tryApplyStatus(
                            target, status, Math.max(1, effect.duration()), effect.value(), events
                    );
                }
                case HEAL -> {
                    int effectiveMaxHp = context.getEffectiveMaxHp(target);
                    int amount = (int) Math.ceil(effectiveMaxHp * effect.value() / 100.0);
                    int healed = target.heal(Math.max(1, amount), effectiveMaxHp);
                    if (healed > 0) {
                        events.add(new BattleEvent(BattleEvent.TYPE_HEAL, attacker.getId(), target.getId(),
                                target.getNickname() + " restored " + healed + " HP."));
                    }
                }
                case SHIELD -> {
                    int amount = Math.max(1, (int) Math.ceil(
                            context.getEffectiveMaxHp(target) * effect.value() / 100.0
                    ));
                    context.addShield(target.getId(), amount, effect.duration());
                    events.add(new BattleEvent(BattleEvent.TYPE_STATUS_APPLIED, attacker.getId(), target.getId(),
                            target.getNickname() + " gained a " + amount + " HP shield."));
                }
                case DAMAGE, RECOIL -> {
                    boolean reflectsDamage = effect.modifier() == SkillEffectModifier.REFLECT_DAMAGE
                            || hasEffectName(effect, "REFLECT_DAMAGE");
                    boolean recoil = effect.category() == SkillEffectCategory.RECOIL
                            || hasEffectName(effect, "RECOIL");
                    int damage = reflectsDamage
                            ? (int) Math.ceil(triggeringDamage * effect.value() / 100.0)
                            : (int) Math.ceil(context.getEffectiveMaxHp(target) * effect.value() / 100.0);
                    if (damage <= 0) {
                        continue;
                    }
                    int actualDamage = applyBattleDamage(target, damage, context, events, attacker,
                            !recoil, !recoil);
                    events.add(new BattleEvent(BattleEvent.TYPE_DAMAGE_DEALT, attacker.getId(), target.getId(),
                            target.getNickname() + " took " + actualDamage + " effect damage."));
                    if (target.isFainted() && target == defender) {
                        handleDefenderFainted(battle, context, attacker, defender, attackerIsPlayer, events);
                    }
                }
                case CLEANSE -> {
                    clearEffect(target, effect.modifier(), context, events, false, attacker);
                }
                case DISPEL -> {
                    clearEffect(target, effect.modifier(), context, events, true, attacker);
                }
            }
        }
    }

    private StatusEffect statusEffectFor(SkillEffectModifier modifier) {
        return switch (modifier) {
            case BURN -> StatusEffect.BURN;
            case POISON -> StatusEffect.POISON;
            case STUN -> StatusEffect.STUN;
            case FREEZE -> StatusEffect.FREEZE;
            case SILENCE -> StatusEffect.SILENCE;
            case SLEEP -> StatusEffect.SLEEP;
            case REGENERATION -> StatusEffect.REGENERATION;
            case PROTECTION -> StatusEffect.PROTECTION;
            case IMMUNITY -> StatusEffect.IMMUNITY;
            case EVASION -> StatusEffect.EVASION;
            case ATK, DEF, SPD, CR, CD, MAX_HP, HP, SHIELD, REFLECT_DAMAGE, MAX_HP_DAMAGE,
                    NEGATIVE_STATUS_CONDITIONS, STAT_DEBUFFS, ALL_NEGATIVE_EFFECTS,
                    ATK_BUFF, DEF_BUFF, SPD_BUFF, STAT_BUFFS, ALL_STAT_BUFFS, POSITIVE_STATUS_CONDITIONS,
                    ALL_POSITIVE_EFFECTS -> StatusEffect.NONE;
        };
    }

    private void clearEffect(
            Monster target,
            SkillEffectModifier modifier,
            BattleSessionContext context,
            List<BattleEvent> events,
            boolean positive,
            Monster attacker
    ) {
        switch (modifier) {
            case BURN, POISON, STUN -> removeStatusEffect(target, statusEffectFor(modifier), events, attacker);
            case NEGATIVE_STATUS_CONDITIONS -> clearStatusConditions(target, false, events, attacker);
            case STAT_DEBUFFS -> context.clearTimedModifiers(target, false);
            case ALL_NEGATIVE_EFFECTS -> {
                clearStatusConditions(target, false, events, attacker);
                context.clearTimedModifiers(target, false);
            }
            case ATK_BUFF, DEF_BUFF, SPD_BUFF -> context.clearTimedModifiers(
                    target, modifier.name().replace("_BUFF", ""), true
            );
            case STAT_BUFFS, ALL_STAT_BUFFS -> context.clearTimedModifiers(target, true);
            case POSITIVE_STATUS_CONDITIONS -> {
                clearStatusConditions(target, true, events, attacker);
            }
            case ALL_POSITIVE_EFFECTS -> {
                clearStatusConditions(target, true, events, attacker);
                context.clearTimedModifiers(target, true);
                context.clearShields(target.getId());
            }
            default -> removeStatusEffect(target, statusEffectFor(modifier), events, attacker);
        }
    }

    private void clearStatusConditions(
            Monster target,
            boolean positive,
            List<BattleEvent> events,
            Monster attacker
    ) {
        for (StatusEffect status : new ArrayList<>(target.getStatusEffects())) {
            boolean isPositive = status == StatusEffect.REGENERATION || status == StatusEffect.PROTECTION
                    || status == StatusEffect.IMMUNITY || status == StatusEffect.EVASION;
            if (isPositive == positive) {
                removeStatusEffect(target, status, events, attacker);
            }
        }
    }

    private void removeStatusEffect(
            Monster target,
            StatusEffect status,
            List<BattleEvent> events,
            Monster attacker
    ) {
        if (status != StatusEffect.NONE && target.removeStatusEffect(status)) {
            events.add(new BattleEvent(BattleEvent.TYPE_STATUS_REMOVED, attacker.getId(), target.getId(),
                    target.getNickname() + " recovered from " + status.name() + "."));
        }
    }

    private boolean hasEffectName(SkillEffect effect, String expected) {
        if (effect.name() == null) {
            return false;
        }
        String normalized = effect.name().trim().replaceAll("[\\s-]+", "_")
                .toUpperCase(java.util.Locale.ROOT);
        return normalized.equals(expected);
    }

    private int applyBattleDamage(
            Monster target,
            int damage,
            BattleSessionContext context,
            List<BattleEvent> events,
            Monster source,
            boolean protectionApplies,
            boolean shieldApplies
    ) {
        if (target == null || damage <= 0) {
            return 0;
        }
        int reducedDamage = damage;
        if (protectionApplies && target.hasStatusEffect(StatusEffect.PROTECTION)) {
            double reduction = Math.clamp(target.getStatusEffectValue(StatusEffect.PROTECTION), 0.0, 100.0);
            reducedDamage = (int) Math.floor(damage * (1.0 - reduction / 100.0));
        }
        if (shieldApplies) {
            int absorbed = context.absorbShield(target.getId(), reducedDamage);
            if (absorbed > 0) {
                events.add(new BattleEvent(BattleEvent.TYPE_SHIELD_ABSORBED,
                        source == null ? null : source.getId(), target.getId(),
                        target.getNickname() + "'s shield absorbed " + absorbed + " damage."));
            }
            reducedDamage -= absorbed;
        }
        return target.takeDamage(reducedDamage);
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
        defender.getStatusEffects().forEach(defender::removeStatusEffect);

        if (attackerIsPlayer && !battle.isWild() && battle.getEnemyTrainer() != null) {
            Team enemyTeam = battle.getEnemyBattleTeam();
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

        Team team = isPlayer ? battle.getPlayerBattleTeam() : battle.getEnemyBattleTeam();
        Monster target = team.findMonsterById(action.getTargetMonsterId())
                .orElseThrow(() -> new InvalidActionException("Switch target not found: " + action.getTargetMonsterId()));

        if (!team.switchActiveMonster(target)) {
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
        Team team = isPlayer ? battle.getPlayerBattleTeam() : battle.getEnemyBattleTeam();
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
                Monster target = team.findMonsterById(action.getTargetMonsterId())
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
                Monster target = team.findMonsterById(action.getTargetMonsterId())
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
            case POKEBALL -> throw new InvalidActionException("Catch items must use the Catch action.");
            case EXP_CANDY -> throw new InvalidActionException("EXP Candy cannot be used in battle.");
            case KEY_ITEM -> throw new InvalidActionException("Key items cannot be used in battle.");
        }
    }

    private void executeCatch(
            Battle battle,
            BattleSessionContext context,
            BattleAction action,
            boolean isPlayer,
            List<BattleEvent> turnEvents
    ) {
        if (!isPlayer || !battle.isWild()) {
            throw new InvalidActionException("Catch is only available to the player in Wild Battles.");
        }
        Trainer trainer = battle.getPlayerTrainer();
        Monster wild = battle.getWildMonster();
        Item item = itemResolver.findById(action.getItemId())
                .orElseThrow(() -> new InvalidActionException("Unknown capture item: " + action.getItemId()));
        if (trainer == null || wild == null || item.getType() != ItemType.POKEBALL
                || !trainer.getInventory().removeItem(item.getId(), 1)) {
            throw new InvalidActionException("Cannot perform this Catch action.");
        }
        turnEvents.add(new BattleEvent(
                BattleEvent.TYPE_ITEM_USED,
                action.getActorMonsterId(),
                wild.getId(),
                trainer.getName() + " threw " + item.getName() + "!"
        ));
        if (captureCalculator.attemptCapture(wild, item)) {
            CaptureHandler.CapturePlacement placement = captureHandler.handleCapture(trainer, wild);
            turnEvents.add(new BattleEvent(
                    EVENT_MONSTER_CAPTURED,
                    action.getActorMonsterId(),
                    wild.getId(),
                    wild.getNickname() + " was captured! Placement: " + placement.name()
            ));
            finalizeBattle(battle, context, BattleOutcome.CAPTURED, turnEvents);
        }
    }

    private void executeEscape(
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
                BattleEvent.TYPE_ESCAPE_ATTEMPTED,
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
            statusEffectProcessor.applyEndOfTurnEffects(playerActive, turnEvents,
                    damage -> applyBattleDamage(playerActive, damage, context, turnEvents, null, true, true),
                    amount -> playerActive.heal(amount, context.getEffectiveMaxHp(playerActive)),
                    context.getEffectiveMaxHp(playerActive));
            playerActive.getSkills().forEach(Skill::reduceCooldown);
            context.decrementTimedModifiers(playerActive);
            if (playerActive.isFainted()) {
                context.clearBoosts(playerActive.getId());
            }
        }

        Monster enemyActive = battle.getEnemyActiveMonster();
        if (enemyActive != null && enemyActive.canFight()) {
            statusEffectProcessor.applyEndOfTurnEffects(enemyActive, turnEvents,
                    damage -> applyBattleDamage(enemyActive, damage, context, turnEvents, null, true, true),
                    amount -> enemyActive.heal(amount, context.getEffectiveMaxHp(enemyActive)),
                    context.getEffectiveMaxHp(enemyActive));
            enemyActive.getSkills().forEach(Skill::reduceCooldown);
            context.decrementTimedModifiers(enemyActive);
            if (enemyActive.isFainted()) {
                context.clearBoosts(enemyActive.getId());
                if (!battle.isWild() && battle.getEnemyTrainer() != null) {
                    Team enemyTeam = battle.getEnemyBattleTeam();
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
        battle.getPlayerBattleTeam().getMembers().forEach(monster ->
                {
                    context.clearAllEffects(monster);
                    monster.getSkills().forEach(Skill::resetCooldown);
                    monster.getStatusEffects().forEach(monster::removeStatusEffect);
                });
        battle.getEnemyBattleTeam().getMembers().forEach(monster ->
                {
                    context.clearAllEffects(monster);
                    monster.getSkills().forEach(Skill::resetCooldown);
                    monster.getStatusEffects().forEach(monster::removeStatusEffect);
                });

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

    private void initializeBattleCooldowns(Team team) {
        team.getMembers().forEach(monster ->
                monster.getSkills().forEach(Skill::initializeBattleCooldown));
    }
}
