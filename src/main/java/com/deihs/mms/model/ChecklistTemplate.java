package com.deihs.mms.model;
import java.util.List;
/**
 * Data record/model representing checklist template used across UI/services/DAOs.
 * Role in system: part of DEIHS MMS (JavaFX + MySQL + LAN portal).
 */
public record ChecklistTemplate(int id, String name, String category, String description, boolean active, List<String> items) {}
