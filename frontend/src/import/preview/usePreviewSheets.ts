import { useEffect, useState } from 'react'
import { ENTITY_TYPES } from '../../api/types.ts'
import type { CatalogSnapshot, EntityType, ImportPreview } from '../../api/types.ts'
import { useApi } from '../../app/ApiContext.tsx'
import { buildSheetDiff } from './sheetDiff.ts'
import { readFileSheet } from './sheetReader.ts'
import type { SheetRows } from './sheetReader.ts'

/** The workbook contract's sheet of each entity type. */
export const SHEET_NAMES: Record<EntityType, string> = {
  areaTypes: 'AreaTypes',
  categories: 'Categories',
  performanceTypes: 'PerformanceTypes',
}

export type PreviewSheetsState =
  | { state: 'loading' }
  | { state: 'unavailable' }
  | { state: 'ready'; sheets: Record<EntityType, SheetRows>; catalog: CatalogSnapshot }

/**
 * Reads the three sheets of the uploaded file (through the cell preview's per-file cache) and the
 * current catalog for the removed rows. Any failure makes the sheet view unavailable, and the
 * Preview step falls back to its lists.
 */
export function usePreviewSheets(file: File | null, preview: ImportPreview): PreviewSheetsState {
  const api = useApi()
  const [loaded, setLoaded] = useState<{ file: File; result: PreviewSheetsState } | null>(null)

  useEffect(() => {
    if (!file) return
    let current = true
    // The catalog is only asked for once the file proved readable.
    Promise.all(ENTITY_TYPES.map((type) => readFileSheet(file, SHEET_NAMES[type])))
      .then(async (rows) => {
        const sheets = Object.fromEntries(ENTITY_TYPES.map((type, i) => [type, rows[i]])) as Record<
          EntityType,
          SheetRows
        >
        // A sheet without a name column can't be matched to the preview; this throws.
        for (const type of ENTITY_TYPES) buildSheetDiff(sheets[type], preview[type], [])
        return { state: 'ready', sheets, catalog: await api.getCatalog() } as const
      })
      .then(
        (result) => current && setLoaded({ file, result }),
        () => current && setLoaded({ file, result: { state: 'unavailable' } }),
      )
    return () => {
      current = false
    }
  }, [api, file, preview])

  if (!file) return { state: 'unavailable' }
  return loaded?.file === file ? loaded.result : { state: 'loading' }
}
