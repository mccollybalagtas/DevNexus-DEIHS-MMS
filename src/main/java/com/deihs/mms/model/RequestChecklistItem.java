package com.deihs.mms.model;
import java.time.LocalDateTime;
/**
 * Data record/model representing request checklist item used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record RequestChecklistItem(int id, int checklistId, String text, boolean done, String doneBy, LocalDateTime doneAt, int sortOrder) {}
