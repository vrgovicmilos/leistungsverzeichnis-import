package dev.vrgovic.lv.importing.draft;

/**
 * A cleaning category as read from the file. {@code cleaningAreaType} is spelled like the
 * referenced area type when the reference resolves; empty or invalid fields are {@code null}.
 */
public record CategoryDraft(
    int row, String name, String code, Integer sortOrder, String cleaningAreaType) {}
