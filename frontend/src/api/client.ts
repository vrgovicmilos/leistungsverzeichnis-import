import type {
  CatalogSnapshot,
  ImportJob,
  IssuePage,
  IssueQuery,
  Params,
  TenantId,
} from './types.ts'

/**
 * Every failed request, read from the RFC 9457 problem body. A request that never got an answer
 * has code NETWORK_ERROR; an answer without a problem body has code UNEXPECTED_RESPONSE.
 */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly params: Params
  readonly detail?: string
  readonly title?: string

  constructor(status: number, code: string, params: Params = {}, detail?: string, title?: string) {
    super(detail ?? title ?? code)
    this.status = status
    this.code = code
    this.params = params
    this.detail = detail
    this.title = title
  }
}

/** Any thrown value as the code and params the messages need. */
export function toErrorLike(e: unknown): {
  code: string
  params: Params
  detail?: string
  title?: string
} {
  if (e instanceof ApiError) {
    return { code: e.code, params: e.params, detail: e.detail, title: e.title }
  }
  return { code: 'UNEXPECTED_RESPONSE', params: {} }
}

export interface DownloadedFile {
  blob: Blob
  fileName: string
}

export interface Api {
  upload(file: File): Promise<ImportJob>
  getJob(id: string): Promise<ImportJob>
  getIssues(id: string, query: IssueQuery): Promise<IssuePage>
  commit(id: string, confirmRemovals: boolean): Promise<ImportJob>
  getCatalog(): Promise<CatalogSnapshot>
  downloadExport(): Promise<DownloadedFile>
}

export const EXPORT_FALLBACK_NAME = 'leistungsverzeichnis.xlsx'

export function createApi(tenant: TenantId): Api {
  async function send(path: string, init: RequestInit = {}): Promise<Response> {
    const headers = new Headers(init.headers)
    headers.set('X-Tenant-Id', String(tenant))
    let response: Response
    try {
      response = await fetch(path, { ...init, headers })
    } catch {
      throw new ApiError(0, 'NETWORK_ERROR')
    }
    if (!response.ok) {
      throw await toApiError(response)
    }
    return response
  }

  async function json<T>(path: string, init?: RequestInit): Promise<T> {
    const response = await send(path, init)
    try {
      return (await response.json()) as T
    } catch {
      throw new ApiError(response.status, 'UNEXPECTED_RESPONSE')
    }
  }

  return {
    upload(file) {
      const body = new FormData()
      body.append('file', file, file.name)
      return json<ImportJob>('/api/imports', { method: 'POST', body })
    },
    getJob(id) {
      return json<ImportJob>(`/api/imports/${encodeURIComponent(id)}`)
    },
    getIssues(id, query) {
      const params = new URLSearchParams({ page: String(query.page), size: String(query.size) })
      if (query.check) params.set('check', query.check)
      if (query.severity) params.set('severity', query.severity)
      return json<IssuePage>(`/api/imports/${encodeURIComponent(id)}/issues?${params}`)
    },
    commit(id, confirmRemovals) {
      return json<ImportJob>(`/api/imports/${encodeURIComponent(id)}/commit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ confirmRemovals }),
      })
    },
    getCatalog() {
      return json<CatalogSnapshot>('/api/catalog')
    },
    async downloadExport() {
      const response = await send('/api/catalog/export.xlsx')
      const fileName =
        fileNameFromDisposition(response.headers.get('Content-Disposition')) ?? EXPORT_FALLBACK_NAME
      return { blob: await response.blob(), fileName }
    },
  }
}

async function toApiError(response: Response): Promise<ApiError> {
  try {
    const problem = (await response.json()) as {
      code?: unknown
      params?: unknown
      detail?: unknown
      title?: unknown
    }
    if (typeof problem.code === 'string') {
      return new ApiError(
        response.status,
        problem.code,
        isParams(problem.params) ? problem.params : {},
        typeof problem.detail === 'string' ? problem.detail : undefined,
        typeof problem.title === 'string' ? problem.title : undefined,
      )
    }
  } catch {
    // Not a JSON body; falls through to UNEXPECTED_RESPONSE.
  }
  return new ApiError(response.status, 'UNEXPECTED_RESPONSE')
}

function isParams(value: unknown): value is Params {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

/** The file name from `attachment; filename="x.xlsx"` or `filename*=UTF-8''x.xlsx`. */
export function fileNameFromDisposition(header: string | null): string | null {
  if (!header) return null
  const encoded = /filename\*\s*=\s*(?:UTF-8'')?([^;]+)/i.exec(header)
  if (encoded) {
    try {
      return decodeURIComponent(encoded[1].trim().replace(/^"|"$/g, ''))
    } catch {
      // Fall back to the plain filename parameter.
    }
  }
  const plain = /filename\s*=\s*("([^"]*)"|[^;]+)/i.exec(header)
  if (!plain) return null
  return (plain[2] ?? plain[1]).trim()
}

/** Saves a blob through a temporary object URL, since the request needed a custom header. */
export function downloadBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = fileName
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  URL.revokeObjectURL(url)
}
