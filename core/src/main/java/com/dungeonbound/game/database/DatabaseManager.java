package com.dungeonbound.game.database;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Base64;


import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Local SQLite account storage for the Windows desktop version of DungeonBound.
 *
 * The database is stored outside the game installation in:
 *   %USERPROFILE%\.dungeonbound\dungeonbound.db
 *
 * All public database methods open and close their own connection. Call them
 * from a background thread, not from the LibGDX render thread.
 */
public final class DatabaseManager {

    private static final int HASH_ITERATIONS = 120_000;
    private static final int HASH_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static volatile String activeUsername;

    private DatabaseManager() {
    }

    private static String databaseUrl() throws SQLException {
        String userHome = System.getProperty("user.home");
        if (userHome == null || userHome.trim().isEmpty()) {
            throw new SQLException("Could not determine the Windows user folder.");
        }

        File folder = new File(userHome, ".dungeonbound");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new SQLException("Could not create the DungeonBound data folder.");
        }

        File databaseFile = new File(folder, "dungeonbound.db");
        return "jdbc:sqlite:" + databaseFile.getAbsolutePath();
    }

    private static Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(databaseUrl());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }

    /** Creates the database and tables if they do not already exist. */
    public static void initialize() throws SQLException {
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement()) {

            statement.execute(
                "CREATE TABLE IF NOT EXISTS users (" +
                "user_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT NOT NULL COLLATE NOCASE UNIQUE, " +
                "password_hash TEXT NOT NULL, " +
                "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                "last_login TEXT" +
                ")"
            );

            statement.execute(
                "CREATE TABLE IF NOT EXISTS login_history (" +
                "login_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER, " +
                "attempted_username TEXT NOT NULL, " +
                "login_time TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                "status TEXT NOT NULL CHECK(status IN ('SUCCESS', 'FAILED')), " +
                "FOREIGN KEY(user_id) REFERENCES users(user_id) ON DELETE SET NULL" +
                ")"
            );

            statement.execute(
                "CREATE TABLE IF NOT EXISTS player_progress (" +
                "username TEXT PRIMARY KEY COLLATE NOCASE, " +
                "progress_json TEXT NOT NULL, " +
                "updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY(username) REFERENCES users(username) ON DELETE CASCADE" +
                ")"
            );

            statement.execute(
                "CREATE TABLE IF NOT EXISTS tutorial_progress (" +
                "username TEXT PRIMARY KEY COLLATE NOCASE, " +
                "completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0, 1)), " +
                "updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY(username) REFERENCES users(username) ON DELETE CASCADE" +
                ")"
            );

            statement.execute(
                "CREATE INDEX IF NOT EXISTS idx_login_history_user_time " +
                "ON login_history(user_id, login_time)"
            );
        }
    }

    /** Creates a player account. Passwords are stored as salted PBKDF2 hashes. */
    public static RegistrationResult registerUser(String username, String password) {
        String cleanUsername = username == null ? "" : username.trim();

        if (cleanUsername.isEmpty()) {
            return new RegistrationResult(false, "Please enter a username.");
        }
        if (cleanUsername.length() > 50) {
            return new RegistrationResult(false, "Username must be 50 characters or fewer.");
        }
        if (password == null || password.length() < 4) {
            return new RegistrationResult(false, "Password must be at least 4 characters.");
        }

        try {
            initialize();
            String passwordHash = hashPassword(password);

            try (Connection connection = openConnection();
                 PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO users(username, password_hash) VALUES(?, ?)")) {
                insert.setString(1, cleanUsername);
                insert.setString(2, passwordHash);
                insert.executeUpdate();
            }

            return new RegistrationResult(true, "Account created successfully.");
        } catch (SQLException e) {
            if (isUniqueConstraintError(e)) {
                return new RegistrationResult(false, "That username is already taken.");
            }
            e.printStackTrace();
            return new RegistrationResult(false,
                "Could not create the account. Please check the database setup.");
        } catch (Exception e) {
            e.printStackTrace();
            return new RegistrationResult(false, "Could not secure the password.");
        }
    }

    /** Checks credentials, records every attempt, and updates last_login on success. */
    public static LoginResult loginUser(String username, String password) {
        String cleanUsername = username == null ? "" : username.trim();

        if (cleanUsername.isEmpty() || password == null || password.isEmpty()) {
            return new LoginResult(false, "Enter your username and password.");
        }

        try {
            initialize();

            try (Connection connection = openConnection()) {
                connection.setAutoCommit(false);

                long userId = -1L;
                String storedHash = null;

                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT user_id, password_hash FROM users WHERE username = ?")) {
                    query.setString(1, cleanUsername);
                    try (ResultSet result = query.executeQuery()) {
                        if (result.next()) {
                            userId = result.getLong("user_id");
                            storedHash = result.getString("password_hash");
                        }
                    }
                }

                boolean valid = storedHash != null && verifyPassword(password, storedHash);

                if (valid) {
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE user_id = ?")) {
                        update.setLong(1, userId);
                        update.executeUpdate();
                    }
                }

                try (PreparedStatement history = connection.prepareStatement(
                        "INSERT INTO login_history(user_id, attempted_username, status) " +
                        "VALUES(?, ?, ?)")) {
                    if (userId > 0L) {
                        history.setLong(1, userId);
                    } else {
                        history.setNull(1, java.sql.Types.INTEGER);
                    }
                    history.setString(2, cleanUsername);
                    history.setString(3, valid ? "SUCCESS" : "FAILED");
                    history.executeUpdate();
                }

                connection.commit();

                if (valid) {
                    activeUsername = cleanUsername;
                    return new LoginResult(true, "Login successful.");
                }
                return new LoginResult(false, "Invalid username or password.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return new LoginResult(false,
                "Could not connect to the local database. Please try again.");
        }
    }


    /** Username belonging to the account that most recently logged in. */
    public static String getActiveUsername() { return activeUsername; }

    /** Saves the current account's game progress as JSON in SQLite. Call from a background thread. */
    public static boolean savePlayerProgress(String progressJson) {
        String username = activeUsername;
        if (username == null || username.trim().isEmpty() || progressJson == null) return false;
        try {
            initialize();
            try (Connection connection = openConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO player_progress(username, progress_json, updated_at) VALUES(?, ?, CURRENT_TIMESTAMP) " +
                     "ON CONFLICT(username) DO UPDATE SET progress_json = excluded.progress_json, updated_at = CURRENT_TIMESTAMP")) {
                statement.setString(1, username);
                statement.setString(2, progressJson);
                statement.executeUpdate();
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Loads the current account's saved game progress. Call from a background thread. */
    public static String loadPlayerProgress() {
        String username = activeUsername;
        if (username == null || username.trim().isEmpty()) return null;
        try {
            initialize();
            try (Connection connection = openConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "SELECT progress_json FROM player_progress WHERE username = ?")) {
                statement.setString(1, username);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? result.getString("progress_json") : null;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Records tutorial completion independently from the frequently autosaved game state. */
    public static boolean markTutorialCompleted() {
        String username = activeUsername;
        if (username == null || username.trim().isEmpty()) return false;
        try {
            initialize();
            try (Connection connection = openConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO tutorial_progress(username, completed, updated_at) VALUES(?, 1, CURRENT_TIMESTAMP) " +
                     "ON CONFLICT(username) DO UPDATE SET completed = 1, updated_at = CURRENT_TIMESTAMP")) {
                statement.setString(1, username);
                statement.executeUpdate();
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Returns whether the currently logged-in account has completed the tutorial. */
    public static boolean isTutorialCompleted() {
        String username = activeUsername;
        if (username == null || username.trim().isEmpty()) return false;
        try {
            initialize();
            try (Connection connection = openConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "SELECT completed FROM tutorial_progress WHERE username = ?")) {
                statement.setString(1, username);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt("completed") == 1;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static boolean isUniqueConstraintError(SQLException e) {
        String message = e.getMessage();
        return message != null &&
            (message.toLowerCase().contains("unique") ||
             message.toLowerCase().contains("constraint"));
    }

    private static String hashPassword(String password) throws Exception {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, HASH_ITERATIONS, HASH_BITS);

        Base64.Encoder encoder = Base64.getEncoder();
        return "pbkdf2$" + HASH_ITERATIONS + "$" +
            encoder.encodeToString(salt) + "$" +
            encoder.encodeToString(hash);
    }

    private static boolean verifyPassword(String password, String stored) throws Exception {
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
            return false;
        }

        int iterations = Integer.parseInt(parts[1]);
        byte[] salt = Base64.getDecoder().decode(parts[2]);
        byte[] expected = Base64.getDecoder().decode(parts[3]);
        byte[] actual = pbkdf2(password.toCharArray(), salt, iterations, expected.length * 8);

        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2(char[] password, byte[] salt,
                                 int iterations, int bits) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, bits);
        try {
            SecretKeyFactory factory =
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    public static final class RegistrationResult {
        public final boolean success;
        public final String message;

        private RegistrationResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static final class LoginResult {
        public final boolean success;
        public final String message;

        private LoginResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
}
