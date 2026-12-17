import UploadFileIcon from '@mui/icons-material/UploadFile'
import { Alert, Button, CircularProgress, Paper, Stack, Typography } from '@mui/material'
import { alpha } from '@mui/material/styles'
import { useRef, useState } from 'react'
import type { DragEvent } from 'react'
import { DownloadCatalogButton } from '../app/DownloadCatalogButton.tsx'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { checkFile } from './checkFile.ts'

export function UploadStep({
  uploading,
  fileName,
  error,
  onAccept,
  onReject,
}: {
  uploading: boolean
  fileName: string | null
  error: ErrorLike | null
  onAccept(file: File): void
  onReject(error: ErrorLike): void
}) {
  const { t, errorMessage } = useI18n()
  const input = useRef<HTMLInputElement>(null)
  const [dragging, setDragging] = useState(false)

  function take(files: FileList | null) {
    if (!files || files.length === 0) return
    if (files.length > 1) {
      onReject({ code: 'CLIENT_MULTIPLE_FILES', params: {} })
      return
    }
    const file = files[0]
    const problem = checkFile(file)
    if (problem) onReject(problem)
    else onAccept(file)
  }

  function onDragOver(event: DragEvent) {
    event.preventDefault()
    if (!uploading) setDragging(true)
  }

  function onDrop(event: DragEvent) {
    event.preventDefault()
    setDragging(false)
    if (!uploading) take(event.dataTransfer.files)
  }

  return (
    <Stack spacing={3}>
      <Paper
        data-testid="drop-zone"
        variant="outlined"
        onDragOver={onDragOver}
        onDragLeave={() => setDragging(false)}
        onDrop={onDrop}
        sx={(theme) => ({
          p: { xs: 4, md: 6 },
          borderStyle: 'dashed',
          borderWidth: 2,
          borderColor: dragging ? 'primary.main' : 'divider',
          bgcolor: dragging ? alpha(theme.palette.primary.main, 0.06) : 'background.paper',
          textAlign: 'center',
          transition: 'border-color 120ms, background-color 120ms',
        })}
      >
        {uploading ? (
          <Stack spacing={2} sx={{ alignItems: 'center' }} role="status">
            <CircularProgress />
            <Typography>{t('uploading', { fileName: fileName ?? '' })}</Typography>
          </Stack>
        ) : (
          <Stack spacing={2} sx={{ alignItems: 'center' }}>
            <UploadFileIcon color="primary" sx={{ fontSize: 48 }} />
            <Typography variant="h6">{dragging ? t('uploadDropNow') : t('uploadTitle')}</Typography>
            <Typography color="text.secondary">{t('uploadHint')}</Typography>
            <Button variant="contained" size="large" onClick={() => input.current?.click()}>
              {t('uploadChoose')}
            </Button>
            <Typography variant="body2" color="text.secondary">
              {t('uploadLimits')}
            </Typography>
            <input
              ref={input}
              type="file"
              accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              aria-label={t('uploadChoose')}
              hidden
              onChange={(event) => {
                take(event.currentTarget.files)
                // Allows choosing the same file again after a rejection.
                event.currentTarget.value = ''
              }}
            />
          </Stack>
        )}
      </Paper>
      {error && !uploading && (
        <Alert severity="error" role="alert">
          {errorMessage(error)}
        </Alert>
      )}
      <Stack spacing={1}>
        <Typography variant="body2" color="text.secondary">
          {t('downloadCatalogHint')}
        </Typography>
        <DownloadCatalogButton label="downloadCatalog" />
      </Stack>
    </Stack>
  )
}
