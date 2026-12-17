import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import type { CatalogSnapshot, EntityPreview, ImportPreview } from '../api/types.ts'
import { json, renderWithApp, stubFetch } from '../test/render.tsx'
import { buildXlsx } from '../test/xlsx.ts'
import type { FixtureCell } from '../test/xlsx.ts'
import { PreviewStep } from './PreviewStep.tsx'

const NOTHING: EntityPreview = { created: [], updated: [], unchanged: 0, removed: [] }
const EMPTY_CATALOG: CatalogSnapshot = { areaTypes: [], categories: [], performanceTypes: [] }

const AREA_HEADER = ['name']
const CATEGORY_HEADER = ['name', 'code', 'sort_order', 'cleaning_area_type']
const PERFORMANCE_HEADER = [
  'name',
  'cleaning_category',
  'cleaning_schedule',
  'active',
  'estimated_duration_minutes',
]

function workbook(sheets: {
  areaTypes?: FixtureCell[][]
  categories?: FixtureCell[][]
  performanceTypes?: FixtureCell[][]
}): File {
  return buildXlsx({
    AreaTypes: [AREA_HEADER, ...(sheets.areaTypes ?? [])],
    Categories: [CATEGORY_HEADER, ...(sheets.categories ?? [])],
    PerformanceTypes: [PERFORMANCE_HEADER, ...(sheets.performanceTypes ?? [])],
  })
}

function renderPreview(file: File, preview: ImportPreview, catalog = EMPTY_CATALOG) {
  stubFetch(() => json(catalog))
  renderWithApp(
    <PreviewStep
      preview={preview}
      file={file}
      confirmed={false}
      onConfirm={() => {}}
      onBack={() => {}}
      onImport={() => {}}
      onStartOver={() => {}}
    />,
  )
}

async function sheet(name: string) {
  return screen.findByRole('region', { name })
}

function row(section: HTMLElement, label: string) {
  return section.querySelector<HTMLElement>(`tr[data-row="${label}"]`)
}

function dataRows(section: HTMLElement) {
  return Array.from(
    section.querySelectorAll<HTMLElement>('tbody tr[data-row]:not([data-row="header"])'),
  )
}

describe('import-ui: sheet view of the preview', () => {
  it('New row shown green with its Excel row number', async () => {
    const performanceTypes: FixtureCell[][] = [
      ['Abfall leeren', 'Boden', 'DAILY', 'TRUE', 5],
      ['Böden saugen', 'Boden', 'WEEKLY', 'TRUE', 15],
      ['Fenster putzen', 'Fenster', 'MONTHLY', 'TRUE', 30],
      ['Türen wischen', 'Boden', 'WEEKLY', 'TRUE', 10],
      ['Spiegel putzen', 'Sanitär', 'DAILY', 'TRUE', 5],
      ['Waschbecken reinigen', 'Sanitär', 'DAILY', 'TRUE', 10],
      ['WC reinigen', 'Sanitär', 'DAILY', 'TRUE', 15],
      ['Regale und Ablagen abstauben', 'Boden', 'WEEKLY', 'FALSE', 20],
    ]
    renderPreview(workbook({ performanceTypes }), {
      areaTypes: NOTHING,
      categories: NOTHING,
      performanceTypes: { ...NOTHING, created: ['Regale und Ablagen abstauben'], unchanged: 7 },
      hasRemovals: false,
    })

    const section = await sheet('PerformanceTypes')
    const added = row(section, '9')
    expect(added).toHaveAttribute('data-mark', 'new')
    expect(Array.from(added!.querySelectorAll('td'), (td) => td.textContent)).toEqual([
      'Regale und Ablagen abstauben',
      'Boden',
      'WEEKLY',
      'FALSE',
      '20',
    ])
    expect(dataRows(section)).toHaveLength(1)
    const legend = document.querySelector('[data-legend]')
    expect(legend).toHaveTextContent('New row')
    expect(legend).toHaveTextContent('Changed value')
    expect(legend).toHaveTextContent('Removed row')
  })

  it('Changed cell shows old struck through and new value', async () => {
    renderPreview(
      workbook({
        areaTypes: [['büro']],
        performanceTypes: [
          ['Abfall leeren', 'Boden', 'DAILY', 'TRUE', 5],
          ['Böden saugen', 'Boden', 'WEEKLY', 'TRUE', 20],
        ],
      }),
      {
        areaTypes: {
          ...NOTHING,
          updated: [{ name: 'büro', changes: [{ field: 'name', from: 'Büro', to: 'büro' }] }],
        },
        categories: NOTHING,
        performanceTypes: {
          ...NOTHING,
          updated: [
            {
              name: 'Böden saugen',
              changes: [{ field: 'estimatedDurationMinutes', from: 15, to: 20 }],
            },
          ],
          unchanged: 1,
        },
        hasRemovals: false,
      },
    )

    const performance = await sheet('PerformanceTypes')
    expect(dataRows(performance).map((r) => r.dataset.row)).toEqual(['3'])
    const duration = performance.querySelector('[data-cell="E3"]')!
    expect(duration.querySelector('del')).toHaveTextContent('15')
    expect(duration.querySelector('ins')).toHaveTextContent('20')
    expect(performance.querySelectorAll('[data-changed]')).toHaveLength(1)

    const areas = await sheet('AreaTypes')
    expect(dataRows(areas).map((r) => [r.dataset.row, r.dataset.mark])).toEqual([['2', 'changed']])
    const name = areas.querySelector('[data-cell="A2"]')!
    expect(name.querySelector('del')).toHaveTextContent('Büro')
    expect(name.querySelector('ins')).toHaveTextContent('büro')
  })

  it('Removed row struck through at the end', async () => {
    renderPreview(
      workbook({
        categories: [
          ['Boden', 'BODEN', 1, 'Büro'],
          ['Fenster', null, 2, 'Büro'],
        ],
      }),
      {
        areaTypes: NOTHING,
        categories: {
          ...NOTHING,
          created: ['Fenster'],
          unchanged: 1,
          removed: ['Verbrauchsmaterial auffüllen'],
        },
        performanceTypes: NOTHING,
        hasRemovals: true,
      },
      {
        ...EMPTY_CATALOG,
        categories: [
          { name: 'Boden', code: 'BODEN', sortOrder: 1, cleaningAreaType: 'Büro' },
          {
            name: 'Verbrauchsmaterial auffüllen',
            code: 'VERBRAUCH',
            sortOrder: 6,
            cleaningAreaType: 'Sanitär',
          },
        ],
      },
    )

    const section = await sheet('Categories')
    expect(within(section).getByRole('heading')).toHaveTextContent(/^Categories$/)
    expect(Array.from(section.querySelectorAll('[data-count]'), (c) => c.textContent)).toEqual([
      'New: 1',
      'Removed: 1',
    ])
    const rows = dataRows(section)
    const last = rows[rows.length - 1]
    expect(last.dataset.row).toBe('—')
    expect(last).toHaveAttribute('data-mark', 'removed')
    expect(getComputedStyle(last.querySelector('td')!).textDecoration).toContain('line-through')
    expect(Array.from(last.querySelectorAll('td'), (td) => td.textContent)).toEqual([
      'Verbrauchsmaterial auffüllen',
      'VERBRAUCH',
      '6',
      'Sanitär',
    ])
  })

  it('Unchanged rows hidden until toggled', async () => {
    const areaTypes = ['Büro', 'Sanitär', 'Küche', 'Treppenhaus', 'Lager'].map((n) => [n])
    renderPreview(workbook({ areaTypes }), {
      areaTypes: { ...NOTHING, unchanged: 5 },
      categories: NOTHING,
      performanceTypes: NOTHING,
      hasRemovals: false,
    })
    const user = userEvent.setup()

    const section = await sheet('AreaTypes')
    expect(section).toHaveTextContent('No changes in this sheet.')
    expect(section.querySelector('table')).toBeNull()
    expect(section.querySelectorAll('[data-count]')).toHaveLength(0)

    await user.click(within(section).getByRole('button', { name: 'Show 5 unchanged rows' }))

    expect(dataRows(section).map((r) => r.dataset.row)).toEqual(['2', '3', '4', '5', '6'])
    expect(section.querySelectorAll('[data-mark]')).toHaveLength(0)
    expect(within(section).getByRole('button', { name: 'Hide unchanged rows' })).toBeVisible()
  })
})
