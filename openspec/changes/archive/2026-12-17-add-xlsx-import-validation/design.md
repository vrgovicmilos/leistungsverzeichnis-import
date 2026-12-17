# Design

## Context

The backend has the `catalog` package (package-private entities, public `CatalogService`, public enum `CleaningSchedule`) and the shared error format in `api`. Catalog tables use `utf8mb4_0900_as_ci`, `VARCHAR(255)` names, `VARCHAR(50)` codes and `INT` numbers (see `001-create-catalog.yaml`). There is no POI dependency yet. Tests run with Surefire; Spring tests share one cached context with a MySQL Testcontainer. Motivation and scope: see proposal.md. Required behavior and the exact issue codes: see `specs/import-validation/spec.md`.

## Goals / Non-Goals

**Goals:**
- Pure Java, no Spring, no database: `ImportValidator.validate(InputStream) → ValidationResult` can be unit-tested with in-memory workbooks.
- A new business rule is one new class registered in one list.

**Non-Goals:**
- A cap on the number of issues (a 10,000-row file could yield tens of thousands); the HTTP change decides how many to return.
- Localized or "as Excel shows it in German" display values (see D8).
- Reusing `CatalogSnapshot` records for the draft.

## Decisions

### D1: Package layout in `dev.vrgovic.lv.importing`
- `ImportValidator`: entry point; runs reader → row rules → cross-row rules, sorts issues, builds the draft.
- `issue`: `ValidationIssue(code, severity, check, sheet, row, column, value, params)`, `IssueColumn(name, letter)`, `IssueCode` enum (each code fixes its `Severity` and `Check`), `Severity`, `Check`.
- `workbook`: `WorkbookSchema` (sheets, columns, field types: the single source of the contract, reusable for the template export later), `WorkbookReader` and the read model `SheetData` / `RawRow` / `RawCell`.
- `rule`: `FieldRule` and `CrossRowRule` interfaces and one class per rule.
- `draft`: `ImportDraft(areaTypes, categories, performanceTypes)` with records `AreaTypeDraft`, `CategoryDraft`, `PerformanceTypeDraft`, each with its Excel row number.

Only `ImportValidator`, `ValidationResult`, `issue` and `draft` types are public; the next change needs nothing else.
*Alternative:* one class per sheet with hard-coded checks. Rejected: rules for different sheets would repeat (names, lengths), and adding a rule means editing a large method.

### D2: Pipeline with two rule kinds
1. **Reader** (FILE): type check, open, sheet and header mapping, row limit. Any FILE ERROR returns immediately with no draft, because row rules on a broken structure produce noise.
2. **Field rules** per cell, chained per column as declared in `WorkbookSchema`: `NoFormulaRule` → `RequiredRule` → type rule (`TextRule(maxLength)`, `IntegerRule`, `PositiveRule`, `ScheduleRule`, `BooleanRule`). A rule returns a parsed value, an issue, or "stop" (blank optional field). The first issue stops the chain, so a cell has at most one FORMAT/REQUIRED issue.
3. **Cross-row rules** over the parsed rows of all sheets, in order: `DuplicateNameRule`, `DuplicateCodeRule`, `AreaTypeReferenceRule`, `CategoryReferenceRule`, `RecommendedFieldsRule`, `UnusedAreaTypeRule`, `UnusedCategoryRule`. They run after everything is read, so sheet and row order never matter.

The draft is built from the parsed rows at the end; a field with an issue is `null` in the draft. The draft is only meaningful when there are no errors; the commit change enforces that.
*Alternative:* collect into the draft records directly and run cross-row rules on them. Rejected: cross-row issues need the column letter and the original displayed value, which the draft should not carry.

### D3: Only OOXML .xlsx, POI zip-bomb protection on
The input is copied to a temp file (deleted in `finally`; the HTTP change will bound its size), then `FileMagic.valueOf` must be `OOXML`, else `FILE_NOT_XLSX` (.xls/OLE2, CSV, random bytes). The package is opened with `OPCPackage.open(File, READ)`, which reads zip entries on demand instead of inflating all of them into memory as `OPCPackage.open(InputStream)` does; its workbook part content type must be the plain `.xlsx` main type, else `FILE_NOT_XLSX` (.xlsm, .xltx, .docx). Any `IOException`, `POIXMLException`, `InvalidFormatException`, `NotOfficeXmlFileException` or the zip-bomb `IOException` after the type check → `FILE_UNREADABLE`. `ZipSecureFile` limits stay at their defaults; we do not call `setMinInflateRatio` or `setMaxEntrySize`.
*Alternative:* trust the file name extension or the upload's content type. Rejected: both are client-controlled.

### D4: Row limit checked after loading
The workbook is loaded with `XSSFWorkbook` (user model); then non-blank data rows of the three sheets are counted and more than 10,000 gives `FILE_TOO_MANY_ROWS` before any row rule runs.
*Alternatives:* a streaming SAX prescan that counts rows before loading. Rejected for now to protect the time box; it is the next step if the memory risk below materializes (see Risks). Read everything with the SAX event model. Rejected: formula detection and typed cells need our own handler, much more code for 10,000 rows.

### D5: All contract columns are mandatory in the header
`COLUMN_MISSING` for any absent column, including optional fields like `code`. The file is a snapshot of the whole catalog: a dropped `code` column would silently clear every code on commit. A missing column is far more likely a mistake than an intent to clear a field.
*Alternative:* only require columns of required fields. Rejected for the reason above.

### D6: Name comparison key = ICU4J `Collator` (ROOT, SECONDARY)
`NameKeys.key(String)` returns a `CollationKey` from ICU4J's `Collator.getInstance(ULocale.ROOT)` with strength `SECONDARY` (accents count, case does not) and `CANONICAL_DECOMPOSITION`. It is used for duplicates and reference lookup; references are stored in the draft with the referenced row's spelling. A collator is created per validation run (not thread-safe). `CollationComparisonTest` (Spring + MySQL, reusing the cached context) runs `SELECT CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_as_ci = CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_as_ci` per pair and asserts the Java key agrees.

**Result (MySQL 8.4).** First implemented with `java.text.Collator` as planned; it disagreed on two pairs, so it was replaced by ICU4J (the planned fallback):

| Pair | MySQL `0900_as_ci` | JDK Collator | ICU4J |
|---|---|---|---|
| Büro / büro | equal | equal | equal |
| Büro / Buro | different | different | different |
| Straße / STRASSE | different | **equal** | different |
| Straße / Strasse | different | **equal** | different |
| STRAẞE / straße | equal | – | equal |
| Ærger / Aerger | different | – | different |
| ﬁnal / final (ligature) | equal | – | equal |
| Boden-Reinigung / BodenReinigung | different | different | different |
| Büro 1 / Büro1 | different | different | different |

In UCA 9.0 (MySQL's 0900 tables) ß expands to "ss" with a *secondary* (accent-level) difference, so an accent-sensitive collation keeps them apart; the JDK's own tables make it a tertiary (case-level) difference. With the JDK key, a file with "Straße" and "Strasse" would have been rejected as duplicates although the database accepts both.

*Alternatives:* `java.text.Collator` (no dependency). Rejected after the test: ß/ss disagreement above. Patching its rules (`&ss;ß`). Rejected: fixes one known pair, and the same tertiary/secondary difference exists for æ, œ and others. `toLowerCase(Locale.ROOT)`. Rejected: case folding is not UCA comparison ("STRAẞE" vs "straße", ligatures). ICU4J costs a ~15 MB jar; accepted, because a disagreement means wrong import results.

### D7: Normalization
Strip leading/trailing characters where `Character.isWhitespace` or `Character.isSpaceChar` is true (this covers U+00A0, which `String.strip()` leaves), then `Normalizer.normalize(NFC)`. Lengths are counted with `codePointCount`, matching MySQL `CHAR_LENGTH` on `utf8mb4`. A row is blank when every cell in it, in any column (unknown columns included), is blank after normalization and none is a formula. Only counting contract columns would silently drop an `AreaTypes` row with a note but no name, since `name` is that sheet's only column.
*Alternative:* `String.trim()`. Rejected: it only removes ASCII control and space, so copy-pasted names with a trailing NBSP become distinct rows under the NO PAD collation.

### D8: Displayed value via `DataFormatter(Locale.ROOT)`
`value` is the cell formatted with its own number format but a fixed locale, so it is deterministic on every server (`3.5`, not `3,5`). For formulas, the cached result is formatted and the formula text goes to `params.formula`. Numeric cells read into text fields (e.g. code `100`) use the same displayed string.
*Alternative:* the JVM default locale. Rejected: results would differ between developer machines and CI.

### D9: Cell typing rules
- Integer: `NUMERIC` cell (not date-formatted) whose value is integral and in `int` range, or `STRING` matching `-?\d+` in range. Date-formatted numbers are `INTEGER_INVALID`.
- Boolean: `BOOLEAN` cell, or text `true/false/ja/nein/wahr/falsch` ignoring case (`wahr`/`falsch` is how German Excel shows booleans, so users type it) (`Locale.ROOT`). Numbers are rejected: `1` could be a typo for any column.
- Schedule: text upper-cased with `Locale.ROOT` and matched against `catalog.CleaningSchedule` (public API type, not an entity; duplicating the enum would let the two drift).

### D10: Issue order and identity
Issues are sorted by sheet order (file-level first, then `AreaTypes`, `Categories`, `PerformanceTypes`), row (empty first), column index, then code. `params` is an immutable `Map<String, Object>` of strings, numbers and lists of strings only, so it serializes to JSON unchanged in the HTTP change.

### D11: Samples generated by a test-source class
`SampleWorkbookGenerator` (test sources, name does not match Surefire's patterns, so it never runs in `verify`) writes `samples/valid.xlsx`, `samples/invalid.xlsx` and `samples/large.xlsx` with POI; run with `./mvnw test -Dtest=SampleWorkbookGenerator -Dsurefire.failIfNoSpecifiedTests=false`. Files are committed at the repo root so they can be opened and uploaded in a demo; tests read them via `Path.of("..", "samples")` (Maven runs tests with `backend/` as working directory). The large file has 100 area types, 1,900 categories and 8,000 performance types with realistic generated German names. `LargeWorkbookTest` logs the validation time and asserts a generous bound (10 s) to catch regressions without flakiness.
*Alternative:* generate the files in each test run. Rejected: the user and the demo need real files to open in Excel, and reviewers can inspect what the tests read.

## Risks / Trade-offs

- [ICU4J uses a newer UCA version than MySQL's 0900 tables (UCA 9.0), so rare characters added since may compare differently] → `CollationComparisonTest` covers the German cases and typical expansions; add a pair there when a new case comes up.
- [A small .xlsx can hold very many rows (repetitive rows compress extremely well), and `XSSFWorkbook` loads every row into memory before the 10,000-row check] → mitigated by the upload size limit in the next change and POI's zip-bomb protection (inflate ratio, entry size); a streaming SAX prescan that aborts early is the next step if needed. For 10,000 rows the user model needs only tens of MB.
- [Strict OOXML (.xlsx saved as "Strict Open XML") is not supported by POI] → reported as `FILE_UNREADABLE`; acceptable, Excel's default is transitional.
- [Many issues for a badly broken file] → accepted here; the HTTP change can cap or page them.
- [`active` blank vs false] → blank stays `null` in the draft plus a `VALUE_RECOMMENDED` warning; the meaning of `null` is still an open question from the catalog change.

## Migration Plan

No schema or API change; adding the dependency and package is backward compatible.
