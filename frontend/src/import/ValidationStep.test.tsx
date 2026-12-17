import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { ImportJob } from '../api/types.ts'
import { renderWithApp, stubFetch, json } from '../test/render.tsx'
import { FlowStepper } from './FlowStepper.tsx'
import { ValidationStep } from './ValidationStep.tsx'

const EMPTY = { created: [], updated: [], unchanged: 0, removed: [] }

function job(partial: Partial<ImportJob>): ImportJob {
  return {
    id: 'job-1',
    status: 'VALID',
    fileName: 'valid.xlsx',
    fileSha256: 'abc',
    createdAt: '2026-12-17T20:00:00Z',
    committedAt: null,
    counts: null,
    issueSummary: { errors: 0, warnings: 0, byCheck: [] },
    preview: null,
    ...partial,
  }
}

describe('import-ui: invalid files stop at validation', () => {
  it('Invalid job cannot continue', () => {
    stubFetch(() => json({ items: [], page: 0, size: 0, totalItems: 0, totalPages: 0 }))
    renderWithApp(
      <ValidationStep
        job={job({ status: 'INVALID', issueSummary: { errors: 3, warnings: 0, byCheck: [] } })}
        file={null}
        onContinue={() => {}}
        upload={{ uploading: false, error: null }}
        onUpload={() => {}}
        onReject={() => {}}
      />,
    )
    const banner = screen.getByRole('alert')
    expect(within(banner).getByRole('button', { name: 'Upload fixed file' })).toBeVisible()
    expect(screen.queryByRole('button', { name: 'Continue to preview' })).toBeNull()
  })

  it('Valid job continues from the bottom of the step', () => {
    renderWithApp(
      <ValidationStep
        job={job({})}
        file={null}
        upload={{ uploading: false, error: null }}
        onContinue={() => {}}
        onUpload={() => {}}
        onReject={() => {}}
      />,
    )
    const banner = screen.getByRole('alert')
    expect(within(banner).queryByRole('button')).toBeNull()
    const buttons = screen.getAllByRole('button').map((button) => button.textContent)
    // Secondary text button first, the primary step navigation last (bottom right).
    expect(buttons.slice(-2)).toEqual(['Upload another file', 'Continue to preview'])
  })
})

describe('import-ui: stepper summaries', () => {
  it('Steps summarize the file, its issues and its changes, without zero parts', () => {
    renderWithApp(
      <FlowStepper
        activeStep={2}
        fileName="valid-changed.xlsx"
        job={job({
          issueSummary: { errors: 0, warnings: 4, byCheck: [] },
          preview: {
            hasRemovals: true,
            areaTypes: EMPTY,
            categories: { ...EMPTY, removed: ['Old', 'Older'] },
            performanceTypes: {
              created: ['New'],
              updated: [{ name: 'A', changes: [] }],
              unchanged: 9,
              removed: [],
            },
          },
        })}
      />,
    )
    expect(screen.getByText('valid-changed.xlsx')).toBeVisible()
    expect(screen.getByText('4 warnings')).toBeVisible()
    expect(screen.getByText('1 new · 1 changed · 2 removed')).toBeVisible()
  })
})
