package com.deihs.mms.dao;

import com.deihs.mms.db.Database;
import com.deihs.mms.model.WorkLog;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO (Data Access Object) for maintenance record data; runs SQL queries via Database.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public class MaintenanceRecordDao {

    /**
     * Appends a work-log entry. Only rows created here are flagged
     * {@code logged_work = 1}, so the cost/parts bookkeeping rows that the
     * rest of the system writes do not show up as diary entries.
     */
    public int addWorkLog(int requestId, int personnelId, String actions,
                          BigDecimal downtimeHours, LocalDateTime startedAt,
                          LocalDateTime finishedAt) throws SQLException {
        String sql = """
                INSERT INTO maintenance_records
                    (request_id, personnel_id, actions_taken, downtime_hours,
                     started_at, finished_at, logged_work)
                VALUES (?, ?, ?, ?, ?, ?, 1)
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, requestId);
            ps.setInt(2, personnelId);
            ps.setString(3, actions);
            if (downtimeHours == null) ps.setNull(4, Types.DECIMAL);
            else ps.setBigDecimal(4, downtimeHours);
            if (startedAt == null) ps.setNull(5, Types.TIMESTAMP);
            else ps.setTimestamp(5, Timestamp.valueOf(startedAt));
            if (finishedAt == null) ps.setNull(6, Types.TIMESTAMP);
            else ps.setTimestamp(6, Timestamp.valueOf(finishedAt));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public List<WorkLog> findWorkLogs(int requestId) throws SQLException {
        String sql = """
                SELECT mr.record_id, mr.personnel_id,
                       CONCAT(u.first_name, ' ', u.last_name) AS personnel,
                       mr.actions_taken, mr.downtime_hours,
                       mr.started_at, mr.finished_at, mr.created_at
                  FROM maintenance_records mr
                  JOIN users u ON u.user_id = mr.personnel_id
                 WHERE mr.request_id = ? AND mr.logged_work = 1
                 ORDER BY COALESCE(mr.started_at, mr.created_at) DESC, mr.record_id DESC
                """;
        List<WorkLog> out = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal downtime = rs.getBigDecimal("downtime_hours");
                    Timestamp started = rs.getTimestamp("started_at");
                    Timestamp finished = rs.getTimestamp("finished_at");
                    Timestamp created = rs.getTimestamp("created_at");
                    out.add(new WorkLog(
                            rs.getInt("record_id"),
                            rs.getInt("personnel_id"),
                            rs.getString("personnel"),
                            rs.getString("actions_taken"),
                            downtime,
                            started == null ? null : started.toLocalDateTime(),
                            finished == null ? null : finished.toLocalDateTime(),
                            created == null ? null : created.toLocalDateTime()));
                }
            }
        }
        return out;
    }

    public boolean hasWorkLog(int requestId) throws SQLException {
        String sql = "SELECT 1 FROM maintenance_records WHERE request_id = ? AND logged_work = 1 LIMIT 1";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public BigDecimal findTotalCostByRequest(int requestId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(cost),0) FROM maintenance_records WHERE request_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal v = rs.getBigDecimal(1);
                    return v == null ? BigDecimal.ZERO : v;
                }
            }
        }
        return BigDecimal.ZERO;
    }

    public BigDecimal findPartsCostByRequest(int requestId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(parts_cost),0) FROM maintenance_records WHERE request_id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal v = rs.getBigDecimal(1);
                    return v == null ? BigDecimal.ZERO : v;
                }
            }
        }
        return BigDecimal.ZERO;
    }

    /**
     * Adds (or subtracts) the cost of parts consumed by a request. Runs on the
     * caller's transaction so stock and cost stay in step.
     */
    public void addPartsCost(Connection c, int requestId, int actorId, BigDecimal delta)
            throws SQLException {
        Integer recordId = findLatestRecordId(c, requestId);
        if (recordId != null) {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE maintenance_records SET parts_cost = parts_cost + ? WHERE record_id = ?")) {
                ps.setBigDecimal(1, delta);
                ps.setInt(2, recordId);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO maintenance_records (request_id, personnel_id, actions_taken, parts_cost) "
                            + "VALUES (?, ?, ?, ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, actorId);
                ps.setString(3, "Parts recorded");
                ps.setBigDecimal(4, delta);
                ps.executeUpdate();
            }
        }
    }

    /**
     * Sets repair cost for a request. If a record exists, updates the most recent one;
     * otherwise creates a minimal record attributed to the actor.
     */
    public void upsertCost(int requestId, int actorId, BigDecimal cost) throws SQLException {
        try (Connection c = Database.getConnection()) {
            c.setAutoCommit(false);
            try {
                Integer recordId = findLatestRecordId(c, requestId);
                if (recordId != null) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE maintenance_records SET cost = ? WHERE record_id = ?")) {
                        ps.setBigDecimal(1, cost);
                        ps.setInt(2, recordId);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO maintenance_records (request_id, personnel_id, actions_taken, cost) "
                                    + "VALUES (?, ?, ?, ?)")) {
                        ps.setInt(1, requestId);
                        ps.setInt(2, actorId);
                        ps.setString(3, "Repair cost recorded");
                        ps.setBigDecimal(4, cost);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    private Integer findLatestRecordId(Connection c, int requestId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT record_id FROM maintenance_records WHERE request_id = ? ORDER BY record_id DESC LIMIT 1")) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return null;
    }
}
