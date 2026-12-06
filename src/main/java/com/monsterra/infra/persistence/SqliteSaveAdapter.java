package com.monsterra.infra.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.monsterra.application.port.GameCatalog;
import com.monsterra.application.port.SavePort;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.exception.PersistenceException;
import com.monsterra.domain.mechanic.progression.DefaultProgressionService;
import com.monsterra.domain.mechanic.progression.MonsterFactory;
import com.monsterra.domain.mechanic.progression.ProgressionService;
import com.monsterra.domain.model.item.Inventory;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Skill;
import com.monsterra.domain.model.monster.Species;
import com.monsterra.domain.model.monster.Stats;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.player.Team;
import com.monsterra.domain.model.player.Trainer;
import com.monsterra.domain.state.GameState;
import com.monsterra.domain.state.WorldProgress;
import com.monsterra.infra.loader.JsonGameCatalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * SQLite-backed implementation of {@link SavePort} with schema validation,
 * domain integrity checks on load, and transactional writes.
 */
public final class SqliteSaveAdapter implements SavePort {

    public static final String DEFAULT_SAVE_ID = "default";
    public static final int CURRENT_SCHEMA_VERSION = 1;
    private static final String SCHEMA_RESOURCE = "/database/schema/save_schema.sql";

    private final String jdbcUrl;
    private final Path databasePath;
    private final SpeciesRegistryView speciesRegistryView;
    private final ProgressionService progressionService;
    private final Gson gson = new GsonBuilder().create();

    public SqliteSaveAdapter() {
        this(defaultDatabasePath());
    }

    public SqliteSaveAdapter(Path databasePath) {
        this(databasePath, JsonGameCatalog.loadDefault(), new DefaultProgressionService());
    }

    public SqliteSaveAdapter(Path databasePath, GameCatalog catalog, ProgressionService progressionService) {
        Objects.requireNonNull(databasePath, "Database path cannot be null.");
        GameCatalog resolvedCatalog = Objects.requireNonNull(catalog, "GameCatalog cannot be null.");
        this.progressionService = Objects.requireNonNull(progressionService, "ProgressionService cannot be null.");
        this.databasePath = databasePath.toAbsolutePath().normalize();
        this.speciesRegistryView = new SpeciesRegistryView(resolvedCatalog);
        ensureParentDirectory(this.databasePath);
        this.jdbcUrl = "jdbc:sqlite:" + this.databasePath;
        initializeSchema();
    }

    private static Path defaultDatabasePath() {
        String configuredPath = System.getProperty("monsterra.save.path");
        if (configuredPath != null && !configuredPath.isBlank()) {
            return Path.of(configuredPath);
        }
        return Path.of(System.getProperty("user.home"), ".monsterra", "saves.sqlite");
    }

    private static void ensureParentDirectory(Path databasePath) {
        Path parent = databasePath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException ex) {
                throw new PersistenceException("Failed to create database directory: " + parent, ex);
            }
        }
    }

    private void initializeSchema() {
        String ddl = readSchemaDdl();
        try (Connection connection = openConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(ddl);
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to initialize SQLite save schema.", ex);
        }
    }

    private static String readSchemaDdl() {
        try (InputStream stream = SqliteSaveAdapter.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (stream == null) {
                throw new PersistenceException("Missing SQL schema resource: " + SCHEMA_RESOURCE);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new PersistenceException("Failed to read SQL schema resource: " + SCHEMA_RESOURCE, ex);
        }
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    @Override
    public void saveGame(String saveId, GameState gameState) {
        String resolvedSaveId = normalizeSaveId(saveId);
        if (gameState == null || gameState.getTrainer() == null) {
            throw new PersistenceException("Cannot save null GameState or Trainer.");
        }

        gameState.updateSaveTimestamp();
        SaveSnapshotDto snapshot = toSnapshot(gameState);
        String payloadJson = gson.toJson(snapshot);

        String sql = """
                INSERT INTO save_slots (save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp, payload_json)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(save_id) DO UPDATE SET
                    schema_version = excluded.schema_version,
                    trainer_id = excluded.trainer_id,
                    trainer_name = excluded.trainer_name,
                    current_area_id = excluded.current_area_id,
                    save_timestamp = excluded.save_timestamp,
                    payload_json = excluded.payload_json
                """;

        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, resolvedSaveId);
                statement.setInt(2, CURRENT_SCHEMA_VERSION);
                statement.setString(3, gameState.getTrainer().getId());
                statement.setString(4, gameState.getTrainer().getName());
                statement.setString(5, gameState.getWorldProgress().getCurrentAreaId());
                statement.setLong(6, gameState.getSaveTimestamp());
                statement.setString(7, payloadJson);
                statement.executeUpdate();
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to save game to slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public Optional<GameState> loadGame(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = "SELECT schema_version, payload_json FROM save_slots WHERE save_id = ?";

        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, resolvedSaveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                int schemaVersion = resultSet.getInt("schema_version");
                if (schemaVersion != CURRENT_SCHEMA_VERSION) {
                    throw new PersistenceException("Unsupported save schema version: " + schemaVersion);
                }
                return Optional.of(deserializeAndValidate(resultSet.getString("payload_json")));
            }
        } catch (SQLException ex) {
            throw new PersistenceException("PERSISTENCE_FAILURE: Failed to read save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public boolean hasSave(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM save_slots WHERE save_id = ?")) {
            statement.setString(1, resolvedSaveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to check save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public boolean hasSaveData() {
        String sql = "SELECT 1 FROM save_slots LIMIT 1";
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next();
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to check save data availability.", ex);
        }
    }

    @Override
    public Optional<SaveSummary> getSaveSummary(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = """
                SELECT save_id, schema_version, trainer_name, current_area_id, save_timestamp, payload_json
                FROM save_slots
                WHERE save_id = ?
                """;
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, resolvedSaveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                String payload = resultSet.getString("payload_json");
                SaveSnapshotDto dto = gson.fromJson(payload, SaveSnapshotDto.class);
                String leadSpeciesId = null;
                String leadName = null;
                int leadLevel = 1;
                int badgeCount = 0;
                if (dto != null && dto.trainer != null) {
                    badgeCount = dto.trainer.badges != null ? dto.trainer.badges.size() : 0;
                    if (dto.trainer.collection != null && !dto.trainer.collection.isEmpty()) {
                        String leadId = (dto.trainer.teamMonsterIds != null && !dto.trainer.teamMonsterIds.isEmpty())
                                ? dto.trainer.teamMonsterIds.getFirst()
                                : dto.trainer.collection.getFirst().id;
                        for (MonsterDto m : dto.trainer.collection) {
                            if (m.id.equals(leadId)) {
                                leadSpeciesId = m.speciesId;
                                leadName = m.nickname != null && !m.nickname.isBlank() ? m.nickname : m.speciesId;
                                leadLevel = m.level;
                                break;
                            }
                        }
                    }
                }
                return Optional.of(new SaveSummary(
                        resultSet.getString("save_id"),
                        resultSet.getString("trainer_name"),
                        resultSet.getString("current_area_id"),
                        leadSpeciesId,
                        leadName,
                        leadLevel,
                        badgeCount,
                        resultSet.getLong("save_timestamp")
                ));
            }
        } catch (SQLException | JsonParseException ex) {
            return Optional.empty();
        }
    }

    /**
     * Reads lightweight metadata for the given save slot without loading the full payload.
     */
    public Optional<SaveSlotMetadata> getSaveMetadata(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = """
                SELECT save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp
                FROM save_slots
                WHERE save_id = ?
                """;
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, resolvedSaveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new SaveSlotMetadata(
                        resultSet.getString("save_id"),
                        resultSet.getInt("schema_version"),
                        resultSet.getString("trainer_id"),
                        resultSet.getString("trainer_name"),
                        resultSet.getString("current_area_id"),
                        resultSet.getLong("save_timestamp")
                ));
            }
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to read metadata for save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public void deleteSave(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM save_slots WHERE save_id = ?")) {
            statement.setString(1, resolvedSaveId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to delete save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    private static String normalizeSaveId(String saveId) {
        return (saveId == null || saveId.isBlank()) ? DEFAULT_SAVE_ID : saveId.trim();
    }

    private SaveSnapshotDto toSnapshot(GameState state) {
        Trainer trainer = state.getTrainer();
        SaveSnapshotDto dto = new SaveSnapshotDto();
        dto.schemaVersion = CURRENT_SCHEMA_VERSION;
        dto.saveTimestamp = state.getSaveTimestamp();

        dto.trainer = new TrainerDto();
        dto.trainer.id = trainer.getId();
        dto.trainer.name = trainer.getName();
        dto.trainer.money = trainer.getMoney();
        dto.trainer.badges = new ArrayList<>(trainer.getBadges());
        dto.trainer.activeTeamIndex = trainer.getTeam().getActiveIndex();
        dto.trainer.teamMonsterIds = trainer.getTeam().getMembers().stream()
                .map(Monster::getId)
                .toList();

        dto.trainer.collection = new ArrayList<>();
        for (Monster monster : trainer.getCollection()) {
            dto.trainer.collection.add(toMonsterDto(monster));
        }

        dto.inventory = new HashMap<>(state.getInventory().getItems());

        WorldProgress worldProgress = state.getWorldProgress();
        dto.worldProgress = new WorldProgressDto();
        dto.worldProgress.currentAreaId = worldProgress.getCurrentAreaId();
        dto.worldProgress.unlockedAreas = new ArrayList<>(worldProgress.getUnlockedAreas());
        dto.worldProgress.defeatedGyms = new ArrayList<>(worldProgress.getDefeatedGyms());
        dto.worldProgress.defeatedBosses = new ArrayList<>(worldProgress.getDefeatedBosses());
        dto.worldProgress.unlockedRegions = new ArrayList<>(worldProgress.getUnlockedRegions());
        dto.worldProgress.storyStep = worldProgress.getStoryStep();
        dto.worldProgress.gameCompleted = worldProgress.isGameCompleted();

        GameSettings settings = state.getSettings();
        dto.settings = new SettingsDto();
        dto.settings.musicVolume = settings.getMusicVolume();
        dto.settings.sfxVolume = settings.getSfxVolume();
        dto.settings.textSpeed = settings.getTextSpeed();
        dto.settings.autoSaveEnabled = settings.isAutoSaveEnabled();

        return dto;
    }

    private static MonsterDto toMonsterDto(Monster monster) {
        MonsterDto dto = new MonsterDto();
        dto.id = monster.getId();
        dto.speciesId = monster.getSpecies().getId();
        dto.nickname = monster.getNickname();
        dto.level = monster.getLevel();
        dto.ascensionPhase = monster.getAscensionPhase();
        dto.experience = monster.getExperience();
        dto.currentHp = monster.getCurrentHp();
        dto.statusEffect = monster.getStatusEffect().name();
        dto.statusEffects = new HashMap<>();
        dto.statusEffectValues = new HashMap<>();
        monster.getStatusEffects().forEach(effect ->
                dto.statusEffects.put(effect.name(), monster.getStatusEffectDuration(effect)));
        monster.getStatusEffects().forEach(effect ->
                dto.statusEffectValues.put(effect.name(), monster.getStatusEffectValue(effect)));
        dto.skills = new ArrayList<>();
        for (Skill skill : monster.getSkills()) {
            SkillStateDto state = new SkillStateDto();
            state.skillId = skill.getId();
            dto.skills.add(state);
        }
        return dto;
    }

    private GameState deserializeAndValidate(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new PersistenceException("SAVE_CORRUPTED: Save payload is empty.");
        }
        SaveSnapshotDto dto;
        try {
            dto = gson.fromJson(payloadJson, SaveSnapshotDto.class);
        } catch (JsonParseException ex) {
            throw new PersistenceException("SAVE_CORRUPTED: Invalid JSON in save payload.", ex);
        }

        if (dto == null || dto.schemaVersion != CURRENT_SCHEMA_VERSION || dto.trainer == null) {
            throw new PersistenceException("SAVE_CORRUPTED: Missing required save header or trainer data.");
        }
        if (isBlank(dto.trainer.id) || isBlank(dto.trainer.name)) {
            throw new PersistenceException("SAVE_CORRUPTED: Trainer ID and name are required.");
        }
        if (dto.trainer.money < 0) {
            throw new PersistenceException("SAVE_CORRUPTED: Trainer money cannot be negative.");
        }
        if (dto.trainer.collection == null || dto.trainer.collection.isEmpty()) {
            throw new PersistenceException("SAVE_CORRUPTED: Trainer collection cannot be empty.");
        }
        if (dto.trainer.teamMonsterIds == null || dto.trainer.teamMonsterIds.isEmpty()
                || dto.trainer.teamMonsterIds.size() > Team.MAX_TEAM_SIZE) {
            throw new PersistenceException("SAVE_CORRUPTED: Invalid team size in save data.");
        }

        Map<String, Monster> monstersById = new HashMap<>();
        List<Monster> collection = new ArrayList<>();
        for (MonsterDto monsterDto : dto.trainer.collection) {
            Monster monster = rebuildMonster(monsterDto);
            if (monstersById.putIfAbsent(monster.getId(), monster) != null) {
                throw new PersistenceException("SAVE_CORRUPTED: Duplicate monster ID in collection: "
                        + monster.getId());
            }
            collection.add(monster);
        }

        Team team = new Team();
        for (String teamMonsterId : dto.trainer.teamMonsterIds) {
            Monster member = monstersById.get(teamMonsterId);
            if (member == null) {
                throw new PersistenceException("SAVE_CORRUPTED: Team references missing monster: "
                        + teamMonsterId);
            }
            if (!team.addMonster(member)) {
                throw new PersistenceException("SAVE_CORRUPTED: Duplicate or overflowing team member: "
                        + teamMonsterId);
            }
        }
        if (dto.trainer.activeTeamIndex >= 0 && dto.trainer.activeTeamIndex < team.size()) {
            team.switchActiveMonster(dto.trainer.activeTeamIndex);
        }

        Inventory inventory = new Inventory();
        if (dto.inventory != null) {
            for (Map.Entry<String, Integer> entry : dto.inventory.entrySet()) {
                if (isBlank(entry.getKey()) || entry.getValue() == null || entry.getValue() < 0) {
                    throw new PersistenceException("SAVE_CORRUPTED: Invalid inventory entry: " + entry.getKey());
                }
                if (entry.getValue() > 0) {
                    inventory.addItem(entry.getKey(), entry.getValue());
                }
            }
        }

        Trainer trainer = new Trainer(
                dto.trainer.id,
                dto.trainer.name,
                team,
                collection,
                inventory,
                dto.trainer.money,
                dto.trainer.badges
        );

        WorldProgress worldProgress = rebuildWorldProgress(dto.worldProgress);
        GameSettings settings = rebuildSettings(dto.settings);
        long timestamp = dto.saveTimestamp > 0 ? dto.saveTimestamp : System.currentTimeMillis();

        return new GameState(trainer, inventory, worldProgress, settings, timestamp);
    }

    private Monster rebuildMonster(MonsterDto dto) {
        if (dto == null || isBlank(dto.id) || isBlank(dto.speciesId)) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster entry missing ID or speciesId.");
        }
        if (dto.level < 1 || dto.level > DefaultProgressionService.MAX_LEVEL) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster level out of range: " + dto.level);
        }
        if (dto.experience < 0) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster experience cannot be negative.");
        }

        Species species = speciesRegistryView.findById(dto.speciesId)
                .orElseThrow(() -> new PersistenceException("SAVE_CORRUPTED: Unknown species ID: " + dto.speciesId));

        int ascensionPhase = dto.ascensionPhase;
        if (ascensionPhase == 0 && dto.level > 20) {
            ascensionPhase = dto.level == 100 ? 5 : Math.min(4, (dto.level - 1) / 20);
        }
        if (ascensionPhase < 0 || ascensionPhase > 5) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster Ascension Phase out of range: "
                    + ascensionPhase);
        }
        int levelCap = ascensionPhase == 5 ? 100 : (ascensionPhase + 1) * 20;
        int minimumLevel = ascensionPhase == 0 ? 1 : ascensionPhase * 20;
        if (dto.level < minimumLevel || dto.level > levelCap
                || (ascensionPhase == 5 && dto.level != 100)) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster level exceeds its Ascension Phase cap: "
                    + dto.level);
        }

        Stats stats = progressionService.statsForLevel(species, dto.level, ascensionPhase);
        if (dto.currentHp < 0 || dto.currentHp > stats.getMaxHp()) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster HP out of bounds for " + dto.id);
        }

        List<Skill> skills = new ArrayList<>();
        if (dto.skills != null && !dto.skills.isEmpty()) {
            for (SkillStateDto skillDto : dto.skills) {
                if (skillDto == null || isBlank(skillDto.skillId)) {
                    throw new PersistenceException("SAVE_CORRUPTED: Skill entry missing skillId.");
                }
                Skill template = speciesRegistryView.findSkillById(skillDto.skillId)
                        .orElseThrow(() -> new PersistenceException("SAVE_CORRUPTED: Unknown skill ID: "
                                + skillDto.skillId));
                Skill copy = MonsterFactory.copySkill(template);
                skills.add(copy);
            }
        } else {
            skills.addAll(MonsterFactory.copyUpToMaxSkills(species.getLearnableSkills()));
        }

        Monster monster = new Monster(
                dto.id, species, dto.nickname, dto.level, dto.experience, stats, skills, ascensionPhase);
        monster.setCurrentHp(dto.currentHp);
        if (dto.statusEffects != null && !dto.statusEffects.isEmpty()) {
            for (Map.Entry<String, Integer> entry : dto.statusEffects.entrySet()) {
                try {
                    StatusEffect effect = StatusEffect.valueOf(entry.getKey());
                    double value = dto.statusEffectValues == null
                            ? 0.0 : dto.statusEffectValues.getOrDefault(entry.getKey(), 0.0);
                    if (entry.getValue() == null || !monster.addStatusEffect(effect, entry.getValue(), value)) {
                        throw new PersistenceException("SAVE_CORRUPTED: Invalid status condition: " + entry.getKey());
                    }
                } catch (IllegalArgumentException ex) {
                    throw new PersistenceException("SAVE_CORRUPTED: Invalid status condition: " + entry.getKey(), ex);
                }
            }
        } else if (!isBlank(dto.statusEffect)) {
            try {
                monster.setStatusEffect(StatusEffect.valueOf(dto.statusEffect));
            } catch (IllegalArgumentException ex) {
                throw new PersistenceException("SAVE_CORRUPTED: Invalid status effect: " + dto.statusEffect, ex);
            }
        }
        return monster;
    }

    private WorldProgress rebuildWorldProgress(WorldProgressDto dto) {
        if (dto == null || isBlank(dto.currentAreaId)) {
            throw new PersistenceException("SAVE_CORRUPTED: WorldProgress missing currentAreaId.");
        }
        if (speciesRegistryView.findAreaById(dto.currentAreaId).isEmpty()) {
            throw new PersistenceException("SAVE_CORRUPTED: Unknown area ID: " + dto.currentAreaId);
        }
        Set<String> unlocked = dto.unlockedAreas != null ? new HashSet<>(dto.unlockedAreas) : new HashSet<>();
        Set<String> defeatedGyms = dto.defeatedGyms != null
                ? new HashSet<>(dto.defeatedGyms) : new HashSet<>();
        Set<String> defeatedBosses = dto.defeatedBosses != null
                ? new HashSet<>(dto.defeatedBosses) : new HashSet<>();
        Set<String> unlockedRegions = dto.unlockedRegions != null
                ? new HashSet<>(dto.unlockedRegions) : new HashSet<>();
        return new WorldProgress(dto.currentAreaId, unlocked, defeatedBosses, defeatedGyms,
                unlockedRegions, dto.storyStep, dto.gameCompleted);
    }

    private static GameSettings rebuildSettings(SettingsDto dto) {
        if (dto == null) {
            return new GameSettings();
        }
        return new GameSettings(dto.musicVolume, dto.sfxVolume, dto.textSpeed, dto.autoSaveEnabled);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Small adapter so the persistence layer only depends on the catalog read contract.
     */
    private static final class SpeciesRegistryView {
        private final GameCatalog catalog;

        private SpeciesRegistryView(GameCatalog catalog) {
            this.catalog = catalog;
        }

        private Optional<Species> findById(String speciesId) {
            return catalog.getSpeciesRegistry().findById(speciesId);
        }

        private Optional<Skill> findSkillById(String skillId) {
            return catalog.findSkillById(skillId);
        }

        private Optional<com.monsterra.domain.model.world.AreaDefinition> findAreaById(String areaId) {
            return catalog.findAreaById(areaId);
        }
    }

    private static final class SaveSnapshotDto {
        int schemaVersion;
        long saveTimestamp;
        TrainerDto trainer;
        Map<String, Integer> inventory;
        WorldProgressDto worldProgress;
        SettingsDto settings;
    }

    private static final class TrainerDto {
        String id;
        String name;
        int money;
        List<String> badges;
        int activeTeamIndex;
        List<String> teamMonsterIds;
        List<MonsterDto> collection;
    }

    private static final class MonsterDto {
        String id;
        String speciesId;
        String nickname;
        int level;
        int ascensionPhase;
        int experience;
        int currentHp;
        String statusEffect;
        Map<String, Integer> statusEffects;
        Map<String, Double> statusEffectValues;
        List<SkillStateDto> skills;
    }

    private static final class SkillStateDto {
        String skillId;
    }

    private static final class WorldProgressDto {
        String currentAreaId;
        List<String> unlockedAreas;
        List<String> defeatedGyms;
        List<String> defeatedBosses;
        List<String> unlockedRegions;
        int storyStep;
        boolean gameCompleted;
    }

    private static final class SettingsDto {
        double musicVolume;
        double sfxVolume;
        String textSpeed;
        boolean autoSaveEnabled;
    }
}
