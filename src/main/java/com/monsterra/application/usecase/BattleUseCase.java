package com.monsterra.application.usecase;

import com.monsterra.application.port.SavePort;
import com.monsterra.application.port.SpeciesRegistry;
import com.monsterra.domain.exception.InvalidActionException;
import com.monsterra.domain.mechanic.battle.engine.BattleEngine;
import com.monsterra.domain.model.battle.Battle;
import com.monsterra.domain.model.battle.BattleAction;
import com.monsterra.domain.model.battle.BattleEvent;
import com.monsterra.domain.model.battle.BattleOutcome;
import com.monsterra.domain.model.battle.BattleResult;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class BattleUseCase {
    public static final String POTION_ITEM_ID = "battle_potion";
    public static final String CAPTURE_ORB_ITEM_ID = "capture_orb";

    private final BattleEngine battleEngine;
    private final BattleRewardUseCase battleRewardUseCase;
    private final ProgressionUseCase progressionUseCase;
    private final SpeciesRegistry speciesRegistry;
    private final SavePort savePort;
    private long battleSequence;
    private Battle activeBattle;
    private String activeSaveId;
    private GameState activeGameState;

    public BattleUseCase(
            BattleEngine battleEngine,
            BattleRewardUseCase battleRewardUseCase,
            ProgressionUseCase progressionUseCase,
            SpeciesRegistry speciesRegistry,
            SavePort savePort
    ) {
        this.battleEngine = Objects.requireNonNull(battleEngine, "Battle engine cannot be null.");
        this.battleRewardUseCase = Objects.requireNonNull(battleRewardUseCase, "Battle reward use case cannot be null.");
        this.progressionUseCase = Objects.requireNonNull(progressionUseCase, "Progression use case cannot be null.");
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "Species registry cannot be null.");
        this.savePort = Objects.requireNonNull(savePort, "Save port cannot be null.");
    }

    public BattleView startWildBattle(String trainerName, CombatantSetup playerSetup, CombatantSetup wildSetup) {
        return startWildBattle(null, trainerName, playerSetup, wildSetup);
    }

    public BattleView startWildBattle(
            String saveId,
            String trainerName,
            CombatantSetup playerSetup,
            CombatantSetup wildSetup
    ) {
        Objects.requireNonNull(playerSetup, "Player combatant cannot be null.");
        Objects.requireNonNull(wildSetup, "Wild combatant cannot be null.");

        String battleId = "wild-" + ++battleSequence;
        activeSaveId = saveId;
        activeGameState = saveId == null ? null : savePort.loadGame(saveId)
                .orElseThrow(() -> new IllegalArgumentException("No saved game exists in slot: " + saveId));
        Trainer player;
        Monster playerMonster;
        if (activeGameState == null) {
            playerMonster = createMonster(battleId + "-player", playerSetup);
            Inventory inventory = new Inventory();
            inventory.addItem(POTION_ITEM_ID, 2);
            inventory.addItem(CAPTURE_ORB_ITEM_ID, 3);
            player = new Trainer(
                    battleId + "-trainer",
                    trainerName == null || trainerName.isBlank() ? "Huấn luyện viên" : trainerName,
                    new Team(List.of(playerMonster)),
                    List.of(playerMonster),
                    inventory,
                    0,
                    List.of()
            );
        } else {
            player = activeGameState.getTrainer();
            playerMonster = player.getTeam().getMembers().stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Saved game has no active team member."));
        }
        Monster wildMonster = createMonster(battleId + "-wild", wildSetup);
        activeBattle = battleEngine.startBattle(Battle.createWildBattle(battleId, player, wildMonster));
        return createView(battleEngine.getBattleResult(activeBattle), true, false);
    }

    public BattleView submit(BattleCommand command) {
        if (activeBattle == null) {
            throw new IllegalStateException("A battle must be started before submitting an action.");
        }
        if (activeBattle.isFinished()) {
            return rejectedView("Trận đấu đã kết thúc.");
        }
        if (command == null || command.type() == null) {
            return rejectedView("Chọn hành động không hợp lệ.");
        }

        Monster actor = activeBattle.getPlayerActiveMonster();
        Monster target = activeBattle.getEnemyActiveMonster();
        BattleAction action;
        switch (command.type()) {
            case SKILL -> {
                if (command.moveIndex() < 0 || command.moveIndex() >= actor.getSkills().size()) {
                    return rejectedView("Chiêu thức đã chọn không tồn tại.");
                }
                Skill skill = actor.getSkills().get(command.moveIndex());
                action = BattleAction.createSkillAction(actor.getId(), target.getId(), skill.getId());
            }
            case ITEM -> {
                String itemId = switch (command.itemId() == null ? "" : command.itemId()) {
                    case "capture-orb" -> CAPTURE_ORB_ITEM_ID;
                    default -> null;
                };
                if (itemId == null) {
                    return rejectedView("Chỉ có thể dùng hành động Catch trong trận đấu.");
                }
                action = BattleAction.createCatchAction(actor.getId(), target.getId(), itemId);
            }
            case ESCAPE -> action = BattleAction.createEscapeAction(actor.getId());
            default -> throw new IllegalStateException("Unsupported battle command: " + command.type());
        }

        try {
            BattleResult result = battleEngine.resolveTurn(activeBattle, action, null);
            boolean captured = result.getOutcome() == BattleOutcome.CAPTURED
                    || result.getEvents().stream()
                            .anyMatch(event -> BattleEvent.TYPE_MONSTER_CAPTURED.equals(event.getEventType()));
            RewardResult rewards = null;
            if (result.isFinished()) {
                BattleResult fullResult = battleEngine.getBattleResult(activeBattle);
                battleRewardUseCase.applyOutcomePenalties(activeBattle, fullResult);
                if (result.getOutcome() == BattleOutcome.PLAYER_WIN) {
                    rewards = battleRewardUseCase.processBattleRewards(
                            activeBattle,
                            fullResult,
                            activeGameState != null && activeGameState.getWorldProgress().getStoryStep() > 0);
                }
                activeBattle.getPlayerTrainer().getTeam().getMembers().forEach(Monster::fullRestore);
            }
            if (result.isFinished() && activeGameState != null) {
                activeGameState.setInventory(activeGameState.getTrainer().getInventory());
                savePort.saveGame(activeSaveId, activeGameState);
            }
            return createView(result, true, captured, rewards);
        } catch (InvalidActionException exception) {
            return rejectedView(exception.getMessage());
        }
    }

    private BattleView rejectedView(String message) {
        BattleResult result = battleEngine.getBattleResult(activeBattle);
        return createView(
                result,
                false,
                false,
                List.of(new BattleEventView("ACTION_REJECTED", message)),
                null
        );
    }

    private BattleView createView(BattleResult result, boolean actionAccepted, boolean captured) {
        return createView(result, actionAccepted, captured, null);
    }

    private BattleView createView(
            BattleResult result,
            boolean actionAccepted,
            boolean captured,
            RewardResult rewards
    ) {
        List<BattleEventView> events = result.getEvents().stream()
                .map(event -> new BattleEventView(event.getEventType(), event.getDescription()))
                .toList();
        return createView(result, actionAccepted, captured, events, rewards);
    }

    private BattleView createView(
            BattleResult result,
            boolean actionAccepted,
            boolean captured,
            List<BattleEventView> events,
            RewardResult rewards
    ) {
        Trainer trainer = activeBattle.getPlayerTrainer();
        return new BattleView(
                combatantView(activeBattle.getPlayerActiveMonster()),
                combatantView(activeBattle.getEnemyActiveMonster()),
                events,
                result.getOutcome().name(),
                result.isFinished(),
                actionAccepted,
                captured,
                trainer.getInventory().getItemCount(POTION_ITEM_ID),
                trainer.getInventory().getItemCount(CAPTURE_ORB_ITEM_ID),
                rewards == null ? 0 : rewards.getExperienceAwarded(),
                rewards == null ? 0 : rewards.getExperienceCandiesAwarded(),
                rewards == null ? 0 : rewards.getMoneyAwarded()
        );
    }

    private Monster createMonster(String id, CombatantSetup setup) {
        Species registeredSpecies = speciesRegistry.findById(setup.speciesKey()).orElse(null);
        if (registeredSpecies != null) {
            List<Skill> skills = registeredSpecies.getLearnableSkills().stream()
                    .map(BattleUseCase::copySkill)
                    .toList();
            Species battleSpecies = new Species(
                    registeredSpecies.getId(),
                    registeredSpecies.getName(),
                    registeredSpecies.getBaseStats(),
                    registeredSpecies.getTypes(),
                    skills,
                    registeredSpecies.getDescription(),
                    registeredSpecies.getTier()
            );
            return new Monster(
                    id,
                    battleSpecies,
                    setup.name(),
                    setup.level(),
                    0,
                    progressionUseCase.statsForLevel(battleSpecies, setup.level()),
                    skills
            );
        }

        Type type = Type.valueOf(setup.elementCode().toUpperCase(Locale.ROOT));
        List<Skill> skills = new ArrayList<>();
        for (MoveSetup move : setup.moves()) {
            skills.add(new Skill(
                    move.id(),
                    move.name(),
                    Type.valueOf(move.elementCode().toUpperCase(Locale.ROOT)),
                    move.power(),
                    100,
                    ""
            ));
        }
        int baseStat = Math.max(1, setup.maxHp() / 2);
        Stats stats = new Stats(setup.maxHp(), baseStat, baseStat, baseStat);
        Species species = new Species(setup.speciesKey(), setup.name(), stats, List.of(type), skills, "");
        return new Monster(id, species, setup.name(), setup.level(), 0, stats, skills);
    }

    private static Skill copySkill(Skill skill) {
        return new Skill(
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
    }

    private CombatantView combatantView(Monster monster) {
        List<MoveView> moves = monster.getSkills().stream()
                .map(skill -> new MoveView(
                        skill.getId(),
                        skill.getName(),
                        skill.getType().name(),
                        skill.getPower(),
                        skill.getSlot(),
                        skill.getCategory(),
                        skill.getCooldown(),
                        skill.getInitialCooldown(),
                        skill.getEffects()
                ))
                .toList();
        return new CombatantView(
                monster.getSpecies().getId(),
                monster.getNickname(),
                monster.getSpecies().getTypes().getFirst().name(),
                monster.getLevel(),
                monster.getExperience(),
                progressionUseCase.expToNextLevel(monster.getLevel(), monster.getSpecies().getTier()),
                monster.getCurrentHp(),
                monster.getMaxHp(),
                moves
        );
    }

    public record MoveSetup(String id, String name, String elementCode, int power) {
        public MoveSetup {
            Objects.requireNonNull(id, "Move ID cannot be null.");
            Objects.requireNonNull(name, "Move name cannot be null.");
            Objects.requireNonNull(elementCode, "Move element cannot be null.");
        }
    }

    public record CombatantSetup(
            String speciesKey,
            String name,
            String elementCode,
            int level,
            int maxHp,
            List<MoveSetup> moves
    ) {
        public CombatantSetup {
            Objects.requireNonNull(speciesKey, "Species key cannot be null.");
            Objects.requireNonNull(name, "Combatant name cannot be null.");
            Objects.requireNonNull(elementCode, "Combatant element cannot be null.");
            if (level < 1 || maxHp < 1 || moves == null || moves.isEmpty() || moves.size() > Monster.MAX_SKILLS) {
                throw new IllegalArgumentException("Combatant setup is invalid.");
            }
            moves = List.copyOf(moves);
        }
    }

    public record BattleCommand(CommandType type, int moveIndex, String itemId) {
        public static BattleCommand skill(int moveIndex) {
            return new BattleCommand(CommandType.SKILL, moveIndex, null);
        }

        public static BattleCommand item(String itemId) {
            return new BattleCommand(CommandType.ITEM, -1, itemId);
        }

        public static BattleCommand escape() {
            return new BattleCommand(CommandType.ESCAPE, -1, null);
        }
    }

    public enum CommandType {
        SKILL,
        ITEM,
        ESCAPE
    }

    public record MoveView(
            String id,
            String name,
            String elementCode,
            int damageMultiplier,
            com.monsterra.domain.model.monster.SkillSlot slot,
            com.monsterra.domain.model.monster.SkillCategory category,
            int cooldown,
            int initialCooldown,
            List<com.monsterra.domain.model.monster.SkillEffect> effects
    ) {
        public MoveView {
            effects = List.copyOf(effects);
        }
    }

    public record CombatantView(
            String speciesKey,
            String name,
            String elementCode,
            int level,
            int experience,
            int experienceToNextLevel,
            int hp,
            int maxHp,
            List<MoveView> moves
    ) {
    }

    public record BattleEventView(String type, String description) {
    }

    public record BattleView(
            CombatantView player,
            CombatantView opponent,
            List<BattleEventView> events,
            String outcome,
            boolean finished,
            boolean actionAccepted,
            boolean captured,
            int potions,
            int captureOrbs,
            int experienceAwarded,
            int experienceCandiesAwarded,
            int moneyAwarded
    ) {
    }
}