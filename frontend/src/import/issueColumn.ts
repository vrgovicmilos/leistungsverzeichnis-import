import type { ValidationIssue } from '../api/types.ts'

/** The issue's column as the user sees it in Excel: header name and letter. */
export function columnLabel(issue: ValidationIssue): string {
  if (!issue.column) return ''
  return issue.column.letter ? `${issue.column.name} (${issue.column.letter})` : issue.column.name
}
