import type {
  Check,
  CleaningSchedule,
  ClientErrorCode,
  EntityType,
  ErrorCode,
  IssueCode,
  Severity,
} from '../api/types.ts'
import type { UiKey } from './en.ts'

export const LANGUAGES = ['de', 'en'] as const
export type Language = (typeof LANGUAGES)[number]

/** Field names of the preview's changes, as the API sends them. */
export const FIELD_NAMES = [
  'name',
  'code',
  'sortOrder',
  'cleaningAreaType',
  'cleaningCategory',
  'cleaningSchedule',
  'active',
  'estimatedDurationMinutes',
] as const
export type FieldName = (typeof FIELD_NAMES)[number]

/**
 * All texts of one language. Every record is keyed by a closed union, so a missing or misspelled
 * key in either language is a compile error.
 */
export interface Messages {
  ui: Record<UiKey, string>
  issues: Record<IssueCode, string>
  errors: Record<ErrorCode | ClientErrorCode, string>
  checks: Record<Check, string>
  severities: Record<Severity, string>
  fields: Record<FieldName, string>
  schedules: Record<CleaningSchedule, string>
  entities: Record<EntityType, string>
}
