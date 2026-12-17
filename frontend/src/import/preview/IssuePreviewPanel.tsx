import CloseIcon from '@mui/icons-material/Close'
import {
  Alert,
  Box,
  Chip,
  Drawer,
  IconButton,
  LinearProgress,
  Stack,
  Typography,
} from '@mui/material'
import { useTheme } from '@mui/material/styles'
import { useEffect, useMemo, useState } from 'react'
import { toErrorLike } from '../../api/client.ts'
import type { ValidationIssue } from '../../api/types.ts'
import { useApi } from '../../app/ApiContext.tsx'
import type { ErrorLike } from '../../i18n/format.ts'
import { useI18n } from '../../i18n/context.ts'
import { cellAddress } from '../issueColumn.ts'
import { loadFormulaValues } from './formulaIssues.ts'
import type { FormulaValues } from './formulaIssues.ts'
import { cellText, columnIndex, columnLetter, readFileSheet } from './sheetReader.ts'
import type { SheetRows } from './sheetReader.ts'
import { SheetTable } from './SheetTable.tsx'
import type { SheetCell, SheetTableRow } from './SheetTable.tsx'

/** Rows shown above and below the issue's row. */
const CONTEXT_ROWS = 2

type Loaded =
  | { state: 'loading' }
  | { state: 'unreadable' }
  | { state: 'ready'; rows: SheetRows; formulas: FormulaValues; formulaError: ErrorLike | null }

/**
 * The issue's rows of the uploaded file, laid out like Excel, with the issue's cell outlined.
 * Everything is read in the browser from the file still in this tab.
 */
export default function IssuePreviewPanel({
  issue,
  file,
  jobId,
  onClose,
}: {
  issue: ValidationIssue
  file: File | null
  jobId: string
  onClose(): void
}) {
  const api = useApi()
  const { t, messages, issueMessage, errorMessage } = useI18n()
  // Without the file or a sheet there is nothing to read; the panel is mounted per opened issue.
  const sheet = issue.sheet
  const [loaded, setLoaded] = useState<Loaded>(
    file && sheet ? { state: 'loading' } : { state: 'unreadable' },
  )
  const address = cellAddress(issue)

  useEffect(() => {
    if (!file || !sheet) return
    let current = true
    const formulas = loadFormulaValues(api, jobId).then(
      (values) => ({ values, error: null }),
      (e: unknown) => ({ values: new Map<string, string>(), error: toErrorLike(e) }),
    )
    Promise.all([readFileSheet(file, sheet), formulas]).then(
      ([rows, f]) =>
        current && setLoaded({ state: 'ready', rows, formulas: f.values, formulaError: f.error }),
      () => current && setLoaded({ state: 'unreadable' }),
    )
    return () => {
      current = false
    }
  }, [api, jobId, file, sheet])

  const { palette } = useTheme()
  const outline = issue.severity === 'ERROR' ? palette.error.main : palette.warning.main

  return (
    <Drawer
      anchor="right"
      open
      onClose={onClose}
      slotProps={{ paper: { sx: { width: { xs: '100vw', md: 760 }, p: 3 } } }}
    >
      <Stack spacing={2}>
        <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between' }}>
          <Typography variant="h6">{t('cellPreviewTitle')}</Typography>
          <IconButton aria-label={t('cellPreviewClose')} onClick={onClose}>
            <CloseIcon />
          </IconButton>
        </Stack>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
          <Chip
            size="small"
            color={issue.severity === 'ERROR' ? 'error' : 'warning'}
            label={messages.severities[issue.severity]}
          />
          <Typography sx={{ fontFamily: 'monospace', fontWeight: 600 }}>{address}</Typography>
        </Stack>

        {loaded.state === 'loading' && (
          <Box>
            <Typography variant="body2" color="text.secondary" gutterBottom>
              {t('cellPreviewLoading')}
            </Typography>
            <LinearProgress />
          </Box>
        )}
        {loaded.state === 'unreadable' && (
          <Alert severity="info">{t('cellPreviewUnreadable', { address })}</Alert>
        )}
        {loaded.state === 'ready' && (
          <>
            <Typography variant="body2" color="text.secondary">
              {t('cellPreviewHint')}
            </Typography>
            {loaded.formulaError && (
              <Alert severity="warning">{errorMessage(loaded.formulaError)}</Alert>
            )}
            <SheetWindow
              issue={issue}
              rows={loaded.rows}
              formulas={loaded.formulas}
              outline={outline}
            />
          </>
        )}
        <Alert severity={issue.severity === 'ERROR' ? 'error' : 'warning'}>
          {issueMessage(issue)}
        </Alert>
      </Stack>
    </Drawer>
  )
}

function SheetWindow({
  issue,
  rows,
  formulas,
  outline,
}: {
  issue: ValidationIssue
  rows: SheetRows
  formulas: FormulaValues
  outline: string
}) {
  const sheet = issue.sheet ?? ''
  const issueRow = issue.row ?? 1
  const issueColumn = issue.column?.letter ? columnIndex(issue.column.letter) : null
  const first = Math.max(1, issueRow - CONTEXT_ROWS)
  const last = Math.min(Math.max(rows.length, issueRow), issueRow + CONTEXT_ROWS)
  const width = useMemo(
    () =>
      Math.max(
        rows.reduce((max, row) => Math.max(max, row.length), 0),
        (issueColumn ?? 0) + 1,
      ),
    [rows, issueColumn],
  )
  // Row 1 (the header) is always pinned on top; the window continues from row 2 at the earliest.
  const from = Math.max(2, first)
  const rowNumbers = Array.from({ length: Math.max(0, last - from + 1) }, (_, i) => from + i)

  function cells(rowNumber: number): SheetCell[] {
    return Array.from({ length: width }, (_, col) => {
      const address = `${columnLetter(col)}${rowNumber}`
      const own = rowNumber === issueRow && (issueColumn === null || issueColumn === col)
      const clicked = own && issueColumn === col
      const text = clicked
        ? (issue.value ?? '')
        : (formulas.get(`${sheet}!${address}`) ?? cellText(rows[rowNumber - 1]?.[col] ?? null))
      return { text, address, outline: own ? outline : undefined }
    })
  }

  const tableRows: SheetTableRow[] = rowNumbers.map((n) => ({
    kind: 'cells',
    key: String(n),
    label: String(n),
    cells: cells(n),
  }))
  if (from > 2) tableRows.unshift({ kind: 'note', key: 'skipped', text: '…' })

  return <SheetTable width={width} header={{ label: '1', cells: cells(1) }} rows={tableRows} />
}
