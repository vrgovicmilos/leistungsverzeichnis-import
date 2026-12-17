import { describe, expect, it } from 'vitest'
import errorCodeJava from '../../../backend/src/main/java/dev/vrgovic/lv/api/ErrorCode.java?raw'
import issueCodeJava from '../../../backend/src/main/java/dev/vrgovic/lv/importing/issue/IssueCode.java?raw'
import { CLIENT_ERROR_CODES, ERROR_CODES, ISSUE_CODES } from '../api/types.ts'
import { messageForError, messageForIssue } from './format.ts'
import { LANGUAGES } from './messages.ts'

/** The constants of a Java enum: lines like `  NAME(` inside the enum body. */
function enumConstants(source: string): string[] {
  return [...source.matchAll(/^\s+([A-Z][A-Z0-9_]*)\(/gm)].map((match) => match[1])
}

describe('ui-localization', () => {
  it('All known codes are translated', () => {
    expect([...ISSUE_CODES]).toEqual(enumConstants(issueCodeJava))
    expect([...ERROR_CODES]).toEqual(enumConstants(errorCodeJava))

    for (const lang of LANGUAGES) {
      for (const code of ISSUE_CODES) {
        const message = messageForIssue({ code, params: {} }, lang)
        expect(message, `${lang} ${code}`).not.toBe('')
        expect(message, `${lang} ${code}`).not.toBe(code)
      }
      for (const code of [...ERROR_CODES, ...CLIENT_ERROR_CODES]) {
        const message = messageForError({ code }, lang)
        expect(message, `${lang} ${code}`).not.toBe('')
        expect(message, `${lang} ${code}`).not.toBe(code)
      }
    }
  })

  it('Params fill the placeholders', () => {
    for (const lang of LANGUAGES) {
      const schedule = messageForIssue(
        {
          code: 'SCHEDULE_INVALID',
          params: { allowed: ['DAILY', 'WEEKLY', 'BIWEEKLY', 'MONTHLY'] },
        },
        lang,
      )
      expect(schedule).toContain('DAILY, WEEKLY, BIWEEKLY, MONTHLY')
      expect(schedule).not.toContain('{')

      const duplicate = messageForIssue({ code: 'NAME_DUPLICATE', params: { firstRow: 2 } }, lang)
      expect(duplicate).toContain('2')
      expect(duplicate).not.toContain('{')
    }
  })

  it('Unknown error code', () => {
    expect(
      messageForError(
        { code: 'SOMETHING_NEW', params: {}, detail: 'Something new went wrong' },
        'de',
      ),
    ).toBe('Something new went wrong')
  })
})
