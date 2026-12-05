package com.monsterra.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.monsterra.exception.PersistenceException;
import com.monsterra.model.GameState;
import com.monsterra.model.item.Inventory;
import com.monsterra.model.monster.Monster;
import com.monsterra.model.monster.Skill;
import com.monsterra.model.monster.Species;
import com.monsterra.model.monster.Stats;
import com.monsterra.model.monster.StatusEffect;
import com.monsterra.model.player.Team;
import com.monsterra.model.player.Trainer;
import com.monsterra.model.world.GameSettings;
import com.monsterra.model.world.WorldProgress;
import com.monsterra.service.DefaultProgressionService;
import com.monsterra.service.GameDataCatalog;
import com.monsterra.service.MonsterFactory;
import com.monsterra.service.SaveService;
import com.monsterra.service.SpeciesRegistry;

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
 * SQLite-backed implementation of {@link SaveService} with schema validation,
 * domain integrity checks on load, and transactional writes.
 */
public class SqliteSaveService implements SaveService {

    public static final String DEFAULT_SAVE_ID = "default";
    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final String DEFAULT_DB_PATH = "database/monsterra.db";
    private static final String SCHEMA_RESOURCE = "/database/schema/save_schema.sql";

    private final String jdbcUrl;
    private final SpeciesRegistry speciesRegistry;
    private final GameDataCatalog catalog;
    private final DefaultProgressionService progressionService;
    private final Gson gson = new GsonBuilder().create();

    public SqliteSaveService(GameDataCatalog catalog, DefaultProgressionService progressionService) {
        this(Path.of(DEFAULT_DB_PATH), catalog, progressionService);
    }

    public SqliteSaveService(Path databasePath, GameDataCatalog catalog, DefaultProgressionService progressionService) {
        Objects.requireNonNull(databasePath, "Database path cannot be null.");
        this.catalog = Objects.requireNonNull(catalog, "GameDataCatalog cannot be null.");
        this.speciesRegistry = catalog.getSpeciesRegistry();
        this.progressionService = Objects.requireNonNull(progressionService, "ProgressionService cannot be null.");
        ensureParentDirectory(databasePath);
        this.jdbcUrl = "jdbc:sqlite:" + databasePath.toAbsolutePath();
        initializeSchema();
    }

    private static void ensureParentDirectory(Path databasePath) {
        Path parent = databasePath.toAbsolutePath().getParent();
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
        try (Connection conn = openConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(ddl);
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to initialize SQLite save schema.", ex);
        }
    }

    private static String readSchemaDdl() {
        try (InputStream stream = SqliteSaveService.class.getResourceAsStream(SCHEMA_RESOURCE)) {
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
    public void saveGame(GameState gameState) {
        saveGame(DEFAULT_SAVE_ID, gameState);
    }

    /**
     * Saves the given {@link GameState} into the specified save slot atomically.
     */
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

        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, resolvedSaveId);
                ps.setInt(2, CURRENT_SCHEMA_VERSION);
                ps.setString(3, gameState.getTrainer().getId());
                ps.setString(4, gameState.getTrainer().getName());
                ps.setString(5, gameState.getWorldProgress().getCurrentAreaId());
                ps.setLong(6, gameState.getSaveTimestamp());
                ps.setString(7, payloadJson);
                ps.executeUpdate();
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to save game to slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public GameState loadGame(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = "SELECT schema_version, payload_json FROM save_slots WHERE save_id = ?";

        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, resolvedSaveId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new PersistenceException("SAVE_NOT_FOUND: No save data found for slot '" + resolvedSaveId + "'.");
                }
                int schemaVersion = rs.getInt("schema_version");
                if (schemaVersion != CURRENT_SCHEMA_VERSION) {
                    throw new PersistenceException("Unsupported save schema version: " + schemaVersion);
                }
                String payloadJson = rs.getString("payload_json");
                return deserializeAndValidate(payloadJson);
            }
        } catch (SQLException ex) {
            throw new PersistenceException("PERSISTENCE_FAILURE: Failed to read save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    @Override
    public boolean hasSaveData() {
        String sql = "SELECT 1 FROM save_slots LIMIT 1";
        try (Connection conn = openConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next();
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to check save data availability.", ex);
        }
    }

    @Override
    public void deleteSave(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = "DELETE FROM save_slots WHERE save_id = ?";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, resolvedSaveId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to delete save slot '" + resolvedSaveId + "'.", ex);
        }
    }

    /**
     * Reads metadata for the given save slot without loading full payloads.
     */
    public Optional<SaveSlotMetadata> getSaveMetadata(String saveId) {
        String resolvedSaveId = normalizeSaveId(saveId);
        String sql = """
                SELECT save_id, schema_version, trainer_id, trainer_name, current_area_id, save_timestamp
                FROM save_slots
                WHERE save_id = ?
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, resolvedSaveId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new SaveSlotMetadata(
                        rs.getString("save_id"),
                        rs.getInt("schema_version"),
                        rs.getString("trainer_id"),
                        rs.getString("trainer_name"),
                        rs.getString("current_area_id"),
                        rs.getLong("save_timestamp")
                ));
            }
        } catch (SQLException ex) {
            throw new PersistenceException("Failed to read metadata for save slot '" + resolvedSaveId + "'.", ex);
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
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, resolvedSaveId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                String payload = rs.getString("payload_json");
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
                        rs.getString("save_id"),
                        rs.getString("trainer_name"),
                        rs.getString("current_area_id"),
                        leadSpeciesId,
                        leadName,
                        leadLevel,
                        badgeCount,
                        rs.getLong("save_timestamp")
                ));
            }
        } catch (SQLException | JsonParseException ex) {
            return Optional.empty();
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

        WorldProgress wp = state.getWorldProgress();
        dto.worldProgress = new WorldProgressDto();
        dto.worldProgress.currentAreaId = wp.getCurrentAreaId();
        dto.worldProgress.unlockedAreas = new ArrayList<>(wp.getUnlockedAreas());
        dto.worldProgress.defeatedBosses = new ArrayList<>(wp.getDefeatedBosses());
        dto.worldProgress.storyStep = wp.getStoryStep();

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
        dto.experience = monster.getExperience();
        dto.currentHp = monster.getCurrentHp();
        dto.statusEffect = monster.getStatusEffect().name();
        dto.skills = new ArrayList<>();
        for (Skill skill : monster.getSkills()) {
            SkillStateDto s = new SkillStateDto();
            s.skillId = skill.getId();
            s.pp = skill.getPp();
            dto.skills.add(s);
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
        for (MonsterDto mDto : dto.trainer.collection) {
            Monster monster = rebuildMonster(mDto);
            if (monstersById.putIfAbsent(monster.getId(), monster) != null) {
                throw new PersistenceException("SAVE_CORRUPTED: Duplicate monster ID in collection: " + monster.getId());
            }
            collection.add(monster);
        }

        Team team = new Team();
        for (String teamMonsterId : dto.trainer.teamMonsterIds) {
            Monster member = monstersById.get(teamMonsterId);
            if (member == null) {
                throw new PersistenceException("SAVE_CORRUPTED: Team references missing monster: " + teamMonsterId);
            }
            if (!team.addMonster(member)) {
                throw new PersistenceException("SAVE_CORRUPTED: Duplicate or overflowing team member: " + teamMonsterId);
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

        Species species = speciesRegistry.findById(dto.speciesId)
                .orElseThrow(() -> new PersistenceException("SAVE_CORRUPTED: Unknown species ID: " + dto.speciesId));

        Stats stats = progressionService.statsForLevel(species, dto.level);
        if (dto.currentHp < 0 || dto.currentHp > stats.getMaxHp()) {
            throw new PersistenceException("SAVE_CORRUPTED: Monster HP out of bounds for " + dto.id);
        }

        List<Skill> skills = new ArrayList<>();
        if (dto.skills != null && !dto.skills.isEmpty()) {
            for (SkillStateDto sDto : dto.skills) {
                if (sDto == null || isBlank(sDto.skillId)) {
                    throw new PersistenceException("SAVE_CORRUPTED: Skill entry missing skillId.");
                }
                Skill template = catalog.findSkillById(sDto.skillId)
                        .orElseThrow(() -> new PersistenceException("SAVE_CORRUPTED: Unknown skill ID: " + sDto.skillId));
                Skill copy = MonsterFactory.copySkill(template);
                if (sDto.pp < 0 || sDto.pp > copy.getMaxPp()) {
                    throw new PersistenceException("SAVE_CORRUPTED: Skill PP out of bounds for " + sDto.skillId);
                }
                copy.setPp(sDto.pp);
                skills.add(copy);
            }
        } else {
            skills.addAll(MonsterFactory.copyUpToMaxSkills(species.getLearnableSkills()));
        }

        Monster monster = new Monster(dto.id, species, dto.nickname, dto.level, dto.experience, stats, skills);
        monster.setCurrentHp(dto.currentHp);
        if (!isBlank(dto.statusEffect)) {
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
        if (catalog.findAreaById(dto.currentAreaId).isEmpty()) {
            throw new PersistenceException("SAVE_CORRUPTED: Unknown area ID: " + dto.currentAreaId);
        }
        Set<String> unlocked = dto.unlockedAreas != null ? new HashSet<>(dto.unlockedAreas) : new HashSet<>();
        Set<String> defeatedBosses = dto.defeatedBosses != null ? new HashSet<>(dto.defeatedBosses) : new HashSet<>();
        return new WorldProgress(dto.currentAreaId, unlocked, defeatedBosses, dto.storyStep);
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
        int experience;
        int currentHp;
        String statusEffect;
        List<SkillStateDto> skills;
    }

    private static final class SkillStateDto {
        String skillId;
        int pp;
    }

    private static final class WorldProgressDto {
        String currentAreaId;
        List<String> unlockedAreas;
        List<String> defeatedBosses;
        int storyStep;
    }

    private static final class SettingsDto {
        double musicVolume;
        double sfxVolume;
        String textSpeed;
        boolean autoSaveEnabled;
    }
}
