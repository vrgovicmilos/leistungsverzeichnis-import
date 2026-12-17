# Proposal

## Why

The backend can validate, preview, commit and export a Leistungsverzeichnis, but the frontend is a placeholder. Facility managers need one screen that takes them from a file to a committed catalog, explains every problem in German or English, and makes removals impossible to miss.

## What Changes

- Replace the placeholder with a React app: app bar (title, demo tenant selector 1 / 2 sent as `X-Tenant-Id`, DE | EN toggle) and two areas, Import and Catalog.
- Import as a four-step stepper: Upload (drag-and-drop, browser-side `.xlsx` and 5 MB checks, template / catalog download) → Validation (one summary card per check, server-side paged and filtered issues grid, downloadable `.xlsx` report) → Preview (per entity type created / updated / unchanged / removed, removal confirmation) → Import (localized message for every commit error, "Validate again" on `IMPORT_STALE`).
- Catalog overview: one row per area type with its categories as chips; expanding a row shows each category's performance types.
- Localization of all UI text, issue codes and error codes in German and English with interpolated params; a missing translation is a compile error.
- Vitest + React Testing Library with 8 focused tests, run in CI as `npm test`.
- One backend fix: a formula issue's value is the formula (`=10+5`), not its cached result.

Out of scope, and why:
- Robot animation of the validation summary: a later change; the summary depends only on the issue summary, so it can be swapped.
- Routing and global state libraries: two areas and one flow fit in `useState` / `useReducer`.
- Authentication: a project non-goal; the tenant selector is a demo aid.
- Editing cells in the browser: the file stays the source of truth.
- Serving the built frontend from Spring Boot: the Vite dev server with its proxy stays.

## Capabilities

### New Capabilities
- `import-ui`: the browser flow from upload to commit, and the catalog overview.
- `ui-localization`: German and English texts for the UI and every issue and error code.

### Modified Capabilities
- `import-validation`: a formula cell's issue value is the formula, as the user typed it.

## Impact

- `frontend/`: new `src/` tree (api, i18n, import, catalog); dependencies MUI, MUI X DataGrid, `write-excel-file`; dev dependencies Vitest, jsdom, Testing Library; new `test` script.
- `.github/workflows/ci.yml`: one more step, `npm test`.
- Larger bundle from MUI and the DataGrid (accepted, see design).
