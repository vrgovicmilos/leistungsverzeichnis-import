package dev.vrgovic.lv.importing.draft;

import dev.vrgovic.lv.catalog.CleaningSchedule;

/**
 * A cleaning performance type as read from the file. {@code cleaningCategory} is spelled like the
 * referenced category when the reference resolves; empty or invalid fields are {@code null}.
 */
public record PerformanceTypeDraft(
    int row,
    String name,
    String cleaningCategory,
    CleaningSchedule cleaningSchedule,
    Boolean active,
    Integer estimatedDurationMinutes) {}
