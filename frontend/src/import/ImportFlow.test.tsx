import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import type { EntityPreview, ImportJob, ImportPreview } from '../api/types.ts'
import { json, renderWithApp, stubFetch } from '../test/render.tsx'
import { ImportFlow } from './ImportFlow.tsx'

const NOTHING: EntityPreview = { created: [], updated: [], unchanged: 0, removed: [] }

function validJob(id: string, preview: ImportPreview): ImportJob {
  return {
    id,
    status: 'VALID',
    fileName: 'valid-changed.xlsx',
    fileSha256: 'abc',
    createdAt: '2026-12-17T20:00:00Z',
    committedAt: null,
    counts: { areaTypes: 5, categories: 6, performanceTypes: 12 },
    issueSummary: { errors: 0, warnings: 0, byCheck: [] },
    preview,
  }
}

async function uploadAndContinue(user: ReturnType<typeof userEvent.setup>, file: File) {
  await user.upload(screen.getByLabelText('Choose file'), file)
  await user.click(await screen.findByRole('button', { name: 'Continue to preview' }))
}

describe('import-ui: preview and commit', () => {
  it('Import stays disabled until removals are confirmed', async () => {
    const preview: ImportPreview = {
      areaTypes: { ...NOTHING, unchanged: 5 },
      categories: { ...NOTHING, unchanged: 6, removed: ['Verbrauchsmaterial auffüllen'] },
      performanceTypes: {
        created: ['Regale und Ablagen abstauben'],
        updated: [],
        unchanged: 11,
        removed: ['Regale abstauben'],
      },
      hasRemovals: true,
    }
    stubFetch(() => json(validJob('job-1', preview), 201))
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)

    await uploadAndContinue(user, new File(['x'], 'valid-changed.xlsx'))

    const importButton = screen.getByRole('button', { name: 'Import' })
    expect(importButton).toBeDisabled()
    const confirm = screen.getByRole('checkbox', {
      name: 'I confirm that 2 records will be removed from the catalog.',
    })
    await user.click(confirm)
    expect(importButton).toBeEnabled()
  })

  it('Preview without changes offers a new import', async () => {
    const preview: ImportPreview = {
      areaTypes: { ...NOTHING, unchanged: 5 },
      categories: { ...NOTHING, unchanged: 7 },
      performanceTypes: { ...NOTHING, unchanged: 12 },
      hasRemovals: false,
    }
    stubFetch(() => json(validJob('job-1', preview), 201))
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)

    await uploadAndContinue(user, new File(['x'], 'valid.xlsx'))

    expect(screen.queryByRole('button', { name: 'Import' })).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Start a new import' }))
    expect(screen.getByRole('button', { name: 'Choose file' })).toBeVisible()
  })

  it('Unreadable file falls back to the list view', async () => {
    const preview: ImportPreview = {
      areaTypes: { ...NOTHING, unchanged: 5 },
      categories: { ...NOTHING, unchanged: 7 },
      performanceTypes: { ...NOTHING, unchanged: 11, removed: ['Regale abstauben'] },
      hasRemovals: true,
    }
    const fetchMock = stubFetch(() => json(validJob('job-1', preview), 201))
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)

    await uploadAndContinue(user, new File(['x'], 'valid-changed.xlsx'))

    await user.click(await screen.findByRole('button', { name: 'Removed (1)' }))
    expect(screen.getByText('Regale abstauben')).toBeVisible()
    expect(screen.getAllByText('Removed: 1')).toHaveLength(1)
    expect(document.querySelector('table')).toBeNull()
    // The catalog is not asked for when the file can't be read.
    expect(fetchMock.mock.calls.map(([url]) => String(url))).not.toContain('/api/catalog')
  })

  it('Stale preview offers validating again', async () => {
    const preview: ImportPreview = {
      areaTypes: { ...NOTHING, created: ['Büro'] },
      categories: NOTHING,
      performanceTypes: NOTHING,
      hasRemovals: false,
    }
    const uploads: File[] = []
    const fetchMock = stubFetch((url, init) => {
      if (url === '/api/imports') {
        uploads.push((init.body as FormData).get('file') as File)
        return json(validJob(`job-${uploads.length}`, preview), 201)
      }
      if (url === '/api/imports/job-1/commit') {
        return json(
          {
            type: 'about:blank',
            title: 'Catalog changed since the preview',
            status: 409,
            detail: 'Catalog version is 1, the preview was computed on version 0',
            code: 'IMPORT_STALE',
            params: { baseVersion: 0, currentVersion: 1 },
          },
          409,
        )
      }
      return new Response(null, { status: 404 })
    })
    const user = userEvent.setup()
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)
    const file = new File(['x'], 'valid.xlsx')

    await uploadAndContinue(user, file)
    await user.click(screen.getByRole('button', { name: 'Import' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'The catalog was changed after this file was checked.',
    )
    expect(JSON.parse(String(fetchMock.mock.calls[1][1]?.body))).toEqual({ confirmRemovals: false })

    await user.click(screen.getByRole('button', { name: 'Validate again' }))

    expect(await screen.findByRole('button', { name: 'Continue to preview' })).toBeVisible()
    expect(uploads).toHaveLength(2)
    expect(uploads[1].name).toBe(file.name)
    expect(uploads[1].size).toBe(file.size)
  })
})
