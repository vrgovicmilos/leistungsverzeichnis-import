import type { Params } from '../api/types.ts'
import { de } from './de.ts'
import { en } from './en.ts'
import type { Language, Messages } from './messages.ts'

export const MESSAGES: Record<Language, Messages> = { de, en }

const ISO_DATE_TIME = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/
const BYTES_PER_MB = 1024 * 1024

/**
 * Replaces each `{name}` with the param of that name. Lists are joined with ", ", numbers and
 * ISO date-times are formatted for the language, and a placeholder without a param stays visible.
 */
export function format(template: string, params: Params, lang: Language): string {
  return template.replace(/\{(\w+)\}/g, (placeholder, name: string) =>
    Object.hasOwn(params, name) ? render(params[name], lang) : placeholder,
  )
}

function render(value: unknown, lang: Language): string {
  if (Array.isArray(value)) return value.map((item) => render(item, lang)).join(', ')
  if (typeof value === 'number') return new Intl.NumberFormat(lang).format(value)
  if (value === null || value === undefined) return '—'
  if (typeof value === 'string' && ISO_DATE_TIME.test(value)) {
    const date = new Date(value)
    if (!Number.isNaN(date.getTime())) {
      return new Intl.DateTimeFormat(lang, { dateStyle: 'medium', timeStyle: 'short' }).format(date)
    }
  }
  return String(value)
}

/** Sizes travel as bytes; messages show megabytes. */
function withDerivedParams(params: Params): Params {
  if (typeof params.maxBytes === 'number') {
    return { ...params, maxMb: Math.round(params.maxBytes / BYTES_PER_MB) }
  }
  return params
}

export interface ErrorLike {
  code: string
  params?: Params
  detail?: string
  title?: string
}

/** A localized message for an API or client error; unknown codes show the backend's text. */
export function messageForError(error: ErrorLike, lang: Language): string {
  const errors: Record<string, string> = MESSAGES[lang].errors
  if (Object.hasOwn(errors, error.code)) {
    return format(errors[error.code], withDerivedParams(error.params ?? {}), lang)
  }
  return error.detail ?? error.title ?? error.code
}

/** A localized message for a validation issue; unknown codes show the code. */
export function messageForIssue(issue: { code: string; params: Params }, lang: Language): string {
  const issues: Record<string, string> = MESSAGES[lang].issues
  if (Object.hasOwn(issues, issue.code)) {
    return format(issues[issue.code], issue.params, lang)
  }
  return issue.code
}
