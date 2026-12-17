import { Alert, Button, Paper, Snackbar, Step, StepLabel, Stepper } from '@mui/material'
import { useReducer, useState } from 'react'
import { toErrorLike } from '../api/client.ts'
import { useApi } from '../app/ApiContext.tsx'
import type { UiKey } from '../i18n/en.ts'
import { useI18n } from '../i18n/context.ts'
import { CommitStep } from './CommitStep.tsx'
import { importReducer, initialImportState, STEPS } from './importReducer.ts'
import type { Step as FlowStep } from './importReducer.ts'
import { PreviewStep } from './PreviewStep.tsx'
import { UploadStep } from './UploadStep.tsx'
import { ValidationStep } from './ValidationStep.tsx'

const STEP_LABELS: Record<FlowStep, UiKey> = {
  upload: 'stepUpload',
  validation: 'stepValidation',
  preview: 'stepPreview',
  import: 'stepImport',
}

/** Upload → Validation → Preview → Import, for the tenant of the surrounding ApiContext. */
export function ImportFlow({ onOpenCatalog }: { onOpenCatalog(): void }) {
  const api = useApi()
  const { t } = useI18n()
  const [state, dispatch] = useReducer(importReducer, initialImportState)
  const [toast, setToast] = useState(false)
  const { step, job } = state

  async function upload(file: File) {
    dispatch({ type: 'uploadStarted', file })
    try {
      dispatch({ type: 'uploadSucceeded', job: await api.upload(file) })
    } catch (e) {
      dispatch({ type: 'uploadFailed', error: toErrorLike(e) })
    }
  }

  async function commit() {
    if (!job?.preview) return
    dispatch({ type: 'commitStarted' })
    try {
      const confirm = job.preview.hasRemovals && state.confirmedRemovals
      dispatch({ type: 'commitSucceeded', job: await api.commit(job.id, confirm) })
      setToast(true)
    } catch (e) {
      dispatch({ type: 'commitFailed', error: toErrorLike(e) })
    }
  }

  function openCatalog() {
    setToast(false)
    onOpenCatalog()
  }

  const committed = job?.status === 'COMMITTED'
  const activeStep = committed ? STEPS.length : STEPS.indexOf(step)

  return (
    <>
      <Stepper activeStep={activeStep} sx={{ mb: 3 }}>
        {STEPS.map((s) => (
          <Step key={s}>
            <StepLabel>{t(STEP_LABELS[s])}</StepLabel>
          </Step>
        ))}
      </Stepper>

      <Paper sx={{ p: { xs: 2, md: 4 } }}>
        {step === 'upload' && (
          <UploadStep
            uploading={state.uploading}
            fileName={state.file?.name ?? null}
            error={state.uploadError}
            onAccept={upload}
            onReject={(error) => dispatch({ type: 'fileRejected', error })}
          />
        )}
        {step === 'validation' && job && (
          <ValidationStep
            job={job}
            file={state.file}
            onContinue={() => dispatch({ type: 'continueToPreview' })}
            onUploadAgain={() => dispatch({ type: 'reset' })}
          />
        )}
        {step === 'preview' && job?.preview && (
          <PreviewStep
            preview={job.preview}
            confirmed={state.confirmedRemovals}
            onConfirm={(confirmed) => dispatch({ type: 'confirmRemovals', confirmed })}
            onBack={() => dispatch({ type: 'backToValidation' })}
            onImport={commit}
            onStartOver={() => dispatch({ type: 'reset' })}
          />
        )}
        {step === 'import' && job && (
          <CommitStep
            job={job}
            committing={state.committing}
            error={state.commitError}
            actions={{
              onValidateAgain: () => state.file && upload(state.file),
              onOpenCatalog: openCatalog,
              onStartOver: () => dispatch({ type: 'reset' }),
              onRetry: commit,
              onBackToPreview: () => dispatch({ type: 'backToPreview' }),
            }}
          />
        )}
      </Paper>

      <Snackbar
        open={toast}
        autoHideDuration={8000}
        onClose={() => setToast(false)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert
          severity="success"
          variant="filled"
          onClose={() => setToast(false)}
          action={
            <Button color="inherit" size="small" onClick={openCatalog}>
              {t('openCatalog')}
            </Button>
          }
        >
          {t('commitSuccess')}
        </Alert>
      </Snackbar>
    </>
  )
}
