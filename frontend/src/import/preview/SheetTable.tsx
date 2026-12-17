import { Box, Table, TableBody, TableCell, TableHead, TableRow } from '@mui/material'
import type { SxProps, Theme } from '@mui/material/styles'
import { Fragment } from 'react'
import { columnLetter } from './sheetReader.ts'

/** A cell as the table shows it. `old` marks a changed cell: struck through, then `text`. */
export interface SheetCell {
  text: string
  old?: string
  /** Outline colour, e.g. for the cell of an issue. */
  outline?: string
  /** Excel address for tests and tooltips, e.g. `C4`. */
  address?: string
}

import { markBackground } from './sheetMarks.ts'
import type { SheetRowMark } from './sheetMarks.ts'

export type { SheetRowMark }

export type SheetTableRow =
  | { kind: 'cells'; key: string; label: string; cells: SheetCell[]; mark?: SheetRowMark }
  /** A full-width row with a note, e.g. "…" for skipped rows or "… and 50 more". */
  | { kind: 'note'; key: string; text: string }

const head = { bgcolor: 'grey.100', color: 'text.secondary', fontWeight: 600, px: 1 }

/**
 * A sheet laid out like Excel: column letters, row labels, the header row in bold, then the rows.
 * Change marks (new, changed, removed) and cell outlines are optional, so the same table serves
 * the issue preview, the preview of the changes and any plain sheet view.
 */
export function SheetTable({
  width,
  header,
  rows,
}: {
  /** Number of columns; shorter rows are padded with empty cells. */
  width: number
  /** Row 1 of the sheet, pinned on top in bold. */
  header?: { label: string; cells: SheetCell[] }
  rows: SheetTableRow[]
}) {
  const letters = Array.from({ length: width }, (_, i) => columnLetter(i))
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
          {header && (
            <TableRow data-row="header">
              <TableCell component="th" scope="row" align="right" sx={head}>
                {header.label}
              </TableCell>
              {letters.map((letter, col) => (
                <Cell
                  key={letter}
                  cell={header.cells[col]}
                  sx={{
                    fontWeight: 600,
                    bgcolor: 'grey.50',
                    whiteSpace: 'normal',
                    overflowWrap: 'anywhere',
                    maxWidth: 160,
                  }}
                  breakUnderscores
                />
              ))}
            </TableRow>
          )}
          {rows.map((row) =>
            row.kind === 'note' ? (
              <TableRow key={row.key} data-separator>
                <TableCell
                  colSpan={width + 1}
                  align="center"
                  sx={{ py: 0, lineHeight: 1.2, color: 'text.secondary', bgcolor: 'grey.50' }}
                >
                  {row.text}
                </TableCell>
              </TableRow>
            ) : (
              <TableRow
                key={row.key}
                data-row={row.label}
                data-mark={row.mark}
                sx={{
                  bgcolor:
                    row.mark && row.mark !== 'changed' ? markBackground(row.mark) : undefined,
                  ...(row.mark === 'removed' && {
                    '& td': { textDecoration: 'line-through', color: 'error.dark' },
                  }),
                }}
              >
                <TableCell component="th" scope="row" align="right" sx={head}>
                  {row.label}
                </TableCell>
                {letters.map((letter, col) => (
                  <Cell key={letter} cell={row.cells[col]} />
                ))}
              </TableRow>
            ),
          )}
        </TableBody>
      </Table>
    </Box>
  )
}

function Cell({
  cell = { text: '' },
  sx,
  breakUnderscores = false,
}: {
  cell?: SheetCell
  sx?: SxProps<Theme>
  breakUnderscores?: boolean
}) {
  const changed = cell.old !== undefined
  return (
    <TableCell
      data-cell={cell.address}
      data-outlined={cell.outline ? true : undefined}
      data-changed={changed || undefined}
      title={changed ? `${cell.old} → ${cell.text}` : cell.text}
      sx={[
        { whiteSpace: 'pre', maxWidth: 220, overflow: 'hidden', textOverflow: 'ellipsis', px: 1 },
        // A changed cell holds two values; it wraps instead of cutting the new one off.
        changed && { bgcolor: markBackground('changed'), whiteSpace: 'normal', maxWidth: 320 },
        !!cell.outline && { outline: `2px solid ${cell.outline}`, outlineOffset: '-2px' },
        ...(Array.isArray(sx) ? sx : [sx]),
      ]}
    >
      {changed ? (
        <>
          {cell.old !== '' && (
            <Box
              component="del"
              data-old
              sx={{ color: 'error.main', textDecorationColor: 'currentcolor', mr: 0.75 }}
            >
              {cell.old}
            </Box>
          )}
          {cell.text !== '' && (
            <Box
              component="ins"
              data-new
              sx={{ color: 'success.dark', textDecoration: 'none', fontWeight: 600 }}
            >
              {cell.text}
            </Box>
          )}
        </>
      ) : breakUnderscores ? (
        breakAtUnderscores(cell.text)
      ) : (
        cell.text
      )}
    </TableCell>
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
