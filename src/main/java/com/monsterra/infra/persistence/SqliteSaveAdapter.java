package com.monsterra.infra.persistence;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.monsterra.application.port.SavePort;
import com.monsterra.domain.state.GameState;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.Optional;

public final class SqliteSaveAdapter implements SavePort {
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS game_saves (
                save_id TEXT PRIMARY KEY NOT NULL,
                payload TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """;

    private final Path databasePath;
    private final String jdbcUrl;
    private final Gson gson = new Gson();

    public SqliteSaveAdapter() {
        this(defaultDatabasePath());
    }

    public SqliteSaveAdapter(Path databasePath) {
        this.databasePath = Objects.requireNonNull(databasePath, "Database path cannot be null.")
                .toAbsolutePath()
                .normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.databasePath;
        initializeSchema();
    }

    @Override
    public void saveGame(String saveId, GameState gameState) {
        validateSaveId(saveId);
        Objects.requireNonNull(gameState, "Game state cannot be null.");
        gameState.updateSaveTimestamp();
        String sql = """
                INSERT INTO game_saves (save_id, payload, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT(save_id) DO UPDATE SET
                    payload = excluded.payload,
                    updated_at = excluded.updated_at
                """;

        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, saveId);
            statement.setString(2, gson.toJson(gameState));
            statement.setLong(3, gameState.getSaveTimestamp());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("save", saveId, exception);
        }
    }

    @Override
    public Optional<GameState> loadGame(String saveId) {
        validateSaveId(saveId);
        String sql = "SELECT payload FROM game_saves WHERE save_id = ?";
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, saveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                String payload = resultSet.getString("payload");
                try {
                    GameState gameState = gson.fromJson(payload, GameState.class);
                    if (gameState == null
                            || gameState.getTrainer() == null
                            || gameState.getInventory() == null
                            || gameState.getWorldProgress() == null
                            || gameState.getSettings() == null) {
                        throw new JsonParseException("Save payload does not contain a complete game state.");
                    }
                    return Optional.of(gameState);
                } catch (JsonParseException exception) {
                    throw persistenceFailure("parse", saveId, exception);
                }
            }
        } catch (SQLException exception) {
            throw persistenceFailure("load", saveId, exception);
        }
    }

    @Override
    public boolean hasSave(String saveId) {
        validateSaveId(saveId);
        String sql = "SELECT 1 FROM game_saves WHERE save_id = ?";
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, saveId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw persistenceFailure("check", saveId, exception);
        }
    }

    @Override
    public boolean hasSaveData() {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT EXISTS(SELECT 1 FROM game_saves)")) {
            return resultSet.next() && resultSet.getBoolean(1);
        } catch (SQLException exception) {
            throw persistenceFailure("check save data", "all slots", exception);
        }
    }

    @Override
    public void deleteSave(String saveId) {
        validateSaveId(saveId);
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM game_saves WHERE save_id = ?")) {
            statement.setString(1, saveId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("delete", saveId, exception);
        }
    }

    private void initializeSchema() {
        try {
            Path parent = databasePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Connection connection = openConnection(); Statement statement = connection.createStatement()) {
                statement.execute(CREATE_TABLE);
            }
        } catch (IOException | SQLException exception) {
            throw persistenceFailure("initialize database", databasePath.toString(), exception);
        }
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    private static Path defaultDatabasePath() {
        String configuredPath = System.getProperty("monsterra.save.path");
        if (configuredPath != null && !configuredPath.isBlank()) {
            return Path.of(configuredPath);
        }
        return Path.of(System.getProperty("user.home"), ".monsterra", "saves.sqlite");
    }

    private static void validateSaveId(String saveId) {
        if (saveId == null || saveId.isBlank()) {
            throw new IllegalArgumentException("Save ID cannot be null or blank.");
        }
    }

    private static IllegalStateException persistenceFailure(String operation, String saveId, Exception cause) {
        return new IllegalStateException("Could not " + operation + " save '" + saveId + "'.", cause);
    }
}