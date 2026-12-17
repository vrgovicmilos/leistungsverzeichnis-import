# import-validation Specification

## Purpose

Reads a tenant's Leistungsverzeichnis workbook (.xlsx) and checks it completely, producing every issue found with its location and a normalized import draft that later steps preview and commit.

## Requirements

### Requirement: Validation result
Validating a workbook SHALL never stop at the first problem: it SHALL return all issues found and, unless a FILE error made the content unreadable, a normalized draft of all three sheets. The result has errors when at least one issue has severity ERROR; warnings alone SHALL NOT make it fail.

#### Scenario: Valid sample workbook
- **WHEN** `samples/valid.xlsx` is validated
- **THEN** the result has no ERROR issues and the draft contains every non-blank row of the three sheets, with each category's area type and each performance type's category resolved, including a category whose area type is listed further down

### Requirement: Issue format
Each issue SHALL carry a code (UPPER_SNAKE_CASE), a severity (ERROR or WARNING), a check (FILE, REQUIRED, FORMAT, DUPLICATES, REFERENCES or COMPLETENESS), the sheet name, the row number as Excel shows it, the column (header name and column letter), the original cell content as displayed, and params. Fields that do not apply are empty. Issues contain no user-facing text and SHALL be ordered by sheet, row and column.

#### Scenario: Issue carries location and original value
- **GIVEN** a workbook whose `Categories` sheet has the header `cleaning_area_type, name, sort_order, code` and in Excel row 4 the sort order `3.5`
- **WHEN** it is validated
- **THEN** one issue is `INTEGER_INVALID`, severity ERROR, check FORMAT, sheet `Categories`, row 4, column `sort_order` / `C`, value `3.5`, and it comes after every issue of `AreaTypes` and before every issue of row 5

### Requirement: Workbook contract
A workbook SHALL contain the sheets `AreaTypes` (`name`), `Categories` (`name`, `code`, `sort_order`, `cleaning_area_type`) and `PerformanceTypes` (`name`, `cleaning_category`, `cleaning_schedule`, `active`, `estimated_duration_minutes`). Row 1 is the header and every listed column SHALL be present, also for optional fields. Sheet and column names SHALL be matched ignoring case and surrounding spaces, columns in any order; other sheets are ignored.

#### Scenario: Columns matched by header name in any order
- **GIVEN** a workbook whose `Categories` header reads `CLEANING_AREA_TYPE, Sort_Order, Name, code` and whose sheet is named `categories`
- **WHEN** it is validated
- **THEN** each value is read into the field its header names and there is no FILE issue

### Requirement: Values are normalized
Every cell value SHALL be trimmed of leading and trailing whitespace, including non-breaking spaces, and normalized to Unicode NFC before any rule runs. Rows whose cells are all blank after trimming, in any column including unknown ones, SHALL be skipped without an issue; row numbers of later rows stay as Excel shows them.

#### Scenario: Values are trimmed and normalized
- **GIVEN** an `AreaTypes` sheet with `" Büro\u00A0"` in row 2 (ü as `u` + combining diaeresis), a row 3 of only spaces, and `"Büro"` (precomposed ü) in row 4
- **WHEN** it is validated
- **THEN** the draft's first area type is `Büro` (precomposed, without spaces) from row 2, row 3 produces no issue and is not in the draft, and row 4 is reported as `NAME_DUPLICATE` with `params.firstRow` 2

### Requirement: Only .xlsx files are read
A file that is not an OOXML spreadsheet workbook (.xlsx) SHALL produce the ERROR `FILE_NOT_XLSX` (this includes .xls, .xlsm, .csv, other OOXML documents and random bytes). A file that looks like .xlsx but cannot be read, is damaged, or trips the zip-bomb protection SHALL produce the ERROR `FILE_UNREADABLE`. In both cases no other issue and no draft are returned.

#### Scenario: File that is not an xlsx workbook is rejected
- **WHEN** each of a plain text file, a legacy .xls file, a macro-enabled .xlsm file, a .docx file and a truncated .xlsx file is validated
- **THEN** each result has exactly one issue with check FILE and no draft: `FILE_NOT_XLSX` for the first four, `FILE_UNREADABLE` for the truncated file

### Requirement: Workbook structure is checked
The reader SHALL report, with check FILE: `SHEET_MISSING` (ERROR, params `sheet`), `COLUMN_MISSING` (ERROR, a contract column is absent), `COLUMN_DUPLICATE` (ERROR, a header appearing twice), `COLUMN_UNKNOWN` (WARNING, the column is ignored), and `FILE_NO_DATA` (ERROR, no data row in any sheet). Any FILE error stops validation before row rules and no draft is returned.

#### Scenario: Structure problems are reported
- **WHEN** a workbook is validated that, in turn, lacks the `Categories` sheet; lacks the `name` column in `PerformanceTypes`; has `name` twice in `AreaTypes`; has an extra column `notes`; has only header rows
- **THEN** the issue is in turn `SHEET_MISSING` with `params.sheet` `Categories`; `COLUMN_MISSING` with column `name`; `COLUMN_DUPLICATE` with the second column's letter; `COLUMN_UNKNOWN` with severity WARNING and a draft still returned; `FILE_NO_DATA`

### Requirement: Row limit
A workbook SHALL contain at most 10,000 data rows across all three sheets (header and blank rows not counted). More rows SHALL produce the single ERROR `FILE_TOO_MANY_ROWS` with `params.maxRows` 10000 and no draft.

#### Scenario: Too many rows
- **WHEN** a workbook with 10,001 data rows is validated
- **THEN** the result has exactly one issue, `FILE_TOO_MANY_ROWS` with `params.maxRows` 10000, and no draft

#### Scenario: Large file at the limit
- **WHEN** `samples/large.xlsx` with exactly 10,000 data rows is validated
- **THEN** the result has no ERROR issues and the draft contains 10,000 rows

### Requirement: Required fields
A blank `name` in any sheet, a blank `cleaning_area_type` in `Categories` and a blank `cleaning_category` in `PerformanceTypes` SHALL each produce the ERROR `VALUE_REQUIRED` with check REQUIRED.

#### Scenario: Required field missing
- **WHEN** a workbook with one blank required field per case (`AreaTypes.name`, `Categories.name`, `Categories.cleaning_area_type`, `PerformanceTypes.name`, `PerformanceTypes.cleaning_category`) is validated, where the row has a value in another column (for `AreaTypes`, an extra column `notes`)
- **THEN** each case produces `VALUE_REQUIRED` at that row and column

### Requirement: Formulas are rejected
Every cell SHALL hold a plain value. A formula cell SHALL produce the ERROR `FORMULA_NOT_ALLOWED` with check FORMAT, value the formula as Excel's formula bar shows it (`=` followed by the formula text) and `params.formula` the formula text; the field is treated as invalid.

#### Scenario: Formula cell is rejected
- **GIVEN** a `Categories` row whose `sort_order` is the formula `=1+2`
- **WHEN** it is validated
- **THEN** the issue is `FORMULA_NOT_ALLOWED` with value `=1+2` and `params.formula` `1+2`

### Requirement: Field formats
With check FORMAT and severity ERROR: `sort_order` and `estimated_duration_minutes` SHALL be whole numbers within the 32-bit integer range, given as an Excel number without fraction or as text of digits, else `INTEGER_INVALID`; a duration ≤ 0 gives `VALUE_NOT_POSITIVE`; `cleaning_schedule` SHALL be DAILY, WEEKLY, BIWEEKLY or MONTHLY ignoring case, else `SCHEDULE_INVALID`; `active` SHALL be an Excel boolean or true/false/ja/nein/wahr/falsch ignoring case, else `BOOLEAN_INVALID`.

#### Scenario: Invalid field values are reported
- **WHEN** a workbook is validated with, in turn: `sort_order` `3.5`; `sort_order` `abc`; `sort_order` `3000000000`; `estimated_duration_minutes` `0`; `estimated_duration_minutes` `-5`; `cleaning_schedule` `YEARLY`; `active` `vielleicht`; `active` the number `1`
- **THEN** the codes are in turn `INTEGER_INVALID`, `INTEGER_INVALID`, `INTEGER_INVALID`, `VALUE_NOT_POSITIVE`, `VALUE_NOT_POSITIVE`, `SCHEDULE_INVALID`, `BOOLEAN_INVALID`, `BOOLEAN_INVALID`

#### Scenario: Valid field values are accepted
- **WHEN** a workbook is validated with, in turn: `sort_order` the number `3.0`; `sort_order` the text `"12"`; `sort_order` `-1`; `cleaning_schedule` `weekly`; `active` the Excel boolean TRUE; `active` `Nein`; `active` `FALSE`; `active` `WAHR`; `active` `falsch`
- **THEN** there is no FORMAT issue and the draft holds in turn 3, 12, -1, WEEKLY, true, false, false, true, false

### Requirement: Maximum lengths
`name` SHALL be at most 255 and `code` at most 50 characters, counted as Unicode characters (code points) after normalization, else the ERROR `VALUE_TOO_LONG` with check FORMAT and params `maxLength` and `length`.

#### Scenario: Too long values are rejected
- **WHEN** a workbook is validated with, in turn, a 256-character name, a 51-character code, and a name of 255 emoji characters (510 UTF-16 units)
- **THEN** the first two produce `VALUE_TOO_LONG` with `params.maxLength` 255 and 50, and the third produces no issue

### Requirement: Duplicates
Within one sheet, names SHALL be unique, and category codes SHALL be unique; blank codes do not count. They are compared like the database collation: ignoring case, not ignoring accents. Every later occurrence SHALL produce the ERROR `NAME_DUPLICATE` or `CODE_DUPLICATE` with check DUPLICATES and `params.firstRow` the Excel row of the first occurrence.

#### Scenario: Duplicate names are reported with the first row
- **WHEN** for each sheet a workbook is validated with `Büro` in row 2 and `büro` in row 5 of that sheet's `name` column
- **THEN** row 5 produces `NAME_DUPLICATE` with `params.firstRow` 2 and row 2 produces no issue

#### Scenario: Duplicate category code is reported
- **WHEN** categories in rows 2, 3 and 4 have the codes `BODEN`, `boden` and blank, and row 5 is also blank
- **THEN** only row 3 produces `CODE_DUPLICATE` with `params.firstRow` 2

#### Scenario: Names differing only by accent are not duplicates
- **WHEN** an `AreaTypes` sheet with `Büro` and `Buro` is validated
- **THEN** there is no DUPLICATES issue

### Requirement: Name comparison matches the database
The comparison used for duplicates and references SHALL treat two values as equal exactly when MySQL's `utf8mb4_0900_as_ci` collation does, for trimmed, NFC-normalized values.

#### Scenario: Comparison key agrees with the database collation
- **WHEN** the pairs `Büro`/`büro`, `Büro`/`Buro`, `Straße`/`STRASSE`, `Straße`/`Strasse`, `STRAẞE`/`straße`, `Ærger`/`Aerger`, `ﬁnal`/`final`, `Boden-Reinigung`/`BodenReinigung` and `Büro 1`/`Büro1` are compared by the import and by MySQL 8.4 with `utf8mb4_0900_as_ci`
- **THEN** both give the same result for every pair

### Requirement: References
A category's `cleaning_area_type` SHALL name an area type in the same file, and a performance type's `cleaning_category` SHALL name a category in the same file, compared like names. References SHALL be resolved only after all sheets are read, so row and sheet order never matter. An unknown reference produces the ERROR `AREA_TYPE_NOT_FOUND` or `CATEGORY_NOT_FOUND` with check REFERENCES.

#### Scenario: Unknown references are reported
- **WHEN** a category references `Lager` and a performance type references `Fenster reinigen`, and neither exists in the file
- **THEN** the category row produces `AREA_TYPE_NOT_FOUND` and the performance type row `CATEGORY_NOT_FOUND`, both on the reference column with the referenced value

#### Scenario: References to later rows and other spellings resolve
- **GIVEN** a category in row 2 that references area type `büro`, which is defined as `Büro` in row 9 of `AreaTypes`, and a performance type that references a category defined further down in `Categories`
- **WHEN** it is validated
- **THEN** there is no REFERENCES issue and the draft holds the reference as `Büro`, spelled like the referenced row

### Requirement: Completeness warnings
With check COMPLETENESS and severity WARNING: a performance type without `cleaning_schedule`, `active` or `estimated_duration_minutes` SHALL produce `VALUE_RECOMMENDED` for each blank one; a category no performance type references SHALL produce `CATEGORY_WITHOUT_PERFORMANCE_TYPES`; an area type no category references SHALL produce `AREA_TYPE_WITHOUT_CATEGORIES`. A field with a FORMAT error gets no completeness warning.

#### Scenario: Incomplete performance type warns
- **WHEN** a performance type with blank schedule, blank active and duration `abc` is validated
- **THEN** it produces `VALUE_RECOMMENDED` for `cleaning_schedule` and `active`, `INTEGER_INVALID` for the duration, and the result has errors only because of the duration

#### Scenario: Unused area types and categories warn
- **WHEN** a workbook has area type `Lager` that no category references and category `Glas` that no performance type references, and is otherwise valid
- **THEN** it produces `AREA_TYPE_WITHOUT_CATEGORIES` for `Lager` and `CATEGORY_WITHOUT_PERFORMANCE_TYPES` for `Glas`, and the result has no errors

### Requirement: Invalid sample covers every check
The committed sample `samples/invalid.xlsx` SHALL contain at least one issue of each check that can be reported together with a draft (REQUIRED, FORMAT, DUPLICATES, REFERENCES, COMPLETENESS) and a FILE warning, so it can be used in a demo.

#### Scenario: Invalid sample has an issue for every check
- **WHEN** `samples/invalid.xlsx` is validated
- **THEN** the issues include at least one of each check FILE (`COLUMN_UNKNOWN`), REQUIRED, FORMAT, DUPLICATES, REFERENCES and COMPLETENESS
