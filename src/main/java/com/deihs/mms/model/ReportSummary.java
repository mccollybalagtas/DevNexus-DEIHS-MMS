package com.deihs.mms.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Data record/model representing report summary used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record ReportSummary(
        LocalDate from,
        LocalDate to,
        int totalRequests,
        int openRequests,
        int completedRequests,
        int overdueRequests,
        BigDecimal totalCost,
        BigDecimal totalPartsCost,
        double totalDowntimeHours,
        List<CountRow> byStatus,
        List<CountRow> byPriority,
        List<CountRow> byCategory,
        List<CountRow> byFacility,
        List<CountRow> byMonth
) {
    public record CountRow(String label, int count, BigDecimal amount) {
        public CountRow(String label, int count) {
            this(label, count, null);
        }
    }
}
