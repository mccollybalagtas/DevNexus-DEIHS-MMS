package com.deihs.mms.dao;

import com.deihs.mms.db.Database;
import com.deihs.mms.model.Role;
import com.deihs.mms.model.User;
import com.deihs.mms.model.UserCredentials;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Database access for users (lookup, auth fields, 2FA fields, profile/account updates).
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public class UserDao {

    private static final String BASE_SELECT = """
            SELECT u.user_id, u.employee_no, u.username, u.password_hash,
                   u.first_name, u.last_name, u.email, u.phone,
                   u.department, u.is_active, u.last_login,
                   u.photo_path, u.theme, u.ui_density, u.email_verified,
                   u.failed_attempts, u.locked_until, u.must_change_password,
                   u.two_factor_enabled, u.two_factor_secret, u.two_factor_recovery,
                   u.two_factor_confirmed_at,
                   r.role_code
            FROM users u
            JOIN roles r ON r.role_id = u.role_id
            """;

    public Optional<UserCredentials> findByUsername(String username) throws SQLException {
        String sql = BASE_SELECT + " WHERE u.username = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new UserCredentials(mapUser(rs), rs.getString("password_hash")));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE u.user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
            }
        }
        return Optional.empty();
    }

    /** Find active user by email (case-insensitive). */
    public Optional<User> findActiveByEmail(String email) throws SQLException {
        if (email == null || email.isBlank()) return Optional.empty();
        String sql = BASE_SELECT + " WHERE LOWER(u.email) = LOWER(?) AND u.is_active = 1";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findByEmail(String email) throws SQLException {
        if (email == null || email.isBlank()) return Optional.empty();
        String sql = BASE_SELECT + " WHERE LOWER(u.email) = LOWER(?)";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
            }
        }
        return Optional.empty();
    }

    public List<User> findAll() throws SQLException {
        String sql = BASE_SELECT + " ORDER BY u.last_name, u.first_name";
        List<User> users = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(mapUser(rs));
            }
        }
        return users;
    }

    public List<User> findByRole(Role role) throws SQLException {
        String sql = BASE_SELECT + " WHERE r.role_code = ? AND u.is_active = 1"
                + " ORDER BY u.last_name, u.first_name";
        List<User> users = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role.code());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    users.add(mapUser(rs));
                }
            }
        }
        return users;
    }

    public void touchLastLogin(int userId) throws SQLException {
        String sql = "UPDATE users SET last_login = NOW() WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public boolean usernameExists(String username) throws SQLException {
        return exists("SELECT 1 FROM users WHERE username = ?", username, 0);
    }

    public boolean usernameExists(String username, int excludeId) throws SQLException {
        return exists("SELECT 1 FROM users WHERE username = ? AND user_id <> ?", username, excludeId);
    }

    public boolean employeeNoExists(String employeeNo) throws SQLException {
        return exists("SELECT 1 FROM users WHERE employee_no = ?", employeeNo, 0);
    }

    public boolean emailExists(String email, int excludeId) throws SQLException {
        if (email == null || email.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?) AND user_id <> ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Reads the current hash so a profile password change can verify it. */
    public Optional<String> findPasswordHash(int userId) throws SQLException {
        String sql = "SELECT password_hash FROM users WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getString("password_hash")) : Optional.empty();
            }
        }
    }

    public void updateProfile(int userId, String firstName, String lastName,
                              String email, String department) throws SQLException {
        String sql = """
                UPDATE users
                   SET first_name = ?, last_name = ?, email = ?, department = ?
                 WHERE user_id = ?
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, firstName);
            ps.setString(2, lastName);
            ps.setString(3, email);
            ps.setString(4, department);
            ps.setInt(5, userId);
            ps.executeUpdate();
        }
    }

    public void updateUsername(int userId, String username) throws SQLException {
        String sql = "UPDATE users SET username = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public void updatePhoto(int userId, String photoPath) throws SQLException {
        String sql = "UPDATE users SET photo_path = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, photoPath);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public void updatePreferences(int userId, String theme, String density) throws SQLException {
        String sql = "UPDATE users SET theme = ?, ui_density = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, theme);
            ps.setString(2, density);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    public void setEmailVerified(int userId, boolean verified) throws SQLException {
        String sql = "UPDATE users SET email_verified = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, verified ? 1 : 0);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public boolean employeeNoExists(String employeeNo, int excludeId) throws SQLException {
        return exists("SELECT 1 FROM users WHERE employee_no = ? AND user_id <> ?", employeeNo, excludeId);
    }

    private boolean exists(String sql, String value, int excludeId) throws SQLException {
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, value);
            if (excludeId > 0 || sql.contains("<>")) {
                // only set when placeholder exists; safe for both forms above
                if (sql.contains("<>")) ps.setInt(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int create(String employeeNo, String username, String passwordHash,
                      String firstName, String lastName, String email, String phone,
                      String department, String roleCode, boolean active) throws SQLException {
        String sql = """
                INSERT INTO users
                    (employee_no, username, password_hash, first_name, last_name,
                     email, phone, department, role_id, is_active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, (SELECT role_id FROM roles WHERE role_code = ?), ?)
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            int i = 1;
            ps.setString(i++, employeeNo);
            ps.setString(i++, username);
            ps.setString(i++, passwordHash);
            ps.setString(i++, firstName);
            ps.setString(i++, lastName);
            ps.setString(i++, email);
            ps.setString(i++, phone);
            ps.setString(i++, department);
            ps.setString(i++, roleCode);
            ps.setInt(i++, active ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void update(int userId, String employeeNo, String username,
                       String firstName, String lastName, String email, String phone,
                       String department, String roleCode) throws SQLException {
        String sql = """
                UPDATE users
                   SET employee_no = ?, username = ?, first_name = ?, last_name = ?,
                       email = ?, phone = ?, department = ?,
                       role_id = (SELECT role_id FROM roles WHERE role_code = ?)
                 WHERE user_id = ?
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, employeeNo);
            ps.setString(i++, username);
            ps.setString(i++, firstName);
            ps.setString(i++, lastName);
            ps.setString(i++, email);
            ps.setString(i++, phone);
            ps.setString(i++, department);
            ps.setString(i++, roleCode);
            ps.setInt(i++, userId);
            ps.executeUpdate();
        }
    }

    public void setActive(int userId, boolean active) throws SQLException {
        String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    /**
     * Counts other active administrators. Used to refuse the demotion or
     * deactivation of the final administrator, which would lock everyone out
     * of user management.
     */
    public int countActiveAdminsExcluding(int userId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM users u
                  JOIN roles r ON r.role_id = u.role_id
                 WHERE r.role_code = 'ADMIN' AND u.is_active = 1 AND u.user_id <> ?
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void updatePassword(int userId, String passwordHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ?, must_change_password = 0, failed_attempts = 0, locked_until = NULL WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    /** Admin-initiated reset: sets password and forces a change on next sign-in. */
    public void adminResetPassword(int userId, String passwordHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ?, must_change_password = 1, failed_attempts = 0, locked_until = NULL WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public void clearMustChangePassword(int userId) throws SQLException {
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET must_change_password = 0 WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public void recordLoginFailure(int userId, int maxFailures, int lockMinutes) throws SQLException {
        String sql = """
                UPDATE users
                   SET failed_attempts = failed_attempts + 1,
                       locked_until = CASE WHEN failed_attempts + 1 >= ? THEN DATE_ADD(NOW(), INTERVAL ? MINUTE) ELSE locked_until END
                 WHERE user_id = ?
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, maxFailures);
            ps.setInt(2, lockMinutes);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    public void clearLoginFailures(int userId) throws SQLException {
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public void setMustChangePassword(int userId, boolean value) throws SQLException {
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET must_change_password = ? WHERE user_id = ?")) {
            ps.setInt(1, value ? 1 : 0);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public boolean isLocked(int userId) throws SQLException {
        String sql = "SELECT locked_until IS NOT NULL AND locked_until > NOW() FROM users WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    public void enableTwoFactor(int userId, String secret, String recoveryHashes) throws SQLException {
        String sql = "UPDATE users SET two_factor_enabled = 1, two_factor_secret = ?, two_factor_recovery = ?, two_factor_confirmed_at = NOW() WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, secret);
            ps.setString(2, recoveryHashes);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    public void disableTwoFactor(int userId) throws SQLException {
        String sql = "UPDATE users SET two_factor_enabled = 0, two_factor_secret = NULL, two_factor_recovery = NULL, two_factor_confirmed_at = NULL WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public void updateTwoFactorRecovery(int userId, String recoveryHashes) throws SQLException {
        String sql = "UPDATE users SET two_factor_recovery = ? WHERE user_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, recoveryHashes);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        Timestamp lastLogin = rs.getTimestamp("last_login");
        Timestamp lockedUntil = getTimestampQuietly(rs, "locked_until");
        Timestamp twoFactorConfirmedAt = getTimestampQuietly(rs, "two_factor_confirmed_at");
        return new User(
                rs.getInt("user_id"),
                rs.getString("employee_no"),
                rs.getString("username"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("phone"),
                Role.fromCode(rs.getString("role_code")),
                rs.getString("department"),
                rs.getBoolean("is_active"),
                lastLogin == null ? null : lastLogin.toLocalDateTime(),
                rs.getString("photo_path"),
                rs.getString("theme"),
                rs.getString("ui_density"),
                rs.getBoolean("email_verified"),
                getIntQuietly(rs, "failed_attempts"),
                lockedUntil == null ? null : lockedUntil.toLocalDateTime(),
                getBooleanQuietly(rs, "must_change_password"),
                getBooleanQuietly(rs, "two_factor_enabled"),
                getStringQuietly(rs, "two_factor_secret"),
                getStringQuietly(rs, "two_factor_recovery"),
                twoFactorConfirmedAt == null ? null : twoFactorConfirmedAt.toLocalDateTime()
        );
    }

    private static Timestamp getTimestampQuietly(ResultSet rs, String col) {
        try { return rs.getTimestamp(col); } catch (SQLException ignored) { return null; }
    }
    private static int getIntQuietly(ResultSet rs, String col) {
        try { return rs.getInt(col); } catch (SQLException ignored) { return 0; }
    }
    private static boolean getBooleanQuietly(ResultSet rs, String col) {
        try { return rs.getBoolean(col); } catch (SQLException ignored) { return false; }
    }
    private static String getStringQuietly(ResultSet rs, String col) {
        try { return rs.getString(col); } catch (SQLException ignored) { return null; }
    }
}

