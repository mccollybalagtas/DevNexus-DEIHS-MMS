package com.deihs.mms.db;

import com.deihs.mms.dao.RequestDao;
import com.deihs.mms.dao.RequestDetailDao;
import com.deihs.mms.model.RequestRow;
import org.junit.jupiter.api.*;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BugFixIntegrationTest {

    private static boolean dbAvailable() {
        try (Connection c = Database.getConnection()) { return c != null && c.isValid(2); }
        catch (Exception e) { return false; }
    }

    private final List<Integer> requestIds = new ArrayList<>();
    private final List<Integer> recordIds = new ArrayList<>();

    @BeforeEach
    void check() { Assumptions.assumeTrue(dbAvailable(), "Local DB not available"); }

    @AfterEach
    void cleanup() throws Exception {
        try (Connection c = Database.getConnection()) {
            for (Integer rid : recordIds) {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM maintenance_records WHERE record_id=?")) { ps.setInt(1, rid); ps.executeUpdate(); }
            }
            for (Integer id : requestIds) {
                for (String sql : new String[]{
                        "DELETE FROM request_parts WHERE request_id=?",
                        "DELETE FROM attachments WHERE request_id=?",
                        "DELETE FROM request_comments WHERE request_id=?",
                        "DELETE FROM request_history WHERE request_id=?",
                        "DELETE FROM maintenance_records WHERE request_id=?",
                        "DELETE FROM requests WHERE request_id=?"}) {
                    try (PreparedStatement ps = c.prepareStatement(sql)) { ps.setInt(1, id); ps.executeUpdate(); } catch (Exception ignored) {}
                }
                // requests table name in this schema is maintenance_requests
                for (String sql : new String[]{
                        "DELETE FROM request_parts WHERE request_id=?",
                        "DELETE FROM attachments WHERE request_id=?",
                        "DELETE FROM request_comments WHERE request_id=?",
                        "DELETE FROM request_history WHERE request_id=?",
                        "DELETE FROM maintenance_records WHERE request_id=?",
                        "DELETE FROM maintenance_requests WHERE request_id=?"}) {
                    try (PreparedStatement ps = c.prepareStatement(sql)) { ps.setInt(1, id); ps.executeUpdate(); } catch (Exception ignored) {}
                }
            }
        }
    }

    @Test
    void overdueFilterReturnsOnlyActivePastDue() throws Exception {
        RequestDao dao = new RequestDao();
        List<RequestRow> rows = dao.search(null, "OVERDUE", null, null, null, false);
        Set<String> active = Set.of("PENDING", "ASSIGNED", "IN_PROGRESS", "ON_HOLD");
        for (RequestRow r : rows) {
            assertTrue(active.contains(r.status()), "OVERDUE returned non-active: " + r.status());
            assertTrue(r.overdue(), "OVERDUE returned non-overdue row: " + r.ticketNo());
        }
    }

    @Test
    void detailDaoChangeStatusClearsCompletedAtOnReopen() throws Exception {
        int reqId = insertRequest("IN_PROGRESS", 1, 3, LocalDate.now().minusDays(1));
        // mark completed
        new RequestDetailDao().changeStatus(reqId, 2, "IN_PROGRESS", "COMPLETED", "done");
        // reopen
        boolean ok = new RequestDetailDao().changeStatus(reqId, 2, "COMPLETED", "IN_PROGRESS", "reopen");
        assertTrue(ok);
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT status, completed_at, closed_at FROM maintenance_requests WHERE request_id=?")) {
            ps.setInt(1, reqId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("IN_PROGRESS", rs.getString("status"));
                assertNull(rs.getTimestamp("completed_at"));
                assertNull(rs.getTimestamp("closed_at"));
            }
        }
    }

    @Test
    void reassignKeepsInProgressStatus() throws Exception {
        int reqId = insertRequest("IN_PROGRESS", 1, 3, null);
        boolean ok = new RequestDetailDao().assign(reqId, 4, 2, "IN_PROGRESS", "reassign");
        assertTrue(ok);
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT status, assigned_to FROM maintenance_requests WHERE request_id=?")) {
            ps.setInt(1, reqId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("IN_PROGRESS", rs.getString("status"));
                assertEquals(4, rs.getInt("assigned_to"));
            }
        }
    }

    private int insertRequest(String status, int requesterId, Integer assignedTo, LocalDate targetDate) throws Exception {
        String ticket = "T" + String.valueOf(System.nanoTime()).substring(6);
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO maintenance_requests(ticket_no, requester_id, assigned_to, category_id, facility_id, priority, status, title, description, target_date, reported_at) VALUES (?,?,?,?,?,?,?,?,?,?,NOW())",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, ticket);
            ps.setInt(2, requesterId);
            if (assignedTo == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, assignedTo);
            ps.setInt(4, 1);
            ps.setInt(5, 1);
            ps.setString(6, "MEDIUM");
            ps.setString(7, status);
            ps.setString(8, "ITEST " + ticket);
            ps.setString(9, "integration test");
            if (targetDate == null) ps.setNull(10, Types.DATE); else ps.setDate(10, Date.valueOf(targetDate));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                int id = rs.getInt(1);
                requestIds.add(id);
                return id;
            }
        }
    }
}
