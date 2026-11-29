package com.deihs.mms.db;

import com.deihs.mms.dao.UserDao;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.*;

class SecurityIntegrationTest {

    private static boolean dbAvailable() {
        try (Connection c = Database.getConnection()) { return c != null && c.isValid(2); }
        catch (Exception e) { return false; }
    }

    @Test
    void uniqueEmailIndexExists() throws Exception {
        Assumptions.assumeTrue(dbAvailable(), "Local DB not available");
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SHOW INDEX FROM users WHERE Key_name='uk_users_email'")) {
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "uk_users_email index should exist");
            }
        }
    }

    @Test
    void lastAdminGuardCountsOtherActiveAdmins() throws Exception {
        Assumptions.assumeTrue(dbAvailable(), "Local DB not available");
        UserDao dao = new UserDao();
        int id1 = 0, id2 = 0;
        try {
            id1 = dao.create("IT-ADM-1", "it_admin1_" + System.nanoTime(), "x", "A", "One",
                    "it_admin1_" + System.nanoTime() + "@example.test", null, "IT", "ADMIN", true);
            id2 = dao.create("IT-ADM-2", "it_admin2_" + System.nanoTime(), "x", "B", "Two",
                    "it_admin2_" + System.nanoTime() + "@example.test", null, "IT", "ADMIN", true);
            assertTrue(dao.countActiveAdminsExcluding(id1) >= 1);
        } finally {
            cleanupUsers(id1, id2);
        }
    }

    @Test
    void securityColumnsExist() throws Exception {
        Assumptions.assumeTrue(dbAvailable(), "Local DB not available");
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT failed_attempts, locked_until, must_change_password FROM users LIMIT 1")) {
            ps.executeQuery();
        }
    }

    private static void cleanupUsers(int... ids) {
        for (int id : ids) {
            if (id <= 0) continue;
            try (Connection c = Database.getConnection();
                 PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE user_id=?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            } catch (Exception ignored) { }
        }
    }
}
