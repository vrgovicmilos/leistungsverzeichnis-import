import type { Api } from '../../api/client.ts'
import { cellAddress } from '../issueColumn.ts'
import { fetchAllIssues } from '../report.ts'

/** Formula text by cell address (`Sheet!E4`), from the job's FORMULA_NOT_ALLOWED issues. */
export type FormulaValues = ReadonlyMap<string, string>

const cache = new Map<string, Promise<FormulaValues>>()

/**
 * The reader only sees a formula's cached result, so the formulas as typed come from the
 * validation: all pages of the job's issues, loaded once per job.
 */
export function loadFormulaValues(api: Api, jobId: string): Promise<FormulaValues> {
  let values = cache.get(jobId)
  if (!values) {
    values = fetchAllIssues(api, jobId, () => {}).then(
      (issues) =>
        new Map(
          issues
            .filter((issue) => issue.code === 'FORMULA_NOT_ALLOWED' && issue.value !== null)
            .map((issue) => [cellAddress(issue), issue.value as string]),
        ),
    )
    // A failed request may succeed later; only keep successful results.
    values.catch(() => cache.delete(jobId))
    cache.set(jobId, values)
  }
  return values
}
