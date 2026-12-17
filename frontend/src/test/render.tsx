import { ThemeProvider } from '@mui/material/styles'
import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { vi } from 'vitest'
import { createApi } from '../api/client.ts'
import { ApiContext } from '../app/ApiContext.tsx'
import { I18nProvider } from '../i18n/I18nProvider.tsx'
import { theme } from '../theme.ts'

/** Renders inside theme, English texts and the API client of tenant 1. */
export function renderWithApp(ui: ReactElement) {
  return render(
    <ThemeProvider theme={theme}>
      <I18nProvider lang="en">
        <ApiContext.Provider value={createApi(1)}>{ui}</ApiContext.Provider>
      </I18nProvider>
    </ThemeProvider>,
  )
}

export type FetchHandler = (url: string, init: RequestInit) => Response | Promise<Response>

/** Replaces fetch for one test; the returned mock records every request. */
export function stubFetch(handler: FetchHandler) {
  const mock = vi.fn((input: RequestInfo | URL, init: RequestInit = {}) =>
    Promise.resolve(handler(String(input), init)),
  )
  vi.stubGlobal('fetch', mock)
  return mock
}

export function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}
