const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'
const REFRESH_INTERVAL_MS = 10 * 60 * 1000 // 10 minutes

export type ApiEnvelope<T> = {
  success: boolean
  message?: string
  payload: T
  timestamp?: string
}

export type SessionMeta = {
  role: string
  institutionId: number | null
}

type RequestOptions = Omit<RequestInit, 'body'> & {
  body?: unknown
  /** Skip automatic refresh-on-401 (used by /auth/login, /auth/refresh, /auth/logout). */
  skipAuthRefresh?: boolean
  /** Omit Authorization header (used by /auth/login, /auth/refresh). */
  skipAuthHeader?: boolean
}

let accessToken = ''
let currentInstitutionId: number | null = null
let refreshPromise: Promise<string | null> | null = null
let refreshTimerId: number | null = null
let onSessionExpired: (() => void) | null = null

export function setSessionExpiredHandler(handler: (() => void) | null): void {
  onSessionExpired = handler
}

export function getAccessToken(): string {
  return accessToken
}

export function getCurrentInstitutionId(): number | null {
  return currentInstitutionId
}

export function setSession(token: string, institutionId: number | null = null): void {
  accessToken = token
  currentInstitutionId = institutionId
}

export function stopAutoRefresh(): void {
  if (refreshTimerId !== null) {
    window.clearInterval(refreshTimerId)
    refreshTimerId = null
  }
}

export function clearSession(): void {
  stopAutoRefresh()
  accessToken = ''
  currentInstitutionId = null
}

/** Starts a 10-minute background refresh loop using the HttpOnly refresh cookie. */
export function startAutoRefresh(): void {
  stopAutoRefresh()

  refreshTimerId = window.setInterval(() => {
    void refreshAccessToken()
  }, REFRESH_INTERVAL_MS)
}

function buildHeaders(
  body: unknown,
  existing?: HeadersInit,
  skipAuthHeader?: boolean,
): Headers {
  const headers = new Headers(existing)

  if (!skipAuthHeader && accessToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  }

  if (body !== undefined && !(body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  return headers
}

function serializeBody(body: unknown): BodyInit | undefined {
  if (body === undefined || body === null) return undefined
  if (body instanceof FormData || body instanceof Blob || typeof body === 'string') {
    return body
  }
  return JSON.stringify(body)
}

async function performFetch(path: string, options: RequestOptions): Promise<Response> {
  const headers = buildHeaders(options.body, options.headers, options.skipAuthHeader)
  const serialized = serializeBody(options.body)

  try {
    return await fetch(`${API_URL}/api/v1${path}`, {
      ...options,
      body: serialized,
      headers,
      credentials: 'include', // Sends/receives HttpOnly refresh_token cookie on /api/v1/auth
    })
  } catch {
    throw new Error('Cannot reach the server. Is the backend running?')
  }
}

async function refreshAccessToken(): Promise<string | null> {
  if (refreshPromise) return refreshPromise

  refreshPromise = (async () => {
    try {
      const response = await performFetch('/auth/refresh', {
        method: 'POST',
        skipAuthRefresh: true,
        skipAuthHeader: true,
      })

      if (!response.ok) {
        clearSession()
        onSessionExpired?.()
        return null
      }

      const data = (await response.json().catch(() => null)) as ApiEnvelope<{
        accessToken: string
        institutionId?: number | null
      }> | null

      const nextToken = data?.payload?.accessToken ?? ''
      if (!nextToken) {
        clearSession()
        onSessionExpired?.()
        return null
      }

      accessToken = nextToken
      currentInstitutionId = data?.payload?.institutionId ?? currentInstitutionId
      return nextToken
    } catch {
      clearSession()
      onSessionExpired?.()
      return null
    } finally {
      refreshPromise = null
    }
  })()

  return refreshPromise
}

async function extractErrorMessage(response: Response): Promise<string> {
  const body = await response.json().catch(() => null)
  return body?.message ?? body?.error ?? `Request failed (${response.status})`
}

/** Raw response transport (for blobs, downloads, or custom status checks). */
export async function sendRaw(path: string, options: RequestOptions = {}): Promise<Response> {
  let response = await performFetch(path, options)

  if (response.status === 401 && !options.skipAuthRefresh) {
    const nextToken = await refreshAccessToken()
    if (nextToken) {
      response = await performFetch(path, options)
    }
  }

  if (!response.ok) {
    throw new Error(await extractErrorMessage(response))
  }

  return response
}

/** Unwraps the backend ApiResponse envelope and returns `payload`. */
export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await sendRaw(path, options)

  if (response.status === 204) return undefined as T

  const text = await response.text()
  if (!text) return undefined as T

  const parsed = JSON.parse(text) as ApiEnvelope<T> | T
  if (parsed && typeof parsed === 'object' && 'payload' in parsed) {
    return (parsed as ApiEnvelope<T>).payload
  }

  return parsed as T
}

export const api = {
  get: <T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'GET' }),

  post: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'POST', body }),

  put: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'PUT', body }),

  patch: <T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'PATCH', body }),

  delete: <T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>) =>
    request<T>(path, { ...options, method: 'DELETE' }),

  blob: async (path: string, options?: Omit<RequestOptions, 'method' | 'body'>): Promise<Blob> => {
    const res = await sendRaw(path, { ...options, method: 'GET' })
    return res.blob()
  },
}