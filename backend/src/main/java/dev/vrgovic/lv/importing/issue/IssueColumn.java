package dev.vrgovic.lv.importing.issue;

/**
 * A column as the user sees it: the header name and the Excel column letter ({@code null} when the
 * column is missing from the sheet).
 */
public record IssueColumn(String name, String letter) {}
