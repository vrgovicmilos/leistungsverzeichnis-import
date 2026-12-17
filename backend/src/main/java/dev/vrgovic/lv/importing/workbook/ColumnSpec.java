package dev.vrgovic.lv.importing.workbook;

/**
 * One column of the workbook contract. {@code maxLength} (in Unicode characters) applies to TEXT
 * columns; {@code null} means no limit.
 */
public record ColumnSpec(String name, FieldType type, boolean required, Integer maxLength) {}
