import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import ExpandMoreIcon from '@mui/icons-material/ExpandMore'
import RemoveCircleOutlinedIcon from '@mui/icons-material/RemoveCircleOutlined'
import {
  Accordion,
  AccordionDetails,
  AccordionSummary,
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Checkbox,
  Chip,
  FormControlLabel,
  List,
  ListItem,
  ListItemText,
  Stack,
  Typography,
} from '@mui/material'
import type { ReactNode } from 'react'
import { ENTITY_TYPES, SCHEDULES } from '../api/types.ts'
import type { CleaningSchedule, EntityPreview, EntityType, ImportPreview } from '../api/types.ts'
import type { I18n } from '../i18n/context.ts'
import { useI18n } from '../i18n/context.ts'
import { PreviewSheets } from './preview/PreviewSheets.tsx'
import { usePreviewSheets } from './preview/usePreviewSheets.ts'

/** An expanded list renders at most this many entries; a first import can create 10,000. */
export const PREVIEW_LIST_LIMIT = 200

function removalCount(preview: ImportPreview): number {
  return ENTITY_TYPES.reduce((sum, type) => sum + preview[type].removed.length, 0)
}

export function PreviewStep({
  preview,
  file,
  confirmed,
  onConfirm,
  onBack,
  onImport,
  onStartOver,
}: {
  preview: ImportPreview
  /** The uploaded file, for the sheet view; without it the lists are shown. */
  file: File | null
  confirmed: boolean
  onConfirm(confirmed: boolean): void
  onBack(): void
  onImport(): void
  onStartOver(): void
}) {
  const { t } = useI18n()
  const sheets = usePreviewSheets(file, preview)
  // The lists are the fallback when the file or the catalog can't be read here.
  const lists = sheets.state === 'unavailable'
  const removals = removalCount(preview)
  const noChanges = ENTITY_TYPES.every(
    (type) =>
      preview[type].created.length + preview[type].updated.length + preview[type].removed.length ===
      0,
  )

  return (
    <Stack spacing={3}>
      <Typography variant="h6">{t('previewTitle')}</Typography>
      {noChanges && <Alert severity="info">{t('previewNoChanges')}</Alert>}
      {/* The list view is the fallback; with the sheet view each sheet heading holds its counts. */}
      {lists &&
        ENTITY_TYPES.map((type) => <EntityCard key={type} type={type} preview={preview[type]} />)}
      <PreviewSheets preview={preview} sheets={sheets} />

      {preview.hasRemovals && (
        <Alert severity="warning" icon={<RemoveCircleOutlinedIcon />}>
          <Typography variant="body2" sx={{ mb: 1 }}>
            {t('previewRemovalsWarning')}
          </Typography>
          <FormControlLabel
            control={
              <Checkbox
                checked={confirmed}
                onChange={(event) => onConfirm(event.target.checked)}
                color="warning"
              />
            }
            label={t('confirmRemovals', { count: removals })}
          />
        </Alert>
      )}

      <Stack direction="row" spacing={2} sx={{ justifyContent: 'flex-end' }}>
        <Button startIcon={<ArrowBackIcon />} onClick={onBack}>
          {t('back')}
        </Button>
        {noChanges ? (
          // Committing a file that changes nothing would only bump the catalog version.
          <Button variant="contained" size="large" onClick={onStartOver}>
            {t('startOver')}
          </Button>
        ) : (
          <Button
            variant="contained"
            size="large"
            onClick={onImport}
            disabled={preview.hasRemovals && !confirmed}
          >
            {t('importButton')}
          </Button>
        )}
      </Stack>
    </Stack>
  )
}

function EntityCard({ type, preview }: { type: EntityType; preview: EntityPreview }) {
  const i18n = useI18n()
  const { t, messages } = i18n
  return (
    <Card>
      <CardContent>
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={2}
          sx={{ mb: 1, justifyContent: 'space-between', alignItems: { sm: 'center' } }}
        >
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
            {messages.entities[type]}
          </Typography>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <Chip
              size="small"
              color="success"
              variant={preview.created.length ? 'filled' : 'outlined'}
              label={`${t('previewCreated')}: ${preview.created.length}`}
            />
            <Chip
              size="small"
              color="info"
              variant={preview.updated.length ? 'filled' : 'outlined'}
              label={`${t('previewUpdated')}: ${preview.updated.length}`}
            />
            <Chip
              size="small"
              variant="outlined"
              label={`${t('previewUnchanged')}: ${preview.unchanged}`}
            />
            <Chip
              size="small"
              color="error"
              variant={preview.removed.length ? 'filled' : 'outlined'}
              label={`${t('previewRemoved')}: ${preview.removed.length}`}
            />
          </Stack>
        </Stack>

        {preview.created.length > 0 && (
          <ChangeList title={`${t('previewCreated')} (${preview.created.length})`}>
            <CappedList
              items={preview.created}
              render={(name) => <ListItemText primary={name} />}
            />
          </ChangeList>
        )}
        {preview.updated.length > 0 && (
          <ChangeList title={`${t('previewUpdated')} (${preview.updated.length})`}>
            <CappedList
              items={preview.updated}
              render={(record) => (
                <ListItemText
                  primary={record.name}
                  secondary={record.changes.map((change) => (
                    <Box component="span" sx={{ display: 'block' }} key={change.field}>
                      {fieldLabel(change.field, i18n)}: {formatValue(change.from, i18n)} →{' '}
                      {formatValue(change.to, i18n)}
                    </Box>
                  ))}
                />
              )}
            />
          </ChangeList>
        )}
        {preview.removed.length > 0 && (
          <ChangeList title={`${t('previewRemoved')} (${preview.removed.length})`} removal>
            <CappedList
              items={preview.removed}
              render={(name) => (
                <>
                  <RemoveCircleOutlinedIcon color="error" fontSize="small" sx={{ mr: 1 }} />
                  <ListItemText
                    primary={name}
                    slotProps={{ primary: { color: 'error.main', sx: { fontWeight: 500 } } }}
                  />
                </>
              )}
            />
          </ChangeList>
        )}
      </CardContent>
    </Card>
  )
}

function ChangeList({
  title,
  removal = false,
  children,
}: {
  title: string
  removal?: boolean
  children: ReactNode
}) {
  return (
    <Accordion
      disableGutters
      elevation={0}
      sx={{
        border: 1,
        borderColor: removal ? 'error.light' : 'divider',
        mt: 1,
        '&::before': { display: 'none' },
      }}
    >
      <AccordionSummary expandIcon={<ExpandMoreIcon />}>
        <Typography
          color={removal ? 'error.main' : 'text.primary'}
          sx={{ fontWeight: removal ? 600 : 400 }}
        >
          {title}
        </Typography>
      </AccordionSummary>
      <AccordionDetails sx={{ pt: 0 }}>{children}</AccordionDetails>
    </Accordion>
  )
}

function CappedList<T>({ items, render }: { items: T[]; render(item: T): ReactNode }) {
  const { t } = useI18n()
  const shown = items.slice(0, PREVIEW_LIST_LIMIT)
  return (
    <List dense disablePadding>
      {shown.map((item, i) => (
        <ListItem key={i} disableGutters>
          {render(item)}
        </ListItem>
      ))}
      {items.length > shown.length && (
        <ListItem disableGutters>
          <ListItemText secondary={t('previewMore', { count: items.length - shown.length })} />
        </ListItem>
      )}
    </List>
  )
}

function fieldLabel(field: string, { messages }: I18n): string {
  const fields: Record<string, string> = messages.fields
  return Object.hasOwn(fields, field) ? fields[field] : field
}

function formatValue(value: unknown, { t, messages }: I18n): string {
  if (value === null || value === undefined || value === '') return t('empty')
  if (typeof value === 'boolean') return value ? t('yes') : t('no')
  if (typeof value === 'string' && (SCHEDULES as readonly string[]).includes(value)) {
    return messages.schedules[value as CleaningSchedule]
  }
  return String(value)
}
