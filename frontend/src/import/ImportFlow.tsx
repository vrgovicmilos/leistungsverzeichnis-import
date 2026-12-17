import { Paper } from '@mui/material'
import { useReducer } from 'react'
import { createPortal } from 'react-dom'
import { toErrorLike } from '../api/client.ts'
import { useApi } from '../app/ApiContext.tsx'
import { CommitStep } from './CommitStep.tsx'
import { FlowStepper } from './FlowStepper.tsx'
import { importReducer, initialImportState, STEPS } from './importReducer.ts'
import { PreviewStep } from './PreviewStep.tsx'
import { UploadStep } from './UploadStep.tsx'
import { ValidationStep } from './ValidationStep.tsx'

/**
 * Upload → Validation → Preview → Import, for the tenant of the surrounding ApiContext. The
 * stepper is rendered into `stepperSlot` (the sticky page header) when one is given, else above
 * the step; `null` means the slot is not mounted yet.
 */
export function ImportFlow({
  onOpenCatalog,
  stepperSlot,
}: {
  onOpenCatalog(): void
  stepperSlot?: HTMLElement | null
}) {
  const api = useApi()
  const [state, dispatch] = useReducer(importReducer, initialImportState)
  const { step, job } = state

  async function upload(file: File) {
    dispatch({ type: 'uploadStarted', file })
    try {
      dispatch({ type: 'uploadSucceeded', job: await api.upload(file), file })
    } catch (e) {
      dispatch({ type: 'uploadFailed', error: toErrorLike(e) })
    }
  }

  /** A file picked on the Validation step: the current result stays until the new one is in. */
  async function reupload(file: File) {
    dispatch({ type: 'reuploadStarted' })
    try {
      dispatch({ type: 'uploadSucceeded', job: await api.upload(file), file })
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
    } catch (e) {
      dispatch({ type: 'commitFailed', error: toErrorLike(e) })
    }
  }

  const committed = job?.status === 'COMMITTED'
  const activeStep = committed ? STEPS.length : STEPS.indexOf(step)
  const stepper = (
    <FlowStepper
      activeStep={activeStep}
      fileName={state.file?.name ?? job?.fileName ?? null}
      job={job}
    />
  )

  return (
    <>
      {stepperSlot === undefined ? stepper : stepperSlot && createPortal(stepper, stepperSlot)}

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
            key={job.id}
            job={job}
            file={state.file}
            upload={{ uploading: state.uploading, error: state.uploadError }}
            onContinue={() => dispatch({ type: 'continueToPreview' })}
            onUpload={reupload}
            onReject={(error) => dispatch({ type: 'fileRejected', error })}
          />
        )}
        {step === 'preview' && job?.preview && (
          <PreviewStep
            preview={job.preview}
            file={state.file}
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
              onOpenCatalog,
              onStartOver: () => dispatch({ type: 'reset' }),
              onRetry: commit,
              onBackToPreview: () => dispatch({ type: 'backToPreview' }),
            }}
          />
        )}
      </Paper>
    </>
  )
}
