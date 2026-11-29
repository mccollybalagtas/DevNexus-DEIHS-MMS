package com.deihs.mms.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One dated entry in a request's work log: what was done, how long the asset
 * was down, and when the work started and finished. Work logs feed the
 * downtime figure in Reports.
 */
public record WorkLog(
        int id,
        int personnelId,
        String personnel,
        String actions,
        BigDecimal downtimeHours,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {
    public BigDecimal downtimeOrZero() {
        return downtimeHours == null ? BigDecimal.ZERO : downtimeHours;
    }
}
