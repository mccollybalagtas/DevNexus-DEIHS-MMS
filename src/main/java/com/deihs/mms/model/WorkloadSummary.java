package com.deihs.mms.model;

/**
 * Data record/model representing workload summary used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record WorkloadSummary(
        int userId,
        String name,
        int openRequests,
        int overdue,
        int dueToday,
        int dueSoon,
        int slaBreached
) {}
