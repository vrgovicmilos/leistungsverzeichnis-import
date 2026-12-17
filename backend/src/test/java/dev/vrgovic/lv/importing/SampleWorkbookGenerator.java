package dev.vrgovic.lv.importing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Writes the committed sample workbooks to {@code samples/}. Not part of the build (the class name
 * does not match Surefire's test patterns); run it explicitly after changing a sample:
 *
 * <pre>
 * ./mvnw test -Dtest=SampleWorkbookGenerator -Dsurefire.failIfNoSpecifiedTests=false
 * </pre>
 */
class SampleWorkbookGenerator {

  static final Path SAMPLES = Path.of("..", "samples");

  @Test
  void generateSamples() throws IOException {
    Files.createDirectories(SAMPLES);
    Files.write(SAMPLES.resolve("valid.xlsx"), valid().bytes());
    Files.write(SAMPLES.resolve("invalid.xlsx"), invalid().bytes());
    Files.write(SAMPLES.resolve("large.xlsx"), large().bytes());
    generateChangedSample();
  }

  /** Writes only {@code valid-changed.xlsx}, leaving the other samples' bytes untouched. */
  @Test
  void generateChangedSample() throws IOException {
    Files.createDirectories(SAMPLES);
    Files.write(SAMPLES.resolve("valid-changed.xlsx"), validChanged().bytes());
  }

  /**
   * A complete, warning-free Leistungsverzeichnis. The first category references the area type
   * "Lager" in the last row of AreaTypes, and the first performance type a category further down.
   */
  static WorkbookFixtures.Builder valid() {
    WorkbookFixtures.Builder workbook = WorkbookFixtures.empty();
    for (String areaType : List.of("Büro", "Sanitär", "Küche", "Treppenhaus", "Lager")) {
      workbook.row("AreaTypes", areaType);
    }
    return workbook
        .row("Categories", "Lagerflächen reinigen", "LAGER", 50, "Lager")
        .row("Categories", "Bodenflächen reinigen", "BODEN", 10, "Büro")
        .row("Categories", "Arbeitsplätze reinigen", "ARBEIT", 20, "Büro")
        .row("Categories", "Sanitärobjekte reinigen", "SANITAER", 10, "Sanitär")
        .row("Categories", "Verbrauchsmaterial auffüllen", "VERBRAUCH", 20, "Sanitär")
        .row("Categories", "Küchenzeile reinigen", "KUECHE", 10, "Küche")
        .row("Categories", "Treppen und Geländer reinigen", "TREPPE", 10, "Treppenhaus")
        .row("PerformanceTypes", "Abfall leeren", "Arbeitsplätze reinigen", "DAILY", true, 5)
        .row("PerformanceTypes", "Böden saugen", "Bodenflächen reinigen", "DAILY", true, 15)
        .row("PerformanceTypes", "Böden nass wischen", "Bodenflächen reinigen", "WEEKLY", true, 20)
        .row(
            "PerformanceTypes",
            "Schreibtische abwischen",
            "Arbeitsplätze reinigen",
            "WEEKLY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "WC und Urinale reinigen",
            "Sanitärobjekte reinigen",
            "DAILY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "Waschbecken und Armaturen reinigen",
            "Sanitärobjekte reinigen",
            "DAILY",
            true,
            8)
        .row(
            "PerformanceTypes",
            "Seife und Papier auffüllen",
            "Verbrauchsmaterial auffüllen",
            "DAILY",
            "ja",
            5)
        .row(
            "PerformanceTypes",
            "Spülmaschine ausräumen",
            "Küchenzeile reinigen",
            "DAILY",
            false,
            10)
        .row(
            "PerformanceTypes", "Kühlschrank reinigen", "Küchenzeile reinigen", "MONTHLY", true, 30)
        .row(
            "PerformanceTypes",
            "Handläufe desinfizieren",
            "Treppen und Geländer reinigen",
            "WEEKLY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "Stufen wischen",
            "Treppen und Geländer reinigen",
            "BIWEEKLY",
            true,
            25)
        .row("PerformanceTypes", "Regale abstauben", "Lagerflächen reinigen", "MONTHLY", true, 40);
  }

  /**
   * {@link #valid()} after typical edits, for the preview demo: "Böden saugen" takes 20 instead of
   * 15 minutes, "Regale abstauben" is renamed to "Regale und Ablagen abstauben", "Seife und Papier
   * auffüllen" moves to "Sanitärobjekte reinigen", and the category "Verbrauchsmaterial auffüllen"
   * is removed.
   */
  static WorkbookFixtures.Builder validChanged() {
    WorkbookFixtures.Builder workbook = WorkbookFixtures.empty();
    for (String areaType : List.of("Büro", "Sanitär", "Küche", "Treppenhaus", "Lager")) {
      workbook.row("AreaTypes", areaType);
    }
    return workbook
        .row("Categories", "Lagerflächen reinigen", "LAGER", 50, "Lager")
        .row("Categories", "Bodenflächen reinigen", "BODEN", 10, "Büro")
        .row("Categories", "Arbeitsplätze reinigen", "ARBEIT", 20, "Büro")
        .row("Categories", "Sanitärobjekte reinigen", "SANITAER", 10, "Sanitär")
        .row("Categories", "Küchenzeile reinigen", "KUECHE", 10, "Küche")
        .row("Categories", "Treppen und Geländer reinigen", "TREPPE", 10, "Treppenhaus")
        .row("PerformanceTypes", "Abfall leeren", "Arbeitsplätze reinigen", "DAILY", true, 5)
        .row("PerformanceTypes", "Böden saugen", "Bodenflächen reinigen", "DAILY", true, 20)
        .row("PerformanceTypes", "Böden nass wischen", "Bodenflächen reinigen", "WEEKLY", true, 20)
        .row(
            "PerformanceTypes",
            "Schreibtische abwischen",
            "Arbeitsplätze reinigen",
            "WEEKLY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "WC und Urinale reinigen",
            "Sanitärobjekte reinigen",
            "DAILY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "Waschbecken und Armaturen reinigen",
            "Sanitärobjekte reinigen",
            "DAILY",
            true,
            8)
        .row(
            "PerformanceTypes",
            "Seife und Papier auffüllen",
            "Sanitärobjekte reinigen",
            "DAILY",
            "ja",
            5)
        .row(
            "PerformanceTypes",
            "Spülmaschine ausräumen",
            "Küchenzeile reinigen",
            "DAILY",
            false,
            10)
        .row(
            "PerformanceTypes", "Kühlschrank reinigen", "Küchenzeile reinigen", "MONTHLY", true, 30)
        .row(
            "PerformanceTypes",
            "Handläufe desinfizieren",
            "Treppen und Geländer reinigen",
            "WEEKLY",
            true,
            10)
        .row(
            "PerformanceTypes",
            "Stufen wischen",
            "Treppen und Geländer reinigen",
            "BIWEEKLY",
            true,
            25)
        .row(
            "PerformanceTypes",
            "Regale und Ablagen abstauben",
            "Lagerflächen reinigen",
            "MONTHLY",
            true,
            40);
  }

  /** At least one issue of every check that can be reported together with a draft. */
  static WorkbookFixtures.Builder invalid() {
    return WorkbookFixtures.empty()
        // DUPLICATES: "büro" equals "Büro"
        .row("AreaTypes", "Büro")
        .row("AreaTypes", "Sanitär")
        .row("AreaTypes", "büro")
        // FILE (warning): unknown column "Bemerkung"
        .sheet("Categories", "name", "code", "sort_order", "cleaning_area_type", "Bemerkung")
        .row("Categories", "Bodenflächen reinigen", "BODEN", 10, "Büro", null)
        .row("Categories", "Sanitärobjekte reinigen", "SANITAER", 20, "Sanitär", null)
        // DUPLICATES: code "boden" equals "BODEN"; FORMAT: sort order 1.5
        .row("Categories", "Teppiche reinigen", "boden", 1.5, "Büro", "neu")
        // REQUIRED: blank area type
        .row("Categories", "Fenster reinigen", null, null, " ", null)
        // REFERENCES: unknown area type; COMPLETENESS: no performance types
        .row("Categories", "Glasflächen reinigen", null, null, "Außenbereich", null)
        .row("PerformanceTypes", "Abfall leeren", "Bodenflächen reinigen", "DAILY", true, 5)
        // FORMAT: text duration, unknown schedule
        .row(
            "PerformanceTypes", "Böden saugen", "Bodenflächen reinigen", "JÄHRLICH", true, "15 Min")
        // FORMAT: formula
        .row(
            "PerformanceTypes",
            "WC reinigen",
            "Sanitärobjekte reinigen",
            "DAILY",
            true,
            WorkbookFixtures.formula("10+5"))
        // FORMAT: active; COMPLETENESS: no schedule
        .row("PerformanceTypes", "Spiegel putzen", "Sanitärobjekte reinigen", null, "vielleicht", 5)
        // REFERENCES: unknown category
        .row("PerformanceTypes", "Teppich saugen", "Teppichböden", "WEEKLY", true, 10)
        // REQUIRED: blank name
        .row("PerformanceTypes", null, "Bodenflächen reinigen", "WEEKLY", true, 10);
  }

  private static final List<String> AREAS =
      List.of(
          "Büro",
          "Sanitär",
          "Küche",
          "Flur",
          "Treppenhaus",
          "Lager",
          "Besprechungsraum",
          "Empfang",
          "Archiv",
          "Technikraum");

  private static final List<String> ACTIVITIES =
      List.of(
          "Bodenflächen reinigen",
          "Arbeitsplätze reinigen",
          "Sanitärobjekte reinigen",
          "Verbrauchsmaterial auffüllen",
          "Abfall entsorgen",
          "Glasflächen reinigen",
          "Türen und Zargen reinigen",
          "Heizkörper reinigen",
          "Lichtschalter desinfizieren",
          "Fensterbänke abwischen",
          "Teppiche saugen",
          "Hartböden wischen",
          "Spinnweben entfernen",
          "Mobiliar abstauben",
          "Küchengeräte reinigen",
          "Spiegel reinigen",
          "Handläufe desinfizieren",
          "Eingangsmatten reinigen",
          "Regale abstauben");

  private static final List<String> TASKS =
      List.of(
          "Sichtreinigung",
          "Unterhaltsreinigung",
          "Grundreinigung",
          "Zwischenreinigung",
          "Desinfektion");

  private static final List<String> SCHEDULES = List.of("DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY");

  /**
   * Exactly 10,000 data rows: 100 area types, 1,900 categories (19 per area type) and 8,000
   * performance types (at least 4 per category). Valid and warning-free.
   */
  static WorkbookFixtures.Builder large() {
    WorkbookFixtures.Builder workbook = WorkbookFixtures.empty();
    int areaTypes = 100;
    int categories = ACTIVITIES.size() * areaTypes;
    int performanceTypes = 10_000 - areaTypes - categories;
    for (int a = 0; a < areaTypes; a++) {
      workbook.row("AreaTypes", areaName(a));
    }
    for (int c = 0; c < categories; c++) {
      workbook.row(
          "Categories", categoryName(c), String.format("K%04d", c + 1), c + 1, areaName(c % 100));
    }
    for (int p = 0; p < performanceTypes; p++) {
      int category = p % categories;
      workbook.row(
          "PerformanceTypes",
          TASKS.get(p / categories) + " – " + categoryName(category),
          categoryName(category),
          SCHEDULES.get(p % SCHEDULES.size()),
          p % 7 != 0,
          5 + p % 55);
    }
    return workbook;
  }

  private static String areaName(int index) {
    return String.format("%s %02d", AREAS.get(index % AREAS.size()), index / AREAS.size() + 1);
  }

  private static String categoryName(int index) {
    return ACTIVITIES.get(index / 100) + " – " + areaName(index % 100);
  }
}
