import type { ImportJob } from '../api/types.ts'
import type { ErrorLike } from '../i18n/format.ts'

export type Step = 'upload' | 'validation' | 'preview' | 'import'
export const STEPS: readonly Step[] = ['upload', 'validation', 'preview', 'import']

/**
 * The import flow. `file` is kept until the flow is reset, so "Validate again" can upload it a
 * second time without asking the user for it.
 */
export interface ImportState {
  step: Step
  file: File | null
  job: ImportJob | null
  uploading: boolean
  uploadError: ErrorLike | null
  confirmedRemovals: boolean
  committing: boolean
  commitError: ErrorLike | null
}

export type ImportAction =
  | { type: 'fileRejected'; error: ErrorLike }
  | { type: 'uploadStarted'; file: File }
  | { type: 'uploadSucceeded'; job: ImportJob }
  | { type: 'uploadFailed'; error: ErrorLike }
  | { type: 'continueToPreview' }
  | { type: 'backToValidation' }
  | { type: 'confirmRemovals'; confirmed: boolean }
  | { type: 'commitStarted' }
  | { type: 'commitSucceeded'; job: ImportJob }
  | { type: 'commitFailed'; error: ErrorLike }
  | { type: 'backToPreview' }
  | { type: 'reset' }

export const initialImportState: ImportState = {
  step: 'upload',
  file: null,
  job: null,
  uploading: false,
  uploadError: null,
  confirmedRemovals: false,
  committing: false,
  commitError: null,
}

export function importReducer(state: ImportState, action: ImportAction): ImportState {
  switch (action.type) {
    case 'fileRejected':
      return { ...state, step: 'upload', uploadError: action.error }
    case 'uploadStarted':
      return {
        ...initialImportState,
        step: 'upload',
        file: action.file,
        uploading: true,
      }
    case 'uploadSucceeded':
      return { ...state, step: 'validation', job: action.job, uploading: false }
    case 'uploadFailed':
      return { ...state, step: 'upload', uploading: false, uploadError: action.error }
    case 'continueToPreview':
      // Only a valid job has a preview; errors block the way to the import.
      return state.job?.status === 'VALID' && state.job.preview
        ? { ...state, step: 'preview' }
        : state
    case 'backToValidation':
      return { ...state, step: 'validation', confirmedRemovals: false }
    case 'confirmRemovals':
      return { ...state, confirmedRemovals: action.confirmed }
    case 'commitStarted':
      return { ...state, step: 'import', committing: true, commitError: null }
    case 'commitSucceeded':
      return { ...state, job: action.job, committing: false }
    case 'commitFailed':
      return { ...state, committing: false, commitError: action.error }
    case 'backToPreview':
      return { ...state, step: 'preview', commitError: null, confirmedRemovals: false }
    case 'reset':
      return initialImportState
  }
}
