import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { CatalogSnapshot } from '../api/types.ts'
import { json, renderWithApp, stubFetch } from '../test/render.tsx'
import { CatalogView } from './CatalogView.tsx'

describe('import-ui: catalog overview', () => {
  it('Categories are grouped under their area type', async () => {
    const catalog: CatalogSnapshot = {
      areaTypes: [{ name: 'Büro' }, { name: 'Sanitär' }],
      categories: [
        { name: 'Fenster', code: 'FENSTER', sortOrder: 2, cleaningAreaType: 'Büro' },
        { name: 'Sanitärobjekte', code: null, sortOrder: null, cleaningAreaType: 'Sanitär' },
        { name: 'Boden', code: 'BODEN', sortOrder: 1, cleaningAreaType: 'Büro' },
      ],
      performanceTypes: [
        {
          name: 'Böden saugen',
          cleaningCategory: 'Boden',
          cleaningSchedule: 'DAILY',
          active: true,
          estimatedDurationMinutes: 15,
        },
      ],
    }
    stubFetch(() => json(catalog))
    renderWithApp(<CatalogView />)

    const office = await screen.findByTestId('area-type-Büro')
    const sanitary = screen.getByTestId('area-type-Sanitär')
    const chips = (row: HTMLElement) =>
      Array.from(row.querySelectorAll('.MuiChip-label')).map((chip) => chip.textContent)

    expect(chips(office)).toEqual(['Boden', 'Fenster'])
    expect(chips(sanitary)).toEqual(['Sanitärobjekte'])
    expect(within(office).getByText('1')).toBeInTheDocument()
  })
})
