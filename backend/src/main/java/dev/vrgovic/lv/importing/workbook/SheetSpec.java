package dev.vrgovic.lv.importing.workbook;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** One sheet of the workbook contract with its columns in template order. */
public record SheetSpec(String name, List<ColumnSpec> columns) {

  public SheetSpec {
    columns = List.copyOf(columns);
  }

  /** Finds a column by header text, ignoring case. */
  public Optional<ColumnSpec> column(String header) {
    String wanted = header.toLowerCase(Locale.ROOT);
    return columns.stream()
        .filter(column -> column.name().toLowerCase(Locale.ROOT).equals(wanted))
        .findFirst();
  }
}
