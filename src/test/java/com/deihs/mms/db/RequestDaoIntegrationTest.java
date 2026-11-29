package com.deihs.mms.db;

import com.deihs.mms.dao.DashboardDao;
import com.deihs.mms.dao.RequestDao;
import com.deihs.mms.model.DashboardData;
import com.deihs.mms.model.RequestRow;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RequestDaoIntegrationTest {

    private static boolean dbAvailable() {
        try (Connection c = Database.getConnection()) {
            return c != null && c.isValid(2);
        } catch (Exception e) {
            return false;
        }
    }

    @Test
    void slaBreachedFilterReturnsOnlyActiveBreachedRequests() throws Exception {
        Assumptions.assumeTrue(dbAvailable(), "Local DB not available");
        RequestDao dao = new RequestDao();
        List<RequestRow> rows = dao.search(null, "SLA_BREACHED", null, null, null, false);
        Set<String> active = Set.of("PENDING", "ASSIGNED", "IN_PROGRESS", "ON_HOLD");
        for (RequestRow r : rows) {
            assertTrue(active.contains(r.status()), "SLA_BREACHED filter returned non-active status: " + r.status());
            assertTrue(r.slaBreached(), "SLA_BREACHED filter returned row not marked breached: " + r.ticketNo());
        }
    }

    @Test
    void dashboardLoadReturnsConsistentCounts() throws Exception {
        Assumptions.assumeTrue(dbAvailable(), "Local DB not available");
        DashboardData data = new DashboardDao().load(DashboardDao.Scope.ALL);
        assertNotNull(data);
        assertTrue(data.pending() >= 0);
        assertTrue(data.overdue() >= 0);
        assertTrue(data.slaBreached() >= 0);
        assertTrue(data.unassignedCritical() >= 0);
        assertTrue(data.total() >= 0);
    }
}
