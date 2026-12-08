package com.deihs.mms.model;

import java.time.LocalDate;

/**
 * Data record/model representing schedule draft used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record ScheduleDraft(
        Integer facilityId,
        Integer equipmentId,
        String title,
        String description,
        String frequency,
        LocalDate nextDueDate,
        Integer assignedTo
) {
}
