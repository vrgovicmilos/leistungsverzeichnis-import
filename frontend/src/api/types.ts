// Types of the backend API, written by hand to match the Java records. Code lists mirror the
// backend enums; a test compares them with IssueCode.java and ErrorCode.java.

export const CHECKS = [
  'FILE',
  'REQUIRED',
  'FORMAT',
  'DUPLICATES',
  'REFERENCES',
  'COMPLETENESS',
] as const
export type Check = (typeof CHECKS)[number]

export const SEVERITIES = ['ERROR', 'WARNING'] as const
export type Severity = (typeof SEVERITIES)[number]

export const ISSUE_CODES = [
  'FILE_NOT_XLSX',
  'FILE_UNREADABLE',
  'SHEET_MISSING',
  'COLUMN_MISSING',
  'COLUMN_DUPLICATE',
  'COLUMN_UNKNOWN',
  'FILE_NO_DATA',
  'FILE_TOO_MANY_ROWS',
  'VALUE_REQUIRED',
  'FORMULA_NOT_ALLOWED',
  'INTEGER_INVALID',
  'VALUE_NOT_POSITIVE',
  'SCHEDULE_INVALID',
  'BOOLEAN_INVALID',
  'VALUE_TOO_LONG',
  'NAME_DUPLICATE',
  'CODE_DUPLICATE',
  'AREA_TYPE_NOT_FOUND',
  'CATEGORY_NOT_FOUND',
  'VALUE_RECOMMENDED',
  'CATEGORY_WITHOUT_PERFORMANCE_TYPES',
  'AREA_TYPE_WITHOUT_CATEGORIES',
] as const
export type IssueCode = (typeof ISSUE_CODES)[number]

export const ERROR_CODES = [
  'TENANT_ID_INVALID',
  'REQUEST_INVALID',
  'FILE_REQUIRED',
  'FILE_TOO_LARGE',
  'IMPORT_NOT_FOUND',
  'IMPORT_ALREADY_COMMITTED',
  'IMPORT_INVALID',
  'IMPORT_STALE',
  'REMOVALS_NOT_CONFIRMED',
] as const
export type ErrorCode = (typeof ERROR_CODES)[number]

/** Codes the UI produces itself, without a server response. */
export const CLIENT_ERROR_CODES = [
  'CLIENT_FILE_NOT_XLSX',
  'CLIENT_FILE_TOO_LARGE',
  'CLIENT_MULTIPLE_FILES',
  'NETWORK_ERROR',
  'UNEXPECTED_RESPONSE',
] as const
export type ClientErrorCode = (typeof CLIENT_ERROR_CODES)[number]

export const SCHEDULES = ['DAILY', 'WEEKLY', 'BIWEEKLY', 'MONTHLY'] as const
export type CleaningSchedule = (typeof SCHEDULES)[number]

export type Params = Record<string, unknown>

export type ImportStatus = 'VALID' | 'INVALID' | 'COMMITTED'

export interface IssueColumn {
  name: string
  letter: string | null
}

export interface ValidationIssue {
  code: string
  severity: Severity
  check: Check
  sheet: string | null
  row: number | null
  column: IssueColumn | null
  value: string | null
  params: Params
}

export interface CheckCount {
  check: Check
  severity: Severity
  count: number
}

export interface IssueSummary {
  errors: number
  warnings: number
  byCheck: CheckCount[]
}

export interface IssuePage {
  items: ValidationIssue[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export interface FieldChange {
  field: string
  from: unknown
  to: unknown
}

export interface UpdatedRecord {
  name: string
  changes: FieldChange[]
}

export interface EntityPreview {
  created: string[]
  updated: UpdatedRecord[]
  unchanged: number
  removed: string[]
}

export const ENTITY_TYPES = ['areaTypes', 'categories', 'performanceTypes'] as const
export type EntityType = (typeof ENTITY_TYPES)[number]

export interface ImportPreview extends Record<EntityType, EntityPreview> {
  hasRemovals: boolean
}

export interface ImportJob {
  id: string
  status: ImportStatus
  fileName: string
  fileSha256: string
  createdAt: string
  committedAt: string | null
  counts: Record<EntityType, number> | null
  issueSummary: IssueSummary
  preview: ImportPreview | null
}

export interface IssueQuery {
  check?: Check
  severity?: Severity
  page: number
  size: number
}

export interface AreaTypeView {
  name: string
}

export interface CategoryView {
  name: string
  code: string | null
  sortOrder: number | null
  cleaningAreaType: string
}

export interface PerformanceTypeView {
  name: string
  cleaningCategory: string
  cleaningSchedule: CleaningSchedule | null
  active: boolean | null
  estimatedDurationMinutes: number | null
}

export interface CatalogSnapshot {
  areaTypes: AreaTypeView[]
  categories: CategoryView[]
  performanceTypes: PerformanceTypeView[]
}

export type TenantId = 1 | 2
export const TENANTS: readonly TenantId[] = [1, 2]
