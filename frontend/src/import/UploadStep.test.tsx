import { fireEvent, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { renderWithApp, stubFetch } from '../test/render.tsx'
import { ImportFlow } from './ImportFlow.tsx'

function uploadRequests(fetchMock: ReturnType<typeof stubFetch>) {
  return fetchMock.mock.calls.filter(([url]) => String(url) === '/api/imports')
}

describe('import-ui: file is checked before upload', () => {
  it('File over 5 MB is rejected in the browser', async () => {
    const fetchMock = stubFetch(() => new Response(null, { status: 500 }))
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)

    const big = new File([new Uint8Array(5_242_881)], 'big.xlsx')
    fireEvent.drop(screen.getByTestId('drop-zone'), { dataTransfer: { files: [big] } })

    expect(await screen.findByRole('alert')).toHaveTextContent('The file is larger than 5 MB.')
    expect(uploadRequests(fetchMock)).toHaveLength(0)
  })

  it('Non-xlsx file is rejected in the browser', async () => {
    const fetchMock = stubFetch(() => new Response(null, { status: 500 }))
    // The input's accept attribute would filter the file before the app sees it; a user can
    // still pick "All files" in the dialog, so the app's own check is what is tested here.
    const user = userEvent.setup({ applyAccept: false })
    renderWithApp(<ImportFlow onOpenCatalog={() => {}} />)

    await user.upload(
      screen.getByLabelText('Choose file'),
      new File(['name;code'], 'catalog.csv', { type: 'text/csv' }),
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Only Excel files (.xlsx) are accepted.',
    )
    expect(uploadRequests(fetchMock)).toHaveLength(0)
  })
})
