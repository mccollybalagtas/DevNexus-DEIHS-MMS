package com.deihs.mms.model;

import java.time.LocalDateTime;

/**
 * Data record/model representing audit log entry used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record AuditLogEntry(
        long id,
        String actor,
        String action,
        String entityType,
        String entityId,
        String details,
        String ipAddress,
        String oldValues,
        String newValues,
        LocalDateTime createdAt
) {
}
