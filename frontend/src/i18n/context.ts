import { createContext, useContext } from 'react'
import type { Params } from '../api/types.ts'
import type { UiKey } from './en.ts'
import type { ErrorLike } from './format.ts'
import { LANGUAGES } from './messages.ts'
import type { Language, Messages } from './messages.ts'

export const LANGUAGE_STORAGE_KEY = 'lv.lang'

export interface I18n {
  lang: Language
  setLang(lang: Language): void
  messages: Messages
  t(key: UiKey, params?: Params): string
  errorMessage(error: ErrorLike): string
  issueMessage(issue: { code: string; params: Params }): string
}

export const I18nContext = createContext<I18n | null>(null)

/** The remembered choice, else German for a German browser, else English. */
export function initialLanguage(): Language {
  const stored = localStorage.getItem(LANGUAGE_STORAGE_KEY)
  if (stored && (LANGUAGES as readonly string[]).includes(stored)) return stored as Language
  return navigator.language.toLowerCase().startsWith('de') ? 'de' : 'en'
}

export function useI18n(): I18n {
  const i18n = useContext(I18nContext)
  if (!i18n) throw new Error('useI18n must be used inside I18nProvider')
  return i18n
}
