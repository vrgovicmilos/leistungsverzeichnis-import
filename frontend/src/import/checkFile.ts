import type { ErrorLike } from '../i18n/format.ts'

/** The backend's upload limit (spring.servlet.multipart.max-file-size), checked before upload. */
export const MAX_UPLOAD_BYTES = 5 * 1024 * 1024

/**
 * Why a file must not be uploaded, or null when it may. Checked in the browser because the server
 * answers an oversized upload by closing the connection, which the browser reports as a network
 * error instead of FILE_TOO_LARGE.
 */
export function checkFile(file: File): ErrorLike | null {
  if (!file.name.toLowerCase().endsWith('.xlsx')) {
    return { code: 'CLIENT_FILE_NOT_XLSX', params: {} }
  }
  if (file.size > MAX_UPLOAD_BYTES) {
    return { code: 'CLIENT_FILE_TOO_LARGE', params: { maxBytes: MAX_UPLOAD_BYTES } }
  }
  return null
}

/** Passes a single acceptable file to `onAccept`, else the reason to `onReject`; none is a no-op. */
export function takeFile(
  files: FileList | null,
  onAccept: (file: File) => void,
  onReject: (error: ErrorLike) => void,
) {
  if (!files || files.length === 0) return
  if (files.length > 1) {
    onReject({ code: 'CLIENT_MULTIPLE_FILES', params: {} })
    return
  }
  const problem = checkFile(files[0])
  if (problem) onReject(problem)
  else onAccept(files[0])
}
