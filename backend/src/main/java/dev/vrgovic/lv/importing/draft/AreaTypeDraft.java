package dev.vrgovic.lv.importing.draft;

/** A cleaning area type as read from the file; {@code row} is the Excel row number. */
public record AreaTypeDraft(int row, String name) {}
