import CloseIcon from '@mui/icons-material/Close'
import {
  Alert,
  Box,
  Chip,
  Drawer,
  IconButton,
  LinearProgress,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { useTheme } from '@mui/material/styles'
import { Fragment, useEffect, useMemo, useState } from 'react'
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
  const letters = Array.from({ length: width }, (_, i) => columnLetter(i))
  // Row 1 (the header) is always pinned on top; the window continues from row 2 at the earliest.
  const from = Math.max(2, first)
  const rowNumbers = Array.from({ length: Math.max(0, last - from + 1) }, (_, i) => from + i)
  const skipped = from > 2

  const head = { bgcolor: 'grey.100', color: 'text.secondary', fontWeight: 600, px: 1 }

  function renderRow(rowNumber: number) {
    return (
      <TableRow key={rowNumber}>
        <TableCell component="th" scope="row" align="right" sx={head}>
          {rowNumber}
        </TableCell>
        {letters.map((letter, col) => {
          const cell = `${letter}${rowNumber}`
          const own = rowNumber === issueRow && (issueColumn === null || issueColumn === col)
          const clicked = own && issueColumn === col
          const text = clicked
            ? (issue.value ?? '')
            : (formulas.get(`${sheet}!${cell}`) ?? cellText(rows[rowNumber - 1]?.[col] ?? null))
          return (
            <TableCell
              key={letter}
              data-cell={cell}
              data-outlined={own || undefined}
              sx={{
                whiteSpace: 'pre',
                maxWidth: 220,
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                px: 1,
                // The header row reads like Excel's: bold, on a light background. Long column names
                // wrap at their underscores instead of being cut off.
                ...(rowNumber === 1 && {
                  fontWeight: 600,
                  bgcolor: 'grey.50',
                  whiteSpace: 'normal',
                  overflowWrap: 'anywhere',
                  maxWidth: 160,
                }),
                ...(own && { outline: `2px solid ${outline}`, outlineOffset: '-2px' }),
              }}
              title={text}
            >
              {rowNumber === 1 ? breakAtUnderscores(text) : text}
            </TableCell>
          )
        })}
      </TableRow>
    )
  }

  return (
    <Box sx={{ overflowX: 'auto', border: 1, borderColor: 'divider' }}>
      <Table size="small" sx={{ '& td, & th': { border: 1, borderColor: 'divider' } }}>
        <TableHead>
          <TableRow>
            <TableCell sx={head} />
            {letters.map((letter) => (
              <TableCell key={letter} align="center" sx={head}>
                {letter}
              </TableCell>
            ))}
          </TableRow>
        </TableHead>
        <TableBody>
          {renderRow(1)}
          {skipped && (
            <TableRow data-separator>
              <TableCell
                colSpan={width + 1}
                align="center"
                sx={{ py: 0, lineHeight: 1.2, color: 'text.secondary', bgcolor: 'grey.50' }}
              >
                …
              </TableCell>
            </TableRow>
          )}
          {rowNumbers.map(renderRow)}
        </TableBody>
      </Table>
    </Box>
  )
}

/** Allows a line break after each underscore, so `estimated_duration_minutes` wraps at words. */
function breakAtUnderscores(text: string) {
  return text.split(/(?<=_)/).map((part, i) => (
    <Fragment key={i}>
      {i > 0 && <wbr />}
      {part}
    </Fragment>
  ))
}
