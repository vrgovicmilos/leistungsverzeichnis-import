import ArrowForwardIcon from '@mui/icons-material/ArrowForward'
import DownloadIcon from '@mui/icons-material/Download'
import UploadFileIcon from '@mui/icons-material/UploadFile'
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  LinearProgress,
  Stack,
  Typography,
} from '@mui/material'
import { alpha } from '@mui/material/styles'
import { lazy, Suspense, useRef, useState } from 'react'
import type { DragEvent } from 'react'
import { downloadBlob, toErrorLike } from '../api/client.ts'
import type { Check, ImportJob, ValidationIssue } from '../api/types.ts'
import { useApi } from '../app/ApiContext.tsx'
import type { ErrorLike } from '../i18n/format.ts'
import { useI18n } from '../i18n/context.ts'
import { takeFile } from './checkFile.ts'
import { buildIssueReport, fetchAllIssues, reportFileName } from './report.ts'
import { ValidationSummary } from './ValidationSummary.tsx'

// The DataGrid is the largest dependency and only needed for files with issues.
const IssuesGrid = lazy(() =>
  import('./IssuesGrid.tsx').then((module) => ({ default: module.IssuesGrid })),
)
// The preview panel and its xlsx reader are only loaded when an issue is opened.
const IssuePreviewPanel = lazy(() => import('./preview/IssuePreviewPanel.tsx'))

/** Centers the banner's buttons on its text and keeps them on one line. */
const ALERT_SX = {
  alignItems: 'center',
  '& .MuiAlert-action': { py: 0, pl: 2, mr: 0, alignItems: 'center', whiteSpace: 'nowrap' },
}

export function ValidationStep({
  job,
  file,
  upload,
  onContinue,
  onUpload,
  onReject,
}: {
  job: ImportJob
  file: File | null
  /** A file picked here: `uploading` while it is checked, `error` when it was rejected. */
  upload: { uploading: boolean; error: ErrorLike | null }
  onContinue(): void
  onUpload(file: File): void
  onReject(error: ErrorLike): void
}) {
  const api = useApi()
  const i18n = useI18n()
  const { t, messages, errorMessage } = i18n
  const [check, setCheck] = useState<Check | null>(null)
  const [progress, setProgress] = useState<{ done: number; total: number } | null>(null)
  const [reportError, setReportError] = useState<ErrorLike | null>(null)
  const [openIssue, setOpenIssue] = useState<ValidationIssue | null>(null)
  const { errors, warnings, byCheck } = job.issueSummary
  const valid = job.status === 'VALID'
  const input = useRef<HTMLInputElement>(null)
  const [dragging, setDragging] = useState(false)
  const { uploading } = upload

  // Picking or dropping a file uploads it in place: this result stays until the new one is in.
  function pickFile() {
    if (!uploading) input.current?.click()
  }

  function onDragOver(event: DragEvent) {
    event.preventDefault()
    if (!uploading) setDragging(true)
  }

  function onDragLeave(event: DragEvent) {
    // Moving between child elements fires dragleave too; only leaving the step ends the drag.
    if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setDragging(false)
  }

  function onDrop(event: DragEvent) {
    event.preventDefault()
    setDragging(false)
    if (!uploading) takeFile(event.dataTransfer.files, onUpload, onReject)
  }

  const uploadIcon = uploading ? <CircularProgress size={16} color="inherit" /> : undefined

  async function downloadReport() {
    setReportError(null)
    setProgress({ done: 0, total: errors + warnings })
    try {
      const issues = await fetchAllIssues(api, job.id, (done, total) =>
        setProgress({ done, total }),
      )
      const blob = await buildIssueReport(issues, i18n)
      downloadBlob(blob, reportFileName(job.fileName, i18n))
    } catch (e) {
      setReportError(toErrorLike(e))
    } finally {
      setProgress(null)
    }
  }

  return (
    <Stack
      spacing={3}
      data-testid="validation-drop-zone"
      onDragOver={onDragOver}
      onDragLeave={onDragLeave}
      onDrop={onDrop}
      sx={(theme) => ({
        position: 'relative',
        borderRadius: 2,
        outline: dragging ? `2px dashed ${theme.palette.primary.main}` : 'none',
        outlineOffset: 8,
        bgcolor: dragging ? alpha(theme.palette.primary.main, 0.04) : 'transparent',
        transition: 'background-color 120ms',
      })}
    >
      <input
        ref={input}
        type="file"
        accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        aria-label={t('uploadChoose')}
        hidden
        onChange={(event) => {
          takeFile(event.currentTarget.files, onUpload, onReject)
          event.currentTarget.value = ''
        }}
      />
      <Typography color="text.secondary">
        {dragging ? t('uploadDropNow') : t('validationFile', { fileName: job.fileName })}
      </Typography>

      {uploading && (
        <Stack spacing={1} role="status">
          <Typography variant="body2" color="text.secondary">
            {t('uploadingNext')}
          </Typography>
          <LinearProgress />
        </Stack>
      )}
      {upload.error && !uploading && (
        <Alert severity="error" sx={ALERT_SX}>
          {errorMessage(upload.error)}
        </Alert>
      )}

      {/* The next action sits next to the message that explains it. */}
      {valid ? (
        <Alert
          severity={warnings > 0 ? 'warning' : 'success'}
          sx={ALERT_SX}
          action={
            <Stack direction="row" spacing={1}>
              <Button
                color="inherit"
                onClick={pickFile}
                disabled={uploading}
                startIcon={uploadIcon}
              >
                {t('uploadOther')}
              </Button>
              <Button
                variant="contained"
                endIcon={<ArrowForwardIcon />}
                onClick={onContinue}
                disabled={uploading}
              >
                {t('continuePreview')}
              </Button>
            </Stack>
          }
        >
          {warnings > 0 ? t('validationValidWithWarnings') : t('validationValid')}
        </Alert>
      ) : (
        <Alert
          severity="error"
          sx={ALERT_SX}
          action={
            <Button
              variant="contained"
              color="error"
              startIcon={uploadIcon ?? <UploadFileIcon />}
              onClick={pickFile}
              disabled={uploading}
            >
              {t('uploadFixed')}
            </Button>
          }
        >
          {t('validationInvalid')}
        </Alert>
      )}

      <Box>
        <Typography variant="h6" gutterBottom>
          {t('summaryTitle')}
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          {t('summaryHint')}
        </Typography>
        <ValidationSummary byCheck={byCheck} selectedCheck={check} onSelect={setCheck} />
      </Box>

      {errors + warnings > 0 ? (
        <Stack spacing={1.5}>
          <Stack
            direction="row"
            spacing={2}
            sx={{ alignItems: 'center', justifyContent: 'space-between' }}
          >
            <Typography variant="body2" color="text.secondary">
              {check ? t('filterActive', { check: messages.checks[check] }) : ''}
            </Typography>
            <Stack direction="row" spacing={1}>
              {check && <Button onClick={() => setCheck(null)}>{t('showAll')}</Button>}
              <Button
                variant="outlined"
                startIcon={<DownloadIcon />}
                onClick={downloadReport}
                disabled={progress !== null}
              >
                {progress
                  ? t('reportPreparing', { done: progress.done, total: progress.total })
                  : t('downloadReport')}
              </Button>
            </Stack>
          </Stack>
          {reportError && <Alert severity="error">{errorMessage(reportError)}</Alert>}
          {/* A new key per filter starts the grid again on its first page. */}
          <Suspense fallback={<LinearProgress />}>
            <IssuesGrid
              key={check ?? 'all'}
              jobId={job.id}
              check={check}
              onOpenIssue={setOpenIssue}
            />
          </Suspense>
          {openIssue && (
            <Suspense fallback={null}>
              <IssuePreviewPanel
                issue={openIssue}
                file={file}
                jobId={job.id}
                onClose={() => setOpenIssue(null)}
              />
            </Suspense>
          )}
        </Stack>
      ) : (
        <Typography color="text.secondary">{t('noIssues')}</Typography>
      )}
    </Stack>
  )
}
