import type { ValidationIssue } from '../api/types.ts'

/** The issue's column as the user sees it in Excel: header name and letter. */
export function columnLabel(issue: ValidationIssue): string {
  if (!issue.column) return ''
  return issue.column.letter ? `${issue.column.name} (${issue.column.letter})` : issue.column.name
}

/**
 * The issue's cell as Excel's Go To box takes it: `Sheet!E4`. Without a row the header cell in
 * row 1, without a column only the sheet. Contract sheet names need no quoting.
 */
export function cellAddress(issue: ValidationIssue): string {
  if (!issue.sheet) return ''
  const letter = issue.column?.letter
  if (!letter) return issue.sheet
  return `${issue.sheet}!${letter}${issue.row ?? 1}`
}
