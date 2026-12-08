package com.deihs.mms.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Data record/model representing part receiving used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record PartReceiving(
        int id,
        int partId,
        String partName,
        int quantity,
        BigDecimal unitCost,
        String supplier,
        String referenceNo,
        String notes,
        String receivedBy,
        LocalDateTime receivedAt
) {}
