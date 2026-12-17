import { fireEvent, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeAll, describe, expect, it } from 'vitest'
import type { ImportJob } from '../api/types.ts'
import { json, renderWithApp, stubFetch } from '../test/render.tsx'
import { ImportFlow } from './ImportFlow.tsx'

function job(id: string, status: 'VALID' | 'INVALID', fileName: string): ImportJob {
  const errors = status === 'INVALID' ? 1 : 0
  return {
    id,
    status,
    fileName,
    fileSha256: id,
    createdAt: '2026-12-17T20:00:00Z',
    committedAt: null,
    counts: null,
    issueSummary: {
      errors,
      warnings: 0,
      byCheck: errors ? [{ check: 'FORMAT', severity: 'ERROR', count: 1 }] : [],
    },
    preview:
      status === 'VALID'
        ? {
            areaTypes: { created: ['Büro'], updated: [], unchanged: 0, removed: [] },
            categories: { created: [], updated: [], unchanged: 0, removed: [] },
            performanceTypes: { created: [], updated: [], unchanged: 0, removed: [] },
            hasRemovals: false,
          }
        : null,
  }
}

const ISSUE = {
  code: 'INTEGER_INVALID',
  severity: 'ERROR',
  check: 'FORMAT',
  sheet: 'Categories',
  row: 4,
  column: { name: 'sort_order', letter: 'C' },
  value: '1.5',
  params: {},
}

/** Answers uploads with the given jobs in turn and every issue request with one issue. */
function serve(...jobs: ImportJob[]) {
  const uploads: File[] = []
  const mock = stubFetch((_url, init) => {
    if (init.method === 'POST') {
      uploads.push((init.body as FormData).get('file') as File)
      return json(jobs[uploads.length - 1], 201)
    }
    return json({ items: [ISSUE], page: 0, size: 1, totalItems: 1, totalPages: 1 })
  })
  return { mock, uploads }
}

async function showInvalidResult(user: ReturnType<typeof userEvent.setup>) {
  await user.upload(screen.getByLabelText('Choose file'), new File(['x'], 'invalid.xlsx'))
  expect(await screen.findByText('Enter a whole number.')).toBeVisible()
}

describe('import-ui: upload again from the validation step', () => {
  beforeAll(async () => {
    await import('./IssuesGrid.tsx')
  })

  it('Cancelling the picker keeps the issues', async () => {
    const { uploads } = serve(job('job-1', 'INVALID', 'invalid.xlsx'))
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)
    await showInvalidResult(user)

    await user.click(screen.getByRole('button', { name: 'Upload fixed file' }))
    // A cancelled picker reports a change without files.
    fireEvent.change(screen.getByLabelText('Choose file'), { target: { files: [] } })

    expect(screen.getByText('Enter a whole number.')).toBeVisible()
    expect(screen.getByText('File: invalid.xlsx')).toBeVisible()
    expect(uploads).toHaveLength(1)
  })

  it('A rejected file keeps the old result and shows the error', async () => {
    const { uploads } = serve(job('job-1', 'INVALID', 'invalid.xlsx'))
    const user = userEvent.setup({ applyAccept: false })
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)
    await showInvalidResult(user)

    await user.upload(screen.getByLabelText('Choose file'), new File(['x'], 'notes.csv'))

    expect(screen.getByText('Only Excel files (.xlsx) are accepted.')).toBeVisible()
    expect(screen.getByText('Enter a whole number.')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Upload fixed file' })).toBeVisible()
    expect(uploads).toHaveLength(1)
  })

  it('A valid new file replaces the result', async () => {
    const { uploads } = serve(
      job('job-1', 'INVALID', 'invalid.xlsx'),
      job('job-2', 'VALID', 'valid.xlsx'),
    )
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)
    await showInvalidResult(user)

    await user.upload(screen.getByLabelText('Choose file'), new File(['y'], 'valid.xlsx'))

    expect(await screen.findByText('File: valid.xlsx')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Continue to preview' })).toBeVisible()
    await waitFor(() => expect(screen.queryByText('Enter a whole number.')).toBeNull())
    expect(screen.getByText('1 new')).toBeVisible()
    expect(uploads.map((file) => file.name)).toEqual(['invalid.xlsx', 'valid.xlsx'])
  })

  it('A dropped file is uploaded in place', async () => {
    const { uploads } = serve(
      job('job-1', 'INVALID', 'invalid.xlsx'),
      job('job-2', 'VALID', 'valid.xlsx'),
    )
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)
    await showInvalidResult(user)

    const zone = screen.getByTestId('validation-drop-zone')
    fireEvent.dragOver(zone)
    expect(screen.getByText('Drop the file to upload it')).toBeVisible()
    fireEvent.drop(zone, { dataTransfer: { files: [new File(['y'], 'valid.xlsx')] } })

    expect(await screen.findByText('File: valid.xlsx')).toBeVisible()
    expect(uploads).toHaveLength(2)
  })
})
