import { createContext, useContext } from 'react'
import type { Api } from '../api/client.ts'

/** The API client of the selected tenant; App replaces it when the tenant changes. */
export const ApiContext = createContext<Api | null>(null)

export function useApi(): Api {
  const api = useContext(ApiContext)
  if (!api) throw new Error('useApi must be used inside ApiContext')
  return api
}
