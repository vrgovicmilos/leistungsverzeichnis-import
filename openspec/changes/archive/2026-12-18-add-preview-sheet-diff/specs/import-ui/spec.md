## MODIFIED Requirements

### Requirement: Preview of the changes
The Preview step SHALL show the changes as the file's sheets, or the list view when the sheet view is unavailable. Each sheet heading SHALL show that sheet's counts as chips, new (green), changed (blue) and removed (red), without zero counts; the unchanged count is in its toggle. There are no separate count cards.

#### Scenario: Preview of the changed sample
- **GIVEN** the job of `samples/valid-changed.xlsx` against the catalog of `samples/valid.xlsx`
- **WHEN** the Preview step is shown
- **THEN** the PerformanceTypes heading shows New 1, Changed 2 and Removed 1 with "Show 9 unchanged rows", and the row of "Böden saugen" shows estimated duration 15 struck through next to 20

## ADDED Requirements

### Requirement: List view when the sheet view is unavailable
When the uploaded file cannot be read in the browser or `GET /api/catalog` fails, the Preview step SHALL show the list view: a card per type with its counts; lists collapsed; an updated record lists each changed field as field: from → to, empty as a dash; removed records highlighted as removals; at most 200 names per list plus the number of further ones.

#### Scenario: Unreadable file falls back to the list view
- **GIVEN** a valid job whose uploaded file is not a readable workbook and whose preview has 1 removed performance type "Regale abstauben"
- **WHEN** the Preview step is shown
- **THEN** the counts are shown, no sheet table is shown, and the collapsed removed list of performance types names "Regale abstauben" when expanded

### Requirement: Sheet view of the preview
The sheet view SHALL show a legend (new, changed, removed), then a section per sheet headed by the sheet name, in German with the type's label in brackets ("AreaTypes (Raumarten)"). A section with changes has a table like the cell preview: column letters, row numbers, bold header, the file's columns in order. A row in `created` SHALL be shown in full on green with its Excel row number. All texts exist in German and English.

#### Scenario: New row shown green with its Excel row number
- **GIVEN** the uploaded file's `PerformanceTypes` sheet has "Regale und Ablagen abstauben" in row 9 and the preview lists it in `created`
- **WHEN** the Preview step is shown
- **THEN** the PerformanceTypes table has a green row numbered 9 holding all of that row's cells, and the legend names new, changed and removed

### Requirement: Rows matched by name and kept in file order
A file row SHALL be matched to the preview's names of its type by name, compared like the validation compares names (trimmed, ignoring case, not accents). File rows SHALL be listed by Excel row number whatever their kind, and removed rows after them.

#### Scenario: Rows keep file order with removed rows last
- **GIVEN** a `Categories` sheet whose row 2 is new, row 3 unchanged and row 4 changed, and one removed category
- **WHEN** the sheet view is built with unchanged rows shown
- **THEN** the rows are 2 (new), 3 (unchanged), 4 (changed) and "—" (removed), in this order

### Requirement: Changed cells are marked in place
A file row whose name is in the preview's `updated` list SHALL be shown once, in place, with its Excel row number. Only the cells of the changed fields SHALL be marked: the old value (from the preview's `from`) struck through in red, next to the new value as in the file in green; an empty old value shows only the new value, an empty new value only the struck-through old value. Other cells of that row SHALL be shown unmarked. A changed record SHALL never be shown as a removed row plus a new row.

#### Scenario: Changed cell shows old struck through and new value
- **GIVEN** the uploaded file's `PerformanceTypes` row 3 is "Böden saugen" with `estimated_duration_minutes` 20, its `AreaTypes` row 2 is "büro", and the preview lists "Böden saugen" in `updated` with `estimatedDurationMinutes` 15 → 20 and "Büro" in `updated` with `name` "Büro" → "büro"
- **WHEN** the Preview step is shown
- **THEN** row 3 appears once, its duration cell shows 15 struck through in red and 20 in green, its other cells are not marked; and AreaTypes row 2 appears once with "Büro" struck through and "büro" in green, and no AreaTypes row is shown as new or removed

### Requirement: Removed records at the end of their sheet
Each name in a type's `removed` list SHALL be shown after the file's rows of that sheet as a full row with its values from `GET /api/catalog`, struck through on a red background, with "—" as its row number. A removed name missing from the catalog response SHALL be shown with its name only.

#### Scenario: Removed row struck through at the end
- **GIVEN** the preview lists category "Verbrauchsmaterial auffüllen" in `removed` and the catalog has it with code `VERBRAUCH`, sort order 6 and area type "Sanitär"
- **WHEN** the Preview step is shown
- **THEN** the last row of the Categories table is numbered "—", struck through on red, and holds "Verbrauchsmaterial auffüllen", `VERBRAUCH`, 6 and "Sanitär" in their columns

### Requirement: Unchanged rows hidden and long sheets capped
File rows that are neither new nor changed SHALL be hidden by default, and a sheet without changes SHALL show only "No changes in this sheet" and its toggle, without a table; each sheet with such rows SHALL offer "Show N unchanged rows", which shows them in their file-order place, and then "Hide unchanged rows". A table SHALL render at most 200 rows and then a "… and N more" row; `samples/large.xlsx` as a first import SHALL show the Preview step without a noticeable delay.

#### Scenario: Unchanged rows hidden until toggled
- **GIVEN** the uploaded file's `AreaTypes` sheet has 5 rows and the preview counts all 5 as unchanged
- **WHEN** the Preview step is shown and the user clicks "Show 5 unchanged rows"
- **THEN** before the click the AreaTypes section shows "No changes in this sheet", no count chips and no table; after it, a table with rows 2 to 6 unmarked

#### Scenario: More than 200 changes are capped
- **GIVEN** a `PerformanceTypes` sheet with 250 rows that are all in `created`
- **WHEN** the sheet view is built
- **THEN** it holds the first 200 rows (Excel rows 2 to 201) and "… and 50 more"
