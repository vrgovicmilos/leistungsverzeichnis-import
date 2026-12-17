import type { EntityPreview, FieldChange, UpdatedRecord } from '../../api/types.ts'
import { NameLookup } from './nameKey.ts'
import { cellText, SheetUnreadableError } from './sheetReader.ts'
import type { SheetRows } from './sheetReader.ts'
import type { SheetRowMark } from './sheetMarks.ts'
import type { SheetCell } from './SheetTable.tsx'

/** A table renders at most this many rows, like the list view's lists. */
export const SHEET_DIFF_LIMIT = 200

/** Contract column name → field name of the preview's changes and the catalog API. */
const COLUMN_FIELDS: Record<string, string> = {
  name: 'name',
  code: 'code',
  sort_order: 'sortOrder',
  cleaning_area_type: 'cleaningAreaType',
  cleaning_category: 'cleaningCategory',
  cleaning_schedule: 'cleaningSchedule',
  active: 'active',
  estimated_duration_minutes: 'estimatedDurationMinutes',
}

export type DiffKind = 'new' | 'changed' | 'unchanged' | 'removed'

export interface DiffRow {
  kind: DiffKind
  /** Excel row number in the file; null for a removed record. */
  rowNumber: number | null
  cells: SheetCell[]
}

export interface SheetDiff {
  width: number
  header: string[]
  /** New, changed and (if shown) unchanged file rows to render, in file order and capped. */
  rows: DiffRow[]
  /** File rows cut off by the cap. */
  more: number
  /** Removed records to render after the file rows, capped on their own so they always show. */
  removed: DiffRow[]
  /** Removed records cut off by their cap. */
  moreRemoved: number
  /** Unchanged file rows, shown or not. */
  unchanged: number
}

/** A catalog record as `GET /api/catalog` sends it. */
export type CatalogRecord = { name: string } & object

export function rowMark(kind: DiffKind): SheetRowMark | undefined {
  return kind === 'unchanged' ? undefined : kind
}

/** A catalog value written like the export writes it, so it reads like a cell of the file. */
export function catalogValueText(value: unknown): string {
  if (value === null || value === undefined) return ''
  if (typeof value === 'boolean') return value ? 'TRUE' : 'FALSE'
  return String(value)
}

function isBlank(row: SheetRows[number] | undefined): boolean {
  return !row || row.every((value) => cellText(value).trim() === '')
}

/**
 * The preview of one sheet as rows of the file: file rows by Excel row number (new, changed and,
 * if shown, unchanged), then the removed records; each part is capped at `limit` on its own. Rows are matched to the
 * preview's names like the backend matches records (see nameKey.ts).
 */
export function buildSheetDiff(
  rows: SheetRows,
  preview: EntityPreview,
  catalog: readonly CatalogRecord[],
  { showUnchanged = false, limit = SHEET_DIFF_LIMIT } = {},
): SheetDiff {
  const header = (rows[0] ?? []).map((value) => cellText(value))
  const fields = header.map((text) => COLUMN_FIELDS[text.trim().toLowerCase()] ?? null)
  const nameColumn = fields.indexOf('name')
  if (nameColumn < 0) throw new SheetUnreadableError('no name column')
  const width = rows.reduce((max, row) => Math.max(max, row.length), header.length)

  const created = new NameLookup(preview.created.map((name) => [name, true] as const))
  const updated = new NameLookup<UpdatedRecord>(preview.updated.map((r) => [r.name, r] as const))

  const ordered: DiffRow[] = []
  let unchanged = 0
  for (let index = 1; index < rows.length; index++) {
    const row = rows[index]
    if (isBlank(row)) continue
    const texts = Array.from({ length: width }, (_, col) => cellText(row[col] ?? null))
    const name = texts[nameColumn]
    const rowNumber = index + 1
    const update = updated.get(name)
    if (created.get(name)) {
      ordered.push({ kind: 'new', rowNumber, cells: texts.map((text) => ({ text })) })
    } else if (update) {
      ordered.push({
        kind: 'changed',
        rowNumber,
        cells: changedCells(texts, fields, update.changes),
      })
    } else {
      unchanged++
      if (showUnchanged) {
        ordered.push({ kind: 'unchanged', rowNumber, cells: texts.map((text) => ({ text })) })
      }
    }
  }

  // Removals are capped separately: the user has to confirm them, so a long list of new rows must
  // never push them out of view.
  const removed: DiffRow[] = []
  const records = new NameLookup(catalog.map((record) => [record.name, record] as const))
  for (const name of preview.removed.slice(0, limit)) {
    const record = records.get(name) as Record<string, unknown> | undefined
    const cells = fields.map((field, col): SheetCell => {
      if (col === nameColumn) return { text: name }
      return { text: record && field ? catalogValueText(record[field]) : '' }
    })
    removed.push({ kind: 'removed', rowNumber: null, cells })
  }

  return {
    width,
    header,
    rows: ordered.slice(0, limit),
    more: Math.max(0, ordered.length - limit),
    removed,
    moreRemoved: Math.max(0, preview.removed.length - limit),
    unchanged,
  }
}

function changedCells(
  texts: string[],
  fields: (string | null)[],
  changes: FieldChange[],
): SheetCell[] {
  const old = new Map(changes.map((change) => [change.field, change.from]))
  return texts.map((text, col) => {
    const field = fields[col]
    return field && old.has(field) ? { text, old: catalogValueText(old.get(field)) } : { text }
  })
}
