import { describe, expect, it } from 'vitest'
import type { EntityPreview } from '../../api/types.ts'
import { buildSheetDiff } from './sheetDiff.ts'
import type { SheetRows } from './sheetReader.ts'

const NOTHING: EntityPreview = { created: [], updated: [], unchanged: 0, removed: [] }

describe('import-ui: sheet view of the preview', () => {
  it('More than 200 changes are capped', () => {
    const names = Array.from({ length: 250 }, (_, i) => `Leistung ${i + 1}`)
    const rows: SheetRows = [['name', 'cleaning_category'], ...names.map((n) => [n, 'Boden'])]

    const diff = buildSheetDiff(rows, { ...NOTHING, created: names }, [])

    expect(diff.rows).toHaveLength(200)
    expect(diff.rows[0].rowNumber).toBe(2)
    expect(diff.rows[199].rowNumber).toBe(201)
    expect(diff.rows.every((row) => row.kind === 'new')).toBe(true)
    expect(diff.more).toBe(50)
  })

  it('Removed rows stay visible after more than 200 new rows', () => {
    const names = Array.from({ length: 250 }, (_, i) => `Leistung ${i + 1}`)
    const rows: SheetRows = [['name', 'cleaning_category'], ...names.map((n) => [n, 'Boden'])]
    const removed = ['Alt 1', 'Alt 2', 'Alt 3']

    const diff = buildSheetDiff(rows, { ...NOTHING, created: names, removed }, [])

    expect(diff.rows).toHaveLength(200)
    expect(diff.more).toBe(50)
    expect(diff.removed.map((row) => [row.rowNumber, row.kind, row.cells[0].text])).toEqual(
      removed.map((name) => [null, 'removed', name]),
    )
    expect(diff.moreRemoved).toBe(0)
  })

  it('More than 200 removed rows are capped on their own', () => {
    const removed = Array.from({ length: 250 }, (_, i) => `Alt ${i + 1}`)
    const rows: SheetRows = [['name', 'cleaning_category']]

    const diff = buildSheetDiff(rows, { ...NOTHING, removed }, [])

    expect(diff.rows).toHaveLength(0)
    expect(diff.removed).toHaveLength(200)
    expect(diff.removed[199].cells[0].text).toBe('Alt 200')
    expect(diff.moreRemoved).toBe(50)
  })

  it('Rows keep file order with removed rows last', () => {
    const rows: SheetRows = [
      ['name', 'code', 'sort_order', 'cleaning_area_type'],
      ['Fenster', 'FENSTER', 2, 'Büro'],
      ['Boden', 'BODEN', 1, 'Büro'],
      ['Sanitärobjekte', 'SANITAER', 3, 'Sanitär'],
    ]
    const preview: EntityPreview = {
      created: ['Fenster'],
      updated: [{ name: 'Sanitärobjekte', changes: [{ field: 'sortOrder', from: 5, to: 3 }] }],
      unchanged: 1,
      removed: ['Verbrauchsmaterial'],
    }
    const catalog = [
      { name: 'Verbrauchsmaterial', code: null, sortOrder: 6, cleaningAreaType: 'Sanitär' },
    ]

    const diff = buildSheetDiff(rows, preview, catalog, { showUnchanged: true })

    expect([...diff.rows, ...diff.removed].map((row) => [row.rowNumber, row.kind])).toEqual([
      [2, 'new'],
      [3, 'unchanged'],
      [4, 'changed'],
      [null, 'removed'],
    ])
    expect(diff.removed[0].cells.map((cell) => cell.text)).toEqual([
      'Verbrauchsmaterial',
      '',
      '6',
      'Sanitär',
    ])
  })
})
