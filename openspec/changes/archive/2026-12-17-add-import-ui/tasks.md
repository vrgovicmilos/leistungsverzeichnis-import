# Tasks

Every task ends with `npm run format && npm run format:check && npm run build && npm test` in `frontend/` passing. Tests are named after the scenario they verify.

## 1. Setup

- [x] 1.1 Add dependencies (`@mui/material`, `@emotion/react`, `@emotion/styled`, `@mui/icons-material`, `@mui/x-data-grid`, `write-excel-file`) and dev dependencies (`vitest`, `jsdom`, `@testing-library/react`, `@testing-library/user-event`, `@testing-library/jest-dom`); add the `test` script (`vitest run`), the Vitest config with jsdom and the setup file; verify `npm test` runs (no tests yet: `--passWithNoTests`) and `npm run build` passes
- [x] 1.2 Add `npm test` to `.github/workflows/ci.yml` after the frontend build; verify by the CI run of the change's commit

## 2. API layer and localization

- [x] 2.1 Write `api/types.ts` (code arrays `as const`, unions, job, summary, issue page, preview, catalog types) and `api/client.ts` (`createApi(tenant)`, `ApiError`, `NETWORK_ERROR`, `UNEXPECTED_RESPONSE`, `downloadBlob`, `Content-Disposition` parsing) per design D4 and D9; verified by `npm run build` and, through the UI, by the tests in 3.x and 5.x
- [x] 2.2 Write `i18n/` (`en.ts`, `de.ts`, `format`, `messageForIssue`, `messageForError`, `I18nProvider` with browser default and `localStorage`) with a message for every issue, error and client code per design D5; verify tests "All known codes are translated" (reads `IssueCode.java` and `ErrorCode.java`, design D6), "Params fill the placeholders" and "Unknown error code"

## 3. App shell and upload

- [x] 3.1 Write `theme.ts` and the app shell: app bar with title, tenant selector (1, 2) and DE | EN toggle, Import / Catalog tabs, the import stepper and `importReducer`; switching tenant resets the flow; verified manually by scenarios "Switching tenant restarts the flow" and "Chosen language is remembered" (7.2)
- [x] 3.2 Write the Upload step: drop zone and file button, `checkFile`, loader, upload error message, catalog/template download; verify tests "File over 5 MB is rejected in the browser" and "Non-xlsx file is rejected in the browser" (fetch stub records no call)

## 4. Validation

- [x] 4.1 Write `ValidationSummary` with `summarize(byCheck)` and one props-only `CheckCard` per check (six cards in check order, green / orange / red, select / deselect) per design D14, and the INVALID prompt / VALID continue button; verified manually by scenarios "Card colours follow the counts" and "Invalid job cannot continue" (7.2)
- [x] 4.2 Write the issues grid (server paging, `check` filter from the selected card, localized message column) per design D2; verified manually by scenario "Card filters the grid" (7.2, request visible in the dev tools)
- [x] 4.3 Write the report download (all pages with `size=500`, lazy `write-excel-file`, localized messages) per design D7; verified manually by scenario "Report holds every issue" with `samples/invalid.xlsx` (7.2)

## 5. Preview and commit

- [x] 5.1 Write the Preview step (per-type count chips, collapsed lists capped at 200, field: from → to, highlighted removals, removal checkbox) per design D11 and D12; verify test "Import stays disabled until removals are confirmed"
- [x] 5.2 Write the commit step (loader with note, success toast with Catalog link, localized message and action for every commit error, "Validate again" re-uploading the kept file) per design D10 and D11; verify test "Stale preview offers validating again" (fetch stub sees a second `POST /api/imports` with the same file)
- [x] 5.3 After the walkthrough: replace Import with "Start a new import" when the preview changes nothing; verify test "Preview without changes offers a new import"

## 6. Catalog

- [x] 6.1 Write `groupCatalog` and the Catalog view (row per area type, category chips, expandable performance types with schedule, active, duration, client-side pagination, empty state with template download) per design D13; verify test "Categories are grouped under their area type"; empty state verified manually (7.2)

## 7. Integration

- [x] 7.1 Run the full check (`npm run format:check && npm run build && npm test`) and record the bundle size printed by `vite build`
- [x] 7.2 Start backend and frontend and hand the user a short click-through checklist (the user does the walkthrough) against the running backend with `samples/valid.xlsx`, `samples/valid-changed.xlsx`, `samples/invalid.xlsx` and `samples/large.xlsx` in both languages and both tenants, covering every scenario without an automated test: "Switching tenant restarts the flow", "Chosen language is remembered", "Upload opens the Validation step", "Download uses the tenant and server file name", "Card colours follow the counts", "Card filters the grid", "Report holds every issue", "Invalid job cannot continue", "Preview of the changed sample", "Successful import", "Empty catalog offers the template"; including a stale preview with two tabs; update the README's frontend section (how to run, `npm test`)

## Workflow follow-up

- Archive the change after review, sync the two new specs, commit and push, and confirm CI is green.
