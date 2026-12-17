import type { Api } from '../api/client.ts'
import type { ValidationIssue } from '../api/types.ts'
import type { I18n } from '../i18n/context.ts'
import { columnLabel } from './issueColumn.ts'

/** The API's largest page size, so a report needs as few requests as possible. */
const REPORT_PAGE_SIZE = 500

/** Every issue of a job, fetched page by page in validation order. */
export async function fetchAllIssues(
  api: Api,
  jobId: string,
  onProgress: (done: number, total: number) => void,
): Promise<ValidationIssue[]> {
  const issues: ValidationIssue[] = []
  let page = 0
  let totalPages = 1
  while (page < totalPages) {
    const result = await api.getIssues(jobId, { page, size: REPORT_PAGE_SIZE })
    issues.push(...result.items)
    totalPages = result.totalPages
    onProgress(issues.length, result.totalItems)
    page++
  }
  return issues
}

/** Builds the report workbook in the browser, with messages in the current language. */
export async function buildIssueReport(issues: ValidationIssue[], i18n: I18n): Promise<Blob> {
  // Loaded on demand: the library is only needed when someone downloads a report.
  const { default: writeXlsxFile } = await import('write-excel-file/browser')
  const { t, messages, issueMessage } = i18n
  const header = [
    t('colSeverity'),
    t('colCheck'),
    t('colSheet'),
    t('colRow'),
    t('colColumn'),
    t('colValue'),
    t('colMessage'),
  ].map((value) => ({ value, fontWeight: 'bold' as const }))
  const rows = issues.map((issue) => [
    { value: messages.severities[issue.severity] },
    { value: messages.checks[issue.check] },
    { value: issue.sheet ?? '' },
    issue.row === null ? null : { value: issue.row, type: Number },
    { value: columnLabel(issue) },
    { value: issue.value ?? '' },
    { value: issueMessage(issue) },
  ])
  return writeXlsxFile([header, ...rows], {
    sheet: t('reportSheet'),
    columns: [
      { width: 12 },
      { width: 18 },
      { width: 18 },
      { width: 8 },
      { width: 28 },
      { width: 24 },
      { width: 80 },
    ],
  }).toBlob()
}

/** The report's file name: the uploaded name without extension in the language's pattern. */
export function reportFileName(uploadedName: string, i18n: I18n): string {
  return i18n.t('reportFileName', { name: uploadedName.replace(/\.xlsx$/i, '') })
}
