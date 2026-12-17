import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import { Alert, Button, CircularProgress, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import type { ImportJob } from '../api/types.ts'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'

export interface CommitActions {
  onValidateAgain(): void
  onOpenCatalog(): void
  onStartOver(): void
  onRetry(): void
  onBackToPreview(): void
}

export function CommitStep({
  job,
  committing,
  error,
  actions,
}: {
  job: ImportJob
  committing: boolean
  error: ErrorLike | null
  actions: CommitActions
}) {
  const { t, errorMessage } = useI18n()

  if (committing) {
    return (
      <Stack spacing={2} sx={{ py: 6, alignItems: 'center' }} role="status">
        <CircularProgress />
        <Typography variant="h6">{t('committing')}</Typography>
        <Typography color="text.secondary">{t('committingNote')}</Typography>
      </Stack>
    )
  }

  if (error) {
    return (
      <Stack spacing={3}>
        <Alert severity={error.code === 'IMPORT_STALE' ? 'warning' : 'error'} role="alert">
          {errorMessage(error)}
        </Alert>
        <Stack direction="row" spacing={2} sx={{ justifyContent: 'flex-end' }}>
          {errorButtons(error.code, actions, t)}
        </Stack>
      </Stack>
    )
  }

  if (job.status === 'COMMITTED') {
    return (
      <Stack spacing={2} sx={{ py: 6, alignItems: 'center' }}>
        <CheckCircleIcon color="success" sx={{ fontSize: 56 }} />
        <Typography variant="h6">{t('commitSuccess')}</Typography>
        <Typography color="text.secondary">
          {t('commitDone', { fileName: job.fileName })}
        </Typography>
        <Stack direction="row" spacing={2}>
          <Button onClick={actions.onStartOver}>{t('startOver')}</Button>
          <Button variant="contained" onClick={actions.onOpenCatalog}>
            {t('openCatalog')}
          </Button>
        </Stack>
      </Stack>
    )
  }

  return null
}

/** The way forward for each commit error code. */
function errorButtons(
  code: string,
  actions: CommitActions,
  t: ReturnType<typeof useI18n>['t'],
): ReactNode {
  switch (code) {
    case 'IMPORT_STALE':
      return (
        <>
          <Button onClick={actions.onStartOver}>{t('startOver')}</Button>
          <Button variant="contained" onClick={actions.onValidateAgain}>
            {t('validateAgain')}
          </Button>
        </>
      )
    case 'IMPORT_ALREADY_COMMITTED':
      return (
        <>
          <Button onClick={actions.onStartOver}>{t('startOver')}</Button>
          <Button variant="contained" onClick={actions.onOpenCatalog}>
            {t('openCatalog')}
          </Button>
        </>
      )
    case 'REMOVALS_NOT_CONFIRMED':
      return (
        <Button variant="contained" onClick={actions.onBackToPreview}>
          {t('backToPreview')}
        </Button>
      )
    case 'IMPORT_INVALID':
    case 'IMPORT_NOT_FOUND':
    case 'TENANT_ID_INVALID':
      return (
        <Button variant="contained" onClick={actions.onStartOver}>
          {t('startOver')}
        </Button>
      )
    default:
      return (
        <>
          <Button onClick={actions.onStartOver}>{t('startOver')}</Button>
          <Button variant="contained" onClick={actions.onRetry}>
            {t('retry')}
          </Button>
        </>
      )
  }
}
