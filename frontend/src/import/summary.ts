import { CHECKS } from '../api/types.ts'
import type { Check, CheckCount } from '../api/types.ts'

export type CheckStatus = 'ok' | 'warning' | 'error'

export interface CheckResult {
  check: Check
  errors: number
  warnings: number
  status: CheckStatus
}

/** One result per check, in check order, also for checks without issues. */
export function summarize(byCheck: readonly CheckCount[]): CheckResult[] {
  return CHECKS.map((check) => {
    const count = (severity: CheckCount['severity']) =>
      byCheck
        .filter((entry) => entry.check === check && entry.severity === severity)
        .reduce((sum, entry) => sum + entry.count, 0)
    const errors = count('ERROR')
    const warnings = count('WARNING')
    const status: CheckStatus = errors > 0 ? 'error' : warnings > 0 ? 'warning' : 'ok'
    return { check, errors, warnings, status }
  })
}
