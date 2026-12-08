package com.deihs.mms.model;

/**
 * Data record/model representing sla policy used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record SlaPolicy(
        int id,
        String priority,
        int targetHours,
        boolean active
) {
    public String targetLabel() {
        if (targetHours % 24 == 0) {
            int days = targetHours / 24;
            return days + (days == 1 ? " day" : " days");
        }
        return targetHours + " hours";
    }
}
