const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

export type Application = {
  applicationId: number
  applicationNo: string
  applicantName: string
  category: string
  status: string
}

export type UploadedDocument = {
  docId: number
  docType: string
  status: 'PENDING' | 'VERIFIED' | 'REJECTED'
  rejectionReason: string | null
}

export type ApplicationDetails = {
  name: string
  dob: string
  mobile: string
  email: string
  cetRollNo: string
  category: string
}

// Kept in memory only, so refreshing the page logs the person out
let accessToken = ''

async function send(path: string, options: RequestInit = {}): Promise<Response> {
  const headers = new Headers(options.headers)
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`)

  let response: Response
  try {
    response = await fetch(`${API_URL}/api/v1${path}`, { ...options, headers })
  } catch {
    throw new Error('Cannot reach the server. Is the backend running?')
  }

  if (!response.ok) {
    const body = await response.json().catch(() => null)
    throw new Error(body?.message ?? body?.error ?? 'Something went wrong. Please try again')
  }
  return response
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await send(path, options)
  const body = await response.json()
  return body.payload
}

function postJson<T>(path: string, data: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data),
  })
}

export async function login(email: string, password: string): Promise<string> {
  accessToken = ''
  const result = await postJson<{ accessToken: string; role: string }>('/auth/login', { email, password })
  accessToken = result.accessToken
  return result.role
}

export function submitApplication(details: ApplicationDetails): Promise<Application> {
  return postJson<Application>('/applications', details)
}

export function uploadDocument(applicationId: number, docType: string, file: File): Promise<UploadedDocument> {
  const data = new FormData()
  data.append('docType', docType)
  data.append('file', file)
  return request<UploadedDocument>(`/applications/${applicationId}/documents`, { method: 'POST', body: data })
}

export function listDocuments(applicationId: number): Promise<UploadedDocument[]> {
  return request<UploadedDocument[]>(`/applications/${applicationId}/documents`)
}

export function listApplications(): Promise<Application[]> {
  return request<Application[]>('/applications')
}

export async function getDocumentFile(applicationId: number, docId: number): Promise<Blob> {
  const response = await send(`/applications/${applicationId}/documents/${docId}/file`)
  return response.blob()
}

export function reviewDocument(
  applicationId: number,
  docId: number,
  status: 'VERIFIED' | 'REJECTED',
  reason: string,
): Promise<UploadedDocument> {
  return postJson<UploadedDocument>(`/applications/${applicationId}/documents/${docId}/verify`, { status, reason })
}

export function getMyApplication(): Promise<Application | null> {
  return request<Application | null>('/applications/mine')
}