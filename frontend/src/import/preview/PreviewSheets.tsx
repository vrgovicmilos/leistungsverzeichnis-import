import { Box, Button, Chip, LinearProgress, Stack, Typography } from '@mui/material'
import { useMemo, useState } from 'react'
import { ENTITY_TYPES } from '../../api/types.ts'
import type { EntityType, ImportPreview } from '../../api/types.ts'
import { useI18n } from '../../i18n/context.ts'
import { buildSheetDiff, rowMark } from './sheetDiff.ts'
import type { CatalogRecord, DiffRow } from './sheetDiff.ts'
import { markBackground } from './sheetMarks.ts'
import type { SheetRowMark } from './sheetMarks.ts'
import { columnLetter } from './sheetReader.ts'
import type { SheetRows } from './sheetReader.ts'
import { SheetTable } from './SheetTable.tsx'
import type { SheetTableRow } from './SheetTable.tsx'
import { SHEET_NAMES } from './usePreviewSheets.ts'
import type { PreviewSheetsState } from './usePreviewSheets.ts'

export function PreviewSheets({
  preview,
  sheets,
}: {
  preview: ImportPreview
  sheets: PreviewSheetsState
}) {
  const { t } = useI18n()
  if (sheets.state === 'unavailable') return null
  if (sheets.state === 'loading') {
    return (
      <Box>
        <Typography variant="body2" color="text.secondary" gutterBottom>
          {t('cellPreviewLoading')}
        </Typography>
        <LinearProgress />
      </Box>
    )
  }
  return (
    <Stack spacing={3}>
      <Typography variant="body2" color="text.secondary">
        {t('sheetDiffHint')}
      </Typography>
      <Legend />
      {ENTITY_TYPES.map((type) => (
        <SheetSection
          key={type}
          type={type}
          rows={sheets.sheets[type]}
          preview={preview}
          catalog={sheets.catalog[type]}
        />
      ))}
    </Stack>
  )
}

function Legend() {
  const { t } = useI18n()
  const items: { mark: SheetRowMark; label: string }[] = [
    { mark: 'new', label: t('legendNew') },
    { mark: 'changed', label: t('legendChanged') },
    { mark: 'removed', label: t('legendRemoved') },
  ]
  return (
    <Stack
      direction={{ xs: 'column', sm: 'row' }}
      spacing={2}
      useFlexGap
      sx={{ flexWrap: 'wrap' }}
      data-legend
    >
      {items.map(({ mark, label }) => (
        <Stack key={mark} direction="row" spacing={1} sx={{ alignItems: 'center' }}>
          <Box
            sx={{
              width: 28,
              height: 16,
              border: 1,
              borderColor: 'divider',
              bgcolor: markBackground(mark),
              ...(mark === 'removed' && {
                backgroundImage:
                  'linear-gradient(transparent 45%, currentcolor 45%, currentcolor 55%, transparent 55%)',
                color: 'error.main',
              }),
            }}
          />
          <Typography variant="body2">{label}</Typography>
        </Stack>
      ))}
    </Stack>
  )
}

function SheetSection({
  type,
  rows,
  preview,
  catalog,
}: {
  type: EntityType
  rows: SheetRows
  preview: ImportPreview
  catalog: readonly CatalogRecord[]
}) {
  const { t, messages } = useI18n()
  const [showUnchanged, setShowUnchanged] = useState(false)
  const diff = useMemo(
    () => buildSheetDiff(rows, preview[type], catalog, { showUnchanged }),
    [rows, preview, type, catalog, showUnchanged],
  )
  const changes =
    preview[type].created.length + preview[type].updated.length + preview[type].removed.length > 0

  const toTableRow = (row: DiffRow, i: number): SheetTableRow => ({
    kind: 'cells',
    key: row.rowNumber === null ? `removed-${i}` : String(row.rowNumber),
    label: row.rowNumber === null ? '—' : String(row.rowNumber),
    mark: rowMark(row.kind),
    cells: row.cells.map((cell, col) =>
      row.rowNumber === null ? cell : { ...cell, address: `${columnLetter(col)}${row.rowNumber}` },
    ),
  })
  const tableRows: SheetTableRow[] = diff.rows.map(toTableRow)
  if (diff.more > 0) {
    tableRows.push({ kind: 'note', key: 'more', text: t('previewMore', { count: diff.more }) })
  }
  tableRows.push(...diff.removed.map(toTableRow))
  if (diff.moreRemoved > 0) {
    tableRows.push({
      kind: 'note',
      key: 'more-removed',
      text: t('previewMoreRemoved', { count: diff.moreRemoved }),
    })
  }

  const counts = preview[type]
  const chips = [
    { key: 'new', color: 'success', label: t('previewCreated'), count: counts.created.length },
    { key: 'changed', color: 'info', label: t('previewUpdated'), count: counts.updated.length },
    { key: 'removed', color: 'error', label: t('previewRemoved'), count: counts.removed.length },
  ] as const
  // German users get the entity's German name next to the sheet name; English needs no gloss.
  const label = t('sheetHeadingLabel', { label: messages.entities[type] })

  return (
    <Box component="section" aria-label={SHEET_NAMES[type]} data-sheet={SHEET_NAMES[type]}>
      <Stack
        direction="row"
        spacing={2}
        sx={{ mb: 1, alignItems: 'center', justifyContent: 'space-between' }}
      >
        <Stack
          direction="row"
          spacing={1}
          useFlexGap
          sx={{ alignItems: 'center', flexWrap: 'wrap' }}
        >
          <Typography variant="subtitle2" component="h3" sx={{ fontWeight: 600 }}>
            {SHEET_NAMES[type]}
            {label && (
              <Typography component="span" variant="body2" color="text.secondary">
                {' '}
                {label}
              </Typography>
            )}
          </Typography>
          {chips
            .filter((chip) => chip.count > 0)
            .map((chip) => (
              <Chip
                key={chip.key}
                size="small"
                color={chip.color}
                data-count={chip.key}
                label={t('countChip', { label: chip.label, count: chip.count })}
              />
            ))}
        </Stack>
        {diff.unchanged > 0 && (
          <Button size="small" onClick={() => setShowUnchanged((shown) => !shown)}>
            {showUnchanged ? t('hideUnchanged') : t('showUnchanged', { count: diff.unchanged })}
          </Button>
        )}
      </Stack>
      {!changes && (
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
          {t('sheetDiffNothing')}
        </Typography>
      )}
      {/* A sheet without changes shows its table only when the unchanged rows are shown. */}
      {(changes || showUnchanged) && (
        <SheetTable
          width={diff.width}
          header={{ label: '1', cells: diff.header.map((text) => ({ text })) }}
          rows={tableRows}
        />
      )}
    </Box>
  )
}
