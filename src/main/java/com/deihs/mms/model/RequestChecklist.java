package com.deihs.mms.model;
import java.time.LocalDateTime;
import java.util.List;
/**
 * Data record/model representing request checklist used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record RequestChecklist(int id, int requestId, String name, LocalDateTime createdAt, List<RequestChecklistItem> items) {}
