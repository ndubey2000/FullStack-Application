const API_BASE_URL = (import.meta.env.VITE_API_URL ?? 'http://localhost:8080').replace(/\/$/, '')
const REFRESH_INTERVAL_MS = 10 * 60 * 1000 // 10 minutes

export type ApiEnvelope<T> = {
  success: boolean
  message?: string
  payload: T
  timestamp?: string
}

export type RefreshPayload = {
  accessToken: string
  institutionId?: number | null
  role?: string
}

export type SessionState = {
  accessToken: string
  institutionId: number | null
  role: string | null
}

export class ApiError extends Error {
  readonly status: number
  readonly code?: string
  readonly details?: unknown

  constructor(message: string, status: number, code?: string, details?: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }
}

export type RequestOptions = Omit<RequestInit, 'body' | 'method'> & {
  body?: unknown
  /** Skip 401 -> /auth/refresh retry (use for /auth/login, /auth/refresh, /auth/logout). */
  skipRefresh?: boolean
  /** Omit Authorization header (use for public or auth endpoints). */
  skipAuth?: boolean
  /** Return raw Response instead of parsing JSON/envelope. */
  raw?: boolean
}

type SessionListeners = {
  onChange?: (session: SessionState) => void
  onExpired?: () => void
}

class AuthSessionStore {
  private state: SessionState = {
    accessToken: '',
    institutionId: null,
    role: null,
  }
  private refreshPromise: Promise<string | null> | null = null
  private timerId: number | null = null
  private listeners: SessionListeners = {}

  configure(listeners: SessionListeners): void {
    this.listeners = listeners
  }

  get(): SessionState {
    return { ...this.state }
  }

  set(next: Partial<SessionState>): void {
    this.state = {
      accessToken: next.accessToken ?? this.state.accessToken,
      institutionId: next.institutionId !== undefined ? next.institutionId : this.state.institutionId,
      role: next.role !== undefined ? next.role : this.state.role,
    }
    this.listeners.onChange?.(this.get())
    this.startRefreshLoop()
  }

  clear(notifyExpired = false): void {
    this.stopRefreshLoop()
    this.state = { accessToken: '', institutionId: null, role: null }
    this.listeners.onChange?.(this.get())
    if (notifyExpired) {
      this.listeners.onExpired?.()
    }
  }

  startRefreshLoop(): void {
    this.stopRefreshLoop()
    if (typeof window === 'undefined') return

    this.timerId = window.setInterval(() => {
      if (document.visibilityState === 'hidden') return
      if (!this.state.accessToken) return
      void this.refresh()
    }, REFRESH_INTERVAL_MS)
  }

  stopRefreshLoop(): void {
    if (this.timerId !== null && typeof window !== 'undefined') {
      window.clearInterval(this.timerId)
      this.timerId = null
    }
  }

  async refresh(): Promise<string | null> {
    if (this.refreshPromise) return this.refreshPromise

    this.refreshPromise = (async () => {
      try {
        const res = await fetch(`${API_BASE_URL}/api/v1/auth/refresh`, {
          method: 'POST',
          credentials: 'include',
          headers: { Accept: 'application/json' },
        })

        if (!res.ok) {
          this.clear(true)
          return null
        }

        const json = (await res.json().catch(() => null)) as ApiEnvelope<RefreshPayload> | null
        const nextToken = json?.payload?.accessToken ?? ''
        if (!nextToken) {
          this.clear(true)
          return null
        }

        this.state = {
          accessToken: nextToken,
          institutionId: json?.payload?.institutionId ?? this.state.institutionId,
          role: json?.payload?.role ?? this.state.role,
        }
        this.listeners.onChange?.(this.get())
        return nextToken
      } catch {
        this.clear(true)
        return null
      } finally {
        this.refreshPromise = null
      }
    })()

    return this.refreshPromise
  }
}

export const sessionStore = new AuthSessionStore()

function isApiEnvelope<T>(value: unknown): value is ApiEnvelope<T> {
  return (
    typeof value === 'object' &&
    value !== null &&
    'success' in value &&
    typeof (value as ApiEnvelope<T>).success === 'boolean' &&
    'payload' in value
  )
}

function buildHeaders(body: unknown, existing?: HeadersInit, skipAuth?: boolean): Headers {
  const headers = new Headers(existing)
  const { accessToken } = sessionStore.get()

  if (!skipAuth && accessToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  }
  if (!headers.has('Accept')) {
    headers.set('Accept', 'application/json')
  }
  if (body !== undefined && !(body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  return headers
}

function serializeBody(body: unknown): BodyInit | undefined {
  if (body === undefined || body === null) return undefined
  if (body instanceof FormData || body instanceof Blob || body instanceof URLSearchParams || typeof body === 'string') {
    return body
  }
  return JSON.stringify(body)
}

async function toApiError(res: Response): Promise<ApiError> {
  const raw = await res.text().catch(() => '')
  let parsed: Record<string, unknown> | null = null
  if (raw) {
    try {
      parsed = JSON.parse(raw) as Record<string, unknown>
    } catch {
      parsed = null
    }
  }

  const message =
    (typeof parsed?.message === 'string' && parsed.message) ||
    (typeof parsed?.error === 'string' && parsed.error) ||
    `Request failed (${res.status})`
  const code = typeof parsed?.code === 'string' ? parsed.code : undefined

  return new ApiError(message, res.status, code, parsed ?? raw)
}

async function rawRequest(method: string, path: string, options: RequestOptions = {}): Promise<Response> {
  const url = `${API_BASE_URL}/api/v1${path.startsWith('/') ? path : `/${path}`}`

  const execute = async (): Promise<Response> => {
    try {
      return await fetch(url, {
        ...options,
        method,
        body: serializeBody(options.body),
        headers: buildHeaders(options.body, options.headers, options.skipAuth),
        credentials: 'include',
      })
    } catch (err) {
      throw new ApiError('Cannot reach the server. Is the backend running?', 0, 'NETWORK_ERROR', err)
    }
  }

  let res = await execute()

  const hadToken = Boolean(sessionStore.get().accessToken)
  if (res.status === 401 && !options.skipRefresh && hadToken) {
    const nextToken = await sessionStore.refresh()
    if (nextToken) {
      res = await execute()
    }
  }

  if (!res.ok) {
    throw await toApiError(res)
  }

  return res
}

export async function requestJson<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
  const res = await rawRequest(method, path, options)
  if (res.status === 204) return undefined as T

  const text = await res.text()
  if (!text) return undefined as T

  const parsed: unknown = JSON.parse(text)
  if (isApiEnvelope<T>(parsed)) {
    return parsed.payload
  }
  return parsed as T
}

export const api = {
  get: <T>(path: string, options?: RequestOptions) => requestJson<T>('GET', path, options),
  post: <T>(path: string, body?: unknown, options?: RequestOptions) =>
    requestJson<T>('POST', path, { ...options, body }),
  put: <T>(path: string, body?: unknown, options?: RequestOptions) =>
    requestJson<T>('PUT', path, { ...options, body }),
  patch: <T>(path: string, body?: unknown, options?: RequestOptions) =>
    requestJson<T>('PATCH', path, { ...options, body }),
  delete: <T>(path: string, options?: RequestOptions) => requestJson<T>('DELETE', path, options),
  blob: async (path: string, options?: RequestOptions): Promise<Blob> => {
    const res = await rawRequest('GET', path, { ...options, raw: true })
    return res.blob()
  },
}