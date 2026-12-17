import DownloadIcon from '@mui/icons-material/Download'
import { Alert, Button, Stack } from '@mui/material'
import type { ButtonProps } from '@mui/material'
import { useState } from 'react'
import { downloadBlob, toErrorLike } from '../api/client.ts'
import type { UiKey } from '../i18n/en.ts'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { useApi } from './ApiContext.tsx'

/** Downloads the tenant's catalog in the import format; for an empty catalog the blank template. */
export function DownloadCatalogButton({
  label,
  variant = 'outlined',
}: {
  label: UiKey
  variant?: ButtonProps['variant']
}) {
  const api = useApi()
  const { t, errorMessage } = useI18n()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<ErrorLike | null>(null)

  async function download() {
    setBusy(true)
    setError(null)
    try {
      const { blob, fileName } = await api.downloadExport()
      downloadBlob(blob, fileName)
    } catch (e) {
      setError(toErrorLike(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Stack spacing={1} sx={{ alignItems: 'flex-start' }}>
      <Button variant={variant} startIcon={<DownloadIcon />} onClick={download} disabled={busy}>
        {busy ? t('downloading') : t(label)}
      </Button>
      {error && <Alert severity="error">{errorMessage(error)}</Alert>}
    </Stack>
  )
}
