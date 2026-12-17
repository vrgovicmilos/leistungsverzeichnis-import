import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { I18nContext, initialLanguage, LANGUAGE_STORAGE_KEY } from './context.ts'
import type { I18n } from './context.ts'
import { format, MESSAGES, messageForError, messageForIssue } from './format.ts'
import type { Language } from './messages.ts'

export function I18nProvider({ children, lang: fixed }: { children: ReactNode; lang?: Language }) {
  const [lang, setLangState] = useState<Language>(() => fixed ?? initialLanguage())

  const setLang = useCallback((next: Language) => {
    localStorage.setItem(LANGUAGE_STORAGE_KEY, next)
    setLangState(next)
  }, [])

  useEffect(() => {
    document.documentElement.lang = lang
  }, [lang])

  const value = useMemo<I18n>(
    () => ({
      lang,
      setLang,
      messages: MESSAGES[lang],
      t: (key, params = {}) => format(MESSAGES[lang].ui[key], params, lang),
      errorMessage: (error) => messageForError(error, lang),
      issueMessage: (issue) => messageForIssue(issue, lang),
    }),
    [lang, setLang],
  )

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>
}
