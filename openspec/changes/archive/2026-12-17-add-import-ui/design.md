# Design

## Context

`frontend/` is a Vite + React 19 + TypeScript 7 skeleton with one placeholder `App.tsx`, Prettier and oxlint, and a dev proxy from `/api` to `localhost:8080`. CI runs `npm ci`, `format:check` and `build`. The API it uses is fixed (see the `import-jobs`, `import-preview`, `import-commit`, `catalog` and `catalog-export` specs): 22 issue codes in `IssueCode.java`, 9 error codes in `ErrorCode.java`, every error an RFC 9457 problem with `code` and `params`. Motivation: see proposal.md.

## Goals / Non-Goals

**Goals:**
- A missing translation, a misspelled code or a wrong API field fails `npm run build`, not the demo.
- Every piece of behavior the 8 tests cover is reachable without a running backend (fetch is mocked).
- The validation summary is a pure component of the issue summary, so the later animation replaces only its rendering.

**Non-Goals:**
- Client-side caching of jobs or catalog, optimistic updates, retries.
- Resuming a job after a page reload (the job id is not put in the URL or storage; the backend could support it later).
- Responsive layout below tablet width; the users work at a desk.
- Accessibility beyond what MUI gives (labels, focus, keyboard) and colour plus text for every status.

## Decisions

### D1 MUI with a small custom theme
`createTheme` with `shape.borderRadius` 12, a light grey `background.default`, one primary accent (a neutral teal), soft custom shadows for cards and paper, and `fontFamily` set to the system font stack. Success / warning / error palette colours carry the green / orange / red of the summary.
- Alternative: hand-written CSS or Tailwind. Rejected: the flow needs a stepper, toasts, chips, collapsible tables, checkboxes and a data grid; building those accessibly takes longer than the whole time box.

### D2 MUI X DataGrid (community) in server mode, filtered by our own controls
`paginationMode="server"`, `rowCount` from `totalItems`, page sizes 25 / 50 / 100 (the API allows up to 500). The filter is the selected summary card (`check`) and is passed as a query parameter; the grid's own filter panel and column sorting are disabled, because the API sorts in validation order and filters only by `check`, `severity` and `sheet`. Row id is `page * size + index`, since issues have no id.
- Alternative: MUI `Table` with `TablePagination`. Rejected: the grid gives loading overlay, column resizing and keyboard navigation for free.
- Alternative: let the grid's filter model drive the request. Rejected: the community edition allows one filter item and arbitrary operators the API does not support.

### D3 Flow state in one `useReducer`; tenant and language in context
`importReducer` holds `{step, file, job, error, busy, confirmedRemovals}` with actions such as `fileAccepted`, `uploadSucceeded`, `uploadFailed`, `continueToPreview`, `commitStarted`, `commitSucceeded`, `commitFailed`, `reset`. The reducer is pure, so step rules ("an INVALID job cannot reach Preview") live in one place. Tenant and language are two `useState`s in `App`, handed down through two small contexts (`useTenant`, `useI18n`). The active area (Import / Catalog) is a `useState` with MUI `Tabs`.
- Alternative: Redux Toolkit or Zustand. Rejected: one flow and two global values; a store adds setup and indirection without solving a problem here. Out of scope by request.

### D4 Small typed fetch wrapper, handwritten types
`api/client.ts` exposes `createApi(tenant)` with `upload(file)`, `getJob(id)`, `getIssues(id, query)`, `commit(id, confirmRemovals)`, `getCatalog()` and `downloadExport()`. It adds `X-Tenant-Id`, parses JSON, and turns every non-2xx response into an `ApiError {status, code, params, detail, title}` read from the problem body; a failed `fetch` becomes `ApiError` with the client code `NETWORK_ERROR`, a non-problem body `UNEXPECTED_RESPONSE`. `api/types.ts` mirrors `ImportJobView`, `IssueSummary`, `IssuePage`, `ValidationIssue`, `ImportPreview` and `CatalogSnapshot`; `IssueCode`, `ErrorCode`, `Check`, `Severity` are string-literal unions from `as const` arrays.
- Alternative: generate a client from OpenAPI. Rejected: OpenAPI is not exposed (project rule), and six calls do not justify a generation step.

### D5 Own localization: one typed record per language
`i18n/en.ts` and `i18n/de.ts` each export a `Messages` object: `ui: Record<UiKey, string>`, `issues: Record<IssueCode, string>`, `errors: Record<ErrorCode | ClientErrorCode, string>`, `checks: Record<Check, string>`, `severities`, `fields` (preview field names), `schedules`. `UiKey` is a string-literal union, so a key missing from either language, or a key used in a component that does not exist, is a compile error. `format(template, params)` replaces `{name}` with the param, joins arrays with ", ", formats numbers with `Intl.NumberFormat` of the language, and leaves unknown placeholders as they are. `messageForError(error, lang)` falls back to `detail`, then `title`; `messageForIssue` falls back to the code. Language starts from `localStorage['lv.lang']`, else `navigator.language` starting with `de`, else English. Counts are shown as "label: n", which avoids plural forms.
- Alternative: i18next or react-intl. Rejected: we need no plurals, ICU syntax or lazy loading, and the typed-record check is simpler than typing an i18next resource tree; ~40 lines replace a dependency.

### D6 Guard against code drift between backend and frontend
The test "All known codes are translated" reads `IssueCode.java` and `ErrorCode.java` from the repository, extracts the enum constants with a regex, and compares them with the frontend's code arrays. A backend code added without a translation then fails `npm test` in CI.
- Alternative: an endpoint listing the codes. Rejected: a runtime API only to support a test; the repository is one checkout.

### D7 Report with `write-excel-file`
The report is built in the browser from all issues, fetched sequentially with `size=500` until `totalPages`, with one header row and one row per issue, the message localized at that moment. `write-excel-file` (MIT, write-only, maintained on npm, browser build depends only on `fflate`) is loaded with a dynamic `import()` so it costs nothing until a report is downloaded.
- Alternative: SheetJS (`xlsx`). Rejected: the npm registry only carries 0.18.5, which has known advisories; newer versions come only from the vendor's CDN, outside `npm audit` and the lockfile's registry.
- Alternative: ExcelJS (MIT). Rejected: ~22 MB unpacked, last release 2024, Node-oriented dependencies (streams, archiver, tmp) for a one-sheet write.
- Alternative: a backend report endpoint. Rejected: the backend produces no user-facing text, and the messages are the frontend's.

### D8 Hand-made drop zone
A `Paper` that handles `dragover` / `dragleave` / `drop`, plus a visible "Choose file" button for a hidden `<input type="file" accept=".xlsx">` (keyboard path). Both paths call one `checkFile(file): ClientErrorCode | null` (extension ignoring case, `size > 5_242_880`), which the tests use. Multiple dropped files show "only one file at a time".
- Alternative: react-dropzone (MIT). Rejected: it would bring a second validation model for one drop target; the hand-made version is ~40 lines and all checks stay in `checkFile`.

### D9 Downloads through `fetch` and an object URL
The export needs the `X-Tenant-Id` header, so a plain `<a href>` cannot be used. `downloadBlob(blob, fileName)` creates an object URL, clicks a temporary anchor and revokes the URL. The file name is parsed from `Content-Disposition` (`filename=`), with `leistungsverzeichnis.xlsx` as fallback. The report uses the same helper.
- Alternative: tenant as a query parameter. Rejected: the backend takes the tenant only from the header, by design.

### D10 "Validate again" re-uploads the `File` kept in the reducer
The accepted `File` object stays in state until the flow is reset. On `IMPORT_STALE` the commit step offers "Validate again", which dispatches the same upload with that file and lands on Validation with the new job. The user does not have to find the file again, and the new preview is computed on the current catalog.
- Alternative: re-read the old job. Rejected: its preview is stored and never recomputed, so it stays stale.

### D11 Removal confirmation
With `preview.hasRemovals` the Preview step shows a checkbox "I confirm that N records will be removed" (N = sum of the three `removed` lengths); Import is disabled until it is ticked, and the commit sends `confirmRemovals: hasRemovals && confirmed`. `REMOVALS_NOT_CONFIRMED` is still handled (localized message), in case the server counts differently. Every other commit code has a message and an action: `IMPORT_ALREADY_COMMITTED` → open Catalog; `IMPORT_INVALID`, `IMPORT_NOT_FOUND` → start over; `NETWORK_ERROR` → retry.

### D12 Preview lists collapsed and capped
Each entity type is a card with four count chips and `Accordion`s for created, updated and removed, all collapsed. Removed names use the error colour and a remove icon. An expanded list renders at most 200 entries plus "… and N more": a first import of `large.xlsx` would otherwise render 10,000 names at once. When nothing is created, updated or removed, Import is replaced by "Start a new import": committing would change nothing but the catalog version.

### D13 Catalog as a pure grouping plus a collapsible table
`groupCatalog(snapshot)` returns area types in catalog order, each with categories sorted by `sortOrder` (missing last) then name, each with its performance types; a row shows at most 5 category chips plus "+N more" (an area type of `large.xlsx` has 19); the test calls it through the rendered component. The view is an MUI `Table` with one expandable row per area type, category chips in the row and a nested table (name, schedule, active, duration) per category when expanded; `TablePagination` with 25 area types per page, client-side.
- Alternative: DataGrid with master-detail. Rejected: master-detail is a Pro feature.

### D14 Validation summary as a replaceable component
`ValidationSummary({byCheck, selectedCheck, onSelect})` derives six `{check, errors, warnings, status}` entries with a pure `summarize(byCheck)` and renders one `CheckCard({check, errors, warnings, status, selected, onClick})` per check: counts as small error / warning badges, zero counts hidden, "No issues" for a clean check; grid rows share one height (`gridAutoRows: 1fr`), so a wrapping title cannot make one card taller. A card has no state of its own and no data access; everything comes in as props, so the later animation can drive the same cards (for example revealing them one by one) without touching data or filtering.

### D15 Tests with Vitest, jsdom and React Testing Library
`vitest.config` reuses the Vite config with `environment: 'jsdom'` and a setup file for `@testing-library/jest-dom`. `fetch` is stubbed per test with `vi.stubGlobal`. Components are rendered inside the theme and the i18n context with English. The tests are named after the scenarios they verify. CI gets `npm test` after `npm run build`.
- Alternative: Playwright end-to-end tests. Rejected for this time box: they need the backend and MySQL in CI for the frontend job; the backend contract is already covered by its own integration tests.

## Risks / Trade-offs

- [MUI and DataGrid add a few hundred KB gzipped] → accepted for an internal back-office tool; the report library is loaded lazily. Measured: main chunk 1,095 kB (332 kB gzip), up from 219 kB (68 kB gzip) for the placeholder; report chunk 74 kB (21 kB gzip), loaded on first report download. After review, the issues grid is loaded with `React.lazy` (only files with issues need it): main chunk 613 kB (190 kB gzip), grid chunk 484 kB (143 kB gzip). The main chunk stays above Vite's 500 kB warning: what remains is React and MUI core, shared by every screen, so no single lazy import removes it.
- [DataGrid virtualization renders no rows in jsdom] → no test asserts grid rows; the grid's request is what matters and that is visible in the stubbed fetch.
- [TypeScript 7 (native compiler) with MUI's or MUI X's type definitions is new] → `skipLibCheck` is already on; if `tsc -b` still fails because of their types, pin the latest TypeScript 5.x / 6.x that works and record the reason here. At most 10 minutes are spent on type problems. Outcome: `tsc -b` passes with TypeScript 7.0 and MUI 9 / MUI X 9; no pin was needed.
- [The regex reading Java enums is coupled to the file layout] → it only needs `NAME(` at line start inside the enum; a change there fails loudly, not silently.
- [A large report means many sequential requests (10,000 issues = 20 requests of 500)] → a progress indicator on the button; parallel fetching is not worth it at this size.
- [Not every scenario gets an automated test in this change] → the remaining ones are walked through by hand against the running backend by the user (task 7.2) and listed there.

## Migration Plan

Frontend only, no data. Rollback is reverting the commit.

## Implementation notes

- MUI 9 removed system props on `Stack`, `Typography` and `Box` (`alignItems`, `fontWeight`, …); layout values go through `sx`.
- `@testing-library/dom` is a separate dev dependency: it is a peer dependency of `@testing-library/react`.
- The i18n context and `useI18n` live in `i18n/context.ts`, apart from the provider component, so the provider file exports only a component (fast refresh, oxlint `only-export-components`).
- A formula issue's value is the formula with `=` (`=10+5`), as Excel's formula bar shows it, not the cached result: the user must find and replace the formula, and the result alone does not reveal it. One line in `ImportValidator`, covered by `FieldRulesTest.formulaCellIsRejected`; the `import-validation` delta records it.
