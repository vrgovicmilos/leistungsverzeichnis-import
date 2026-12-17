import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeAll, describe, expect, it, vi } from 'vitest'
import type { ImportJob, ValidationIssue } from '../api/types.ts'
import { json, renderWithApp, stubFetch } from '../test/render.tsx'
import { buildXlsx } from '../test/xlsx.ts'
import { ValidationStep } from './ValidationStep.tsx'

function invalidJob(id: string): ImportJob {
  return {
    id,
    status: 'INVALID',
    fileName: 'invalid.xlsx',
    fileSha256: 'abc',
    createdAt: '2026-12-17T20:00:00Z',
    committedAt: null,
    counts: null,
    issueSummary: { errors: 3, warnings: 0, byCheck: [] },
    preview: null,
  }
}

function issue(partial: Partial<ValidationIssue>): ValidationIssue {
  return {
    code: 'INTEGER_INVALID',
    severity: 'ERROR',
    check: 'FORMAT',
    sheet: 'Categories',
    row: null,
    column: null,
    value: null,
    params: {},
    ...partial,
  }
}

/** Serves `pages` as the job's issue pages, whatever page size is asked for. */
function serveIssues(pages: ValidationIssue[][]) {
  return stubFetch((url) => {
    const page = Number(new URL(url, 'http://localhost').searchParams.get('page') ?? 0)
    const items = pages[page] ?? []
    return json({
      items,
      page,
      size: items.length,
      totalItems: pages.flat().length,
      totalPages: pages.length,
    })
  })
}

function renderStep(job: ImportJob, file: File | null) {
  renderWithApp(
    <ValidationStep
      job={job}
      file={file}
      onContinue={() => {}}
      upload={{ uploading: false, error: null }}
      onUpload={() => {}}
      onReject={() => {}}
    />,
  )
}

function previewCell(ref: string): HTMLElement | null {
  return document.querySelector(`[data-cell="${ref}"]`)
}

describe('import-ui: issue cell preview', () => {
  // The grid and the panel are lazy chunks; loading them once up front keeps the first test from
  // racing a cold import of the DataGrid (slow on CI runners) against findBy's timeout.
  beforeAll(async () => {
    await Promise.all([import('./IssuesGrid.tsx'), import('./preview/IssuePreviewPanel.tsx')])
  })

  it('Address is shown and copied', async () => {
    const user = userEvent.setup()
    serveIssues([
      [
        issue({
          sheet: 'PerformanceTypes',
          row: 4,
          column: { name: 'estimated_duration_minutes', letter: 'E' },
        }),
        issue({ code: 'COLUMN_MISSING', check: 'FILE', column: { name: 'code', letter: 'E' } }),
        issue({ code: 'SHEET_MISSING', check: 'FILE', params: { sheet: 'Categories' } }),
      ],
    ])
    renderStep(invalidJob('job-address'), null)

    expect(await screen.findByText('PerformanceTypes!E4')).toBeInTheDocument()
    expect(screen.getByText('Categories!E1')).toBeInTheDocument()
    // The sheet-only address of the third issue; sheet and row have no columns of their own.
    expect(screen.getByText('Categories')).toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: 'Sheet' })).not.toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: 'Row' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy PerformanceTypes!E4' }))
    expect(await navigator.clipboard.readText()).toBe('PerformanceTypes!E4')
    expect(await screen.findByText('Copied: PerformanceTypes!E4')).toBeInTheDocument()
    // Copying does not open the preview.
    expect(screen.queryByText('Find it in Excel')).not.toBeInTheDocument()
  })

  it('Preview outlines the faulty cell', async () => {
    const user = userEvent.setup()
    const file = buildXlsx({
      Categories: [
        ['name', 'code', 'sort_order', 'cleaning_area_type'],
        ['Boden', 'BODEN', 1, 'Büro'],
        ['Fenster', 'FENSTER', 2, 'Büro'],
        ['Glas', 'GLAS', '3.5', 'Büro'],
        ['Sanitär', 'SAN', 4, 'Sanitär'],
        ['Küche', null, 5, 'Küche'],
        ['Lager', 'LAGER', 6, 'Lager'],
        ['Archiv', 'ARCHIV', 7, 'Lager'],
      ],
    })
    const reads = vi.spyOn(file, 'arrayBuffer')
    serveIssues([
      [
        issue({ row: 4, column: { name: 'sort_order', letter: 'C' }, value: '3.5' }),
        issue({
          code: 'VALUE_REQUIRED',
          check: 'REQUIRED',
          row: 7,
          column: { name: 'code', letter: 'B' },
        }),
      ],
    ])
    renderStep(invalidJob('job-outline'), file)

    await user.click(await screen.findByText('Enter a whole number.'))
    await waitFor(() => expect(previewCell('C4')).not.toBeNull())

    const rowNumbers = screen.getAllByRole('rowheader').map((th) => th.textContent)
    // Header row 1 is pinned on top; rows 2-6 follow directly, so there is no gap marker.
    expect(rowNumbers).toEqual(['1', '2', '3', '4', '5', '6'])
    expect(previewCell('A1')).toHaveTextContent('name')
    expect(document.querySelector('[data-separator]')).toBeNull()
    const letters = screen.getAllByRole('columnheader').map((th) => th.textContent)
    expect(letters).toEqual(['', 'A', 'B', 'C', 'D'])
    expect(previewCell('C4')).toHaveTextContent('3.5')
    const outlined = document.querySelectorAll('[data-outlined]')
    expect(outlined).toHaveLength(1)
    expect(outlined[0]).toBe(previewCell('C4'))
    expect(screen.getAllByText('Enter a whole number.').length).toBeGreaterThan(1)

    await user.click(screen.getByRole('button', { name: 'Close' }))
    await waitFor(() => expect(previewCell('C4')).toBeNull())
    await user.click(screen.getByText('This field is required.'))
    await waitFor(() => expect(previewCell('B7')).not.toBeNull())
    // Rows 2-4 are skipped between the header and the window 5-8 (the sheet's last row).
    expect(screen.getAllByRole('rowheader').map((th) => th.textContent)).toEqual([
      '1',
      '5',
      '6',
      '7',
      '8',
    ])
    expect(document.querySelector('[data-separator]')).toHaveTextContent('…')
    expect(reads).toHaveBeenCalledTimes(1)
  })

  it('Formula cell shows the formula', async () => {
    const user = userEvent.setup()
    const file = buildXlsx({
      PerformanceTypes: [
        ['name', 'cleaning_category', 'cleaning_schedule', 'active', 'estimated_duration_minutes'],
        ['Abfall leeren', 'Boden', 'DAILY', 'ja', 10],
        ['Böden saugen', 'Boden', 'WEEKLY', 'ja', 20],
        ['Fenster putzen', 'Fenster', 'MONTHLY', 'ja', { formula: '10+5', cached: 15 }],
        ['Glas reinigen', 'Fenster', 'YEARLY', 'ja', 30],
        ['Spiegel reinigen', 'Sanitär', 'DAILY', 'nein', 5],
      ],
    })
    serveIssues([
      [
        issue({
          code: 'SCHEDULE_INVALID',
          sheet: 'PerformanceTypes',
          row: 5,
          column: { name: 'cleaning_schedule', letter: 'C' },
          value: 'YEARLY',
          params: { allowed: ['DAILY', 'WEEKLY', 'BIWEEKLY', 'MONTHLY'] },
        }),
      ],
      [
        issue({
          code: 'FORMULA_NOT_ALLOWED',
          sheet: 'PerformanceTypes',
          row: 4,
          column: { name: 'estimated_duration_minutes', letter: 'E' },
          value: '=10+5',
          params: { formula: '10+5' },
        }),
      ],
    ])
    renderStep(invalidJob('job-formula'), file)

    await user.click(await screen.findByText(/Unknown schedule/))
    await waitFor(() => expect(previewCell('E4')).not.toBeNull())

    expect(previewCell('E4')).toHaveTextContent('=10+5')
    const texts = Array.from(document.querySelectorAll('[data-cell]'), (td) => td.textContent)
    expect(texts).not.toContain('15')
  })

  it("File that can't be read shows the message", async () => {
    const user = userEvent.setup()
    const file = new File(['not a workbook'], 'invalid.xlsx')
    serveIssues([[issue({ row: 4, column: { name: 'sort_order', letter: 'C' }, value: '3.5' })]])
    renderStep(invalidJob('job-unreadable'), file)

    await user.click(await screen.findByText('Enter a whole number.'))

    expect(
      await screen.findByText(
        "The file can't be read here. Open it in Excel and go to Categories!C4.",
      ),
    ).toBeInTheDocument()
    expect(document.querySelector('[data-cell]')).toBeNull()
  })
})
