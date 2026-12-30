import { api, ApiError } from './api'

export type DocumentReviewStatus = 'VERIFIED' | 'REJECTED'
export type DocumentStatus = 'PENDING' | DocumentReviewStatus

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
  status: DocumentStatus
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

export type ReviewDocumentPayload = {
  status: DocumentReviewStatus
  reason?: string | null
}

function assertPositiveId(id: number, label: string): number {
  if (!Number.isInteger(id) || id <= 0) {
    throw new Error(`${label} must be a positive integer.`)
  }
  return id
}

function parsePositiveId(value: unknown, label: string): number {
  if (typeof value === 'number') {
    return assertPositiveId(value, label)
  }
  if (typeof value === 'string' && value.trim() !== '') {
    return assertPositiveId(Number(value), label)
  }
  throw new Error(`${label} must be a positive integer.`)
}

function normalizeDetails(details: ApplicationDetails): ApplicationDetails {
  const name = details.name.trim()
  const dob = details.dob.trim()
  const mobile = details.mobile.trim()
  const email = details.email.trim().toLowerCase()
  const cetRollNo = details.cetRollNo.trim().toUpperCase()
  const category = details.category.trim().toUpperCase()

  if (!name) throw new Error('Applicant name is required.')
  if (!dob) throw new Error('Date of birth is required.')
  if (!mobile) throw new Error('Mobile number is required.')
  if (!email) throw new Error('Email is required.')
  if (!cetRollNo) throw new Error('CET roll number is required.')
  if (!category) throw new Error('Category is required.')

  return { name, dob, mobile, email, cetRollNo, category }
}

function normalizeDocument(raw: Record<string, unknown>): UploadedDocument {
  const rawStatus = typeof raw.status === 'string' ? raw.status.trim().toUpperCase() : 'PENDING'
  const status: DocumentStatus =
    rawStatus === 'VERIFIED' || rawStatus === 'REJECTED' ? rawStatus : 'PENDING'

  const rawId = raw.docId ?? raw.id ?? raw.documentId

  return {
    docId: parsePositiveId(rawId, 'Document ID'),
    docType: typeof raw.docType === 'string' ? raw.docType.trim() : '',
    status,
    rejectionReason: typeof raw.rejectionReason === 'string' ? raw.rejectionReason : null,
  }
}

function normalizeDocumentList(raw: unknown): UploadedDocument[] {
  if (!Array.isArray(raw)) return []
  return raw
    .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
    .map(normalizeDocument)
}

export function submitApplication(details: ApplicationDetails): Promise<Application> {
  return api.post<Application>('/applications', normalizeDetails(details))
}

export function uploadDocument(
  applicationId: number,
  docType: string,
  file: File,
): Promise<UploadedDocument> {
  const appId = assertPositiveId(applicationId, 'Application ID')
  const cleanType = docType.trim()
  if (!cleanType) throw new Error('Document type is required.')
  if (!(file instanceof File) || file.size === 0) {
    throw new Error('Please choose a non-empty file to upload.')
  }

  const form = new FormData()
  form.append('docType', cleanType)
  form.append('file', file)

  return api
    .post<Record<string, unknown>>(`/applications/${appId}/documents`, form)
    .then(normalizeDocument)
}

export function listDocuments(applicationId: number): Promise<UploadedDocument[]> {
  const appId = assertPositiveId(applicationId, 'Application ID')
  return api.get<unknown>(`/applications/${appId}/documents`).then(normalizeDocumentList)
}

export async function listApplications(): Promise<Application[]> {
  const data = await api.get<unknown>('/applications')
  return Array.isArray(data) ? (data as Application[]) : []
}

export function getDocumentFile(applicationId: number, docId: number): Promise<Blob> {
  const appId = assertPositiveId(applicationId, 'Application ID')
  const documentId = assertPositiveId(docId, 'Document ID')
  return api.blob(`/applications/${appId}/documents/${documentId}/file`)
}

export function reviewDocument(
  applicationId: number,
  docId: number,
  review: ReviewDocumentPayload,
): Promise<UploadedDocument> {
  const appId = assertPositiveId(applicationId, 'Application ID')
  const documentId = assertPositiveId(docId, 'Document ID')
  const trimmedReason = review.reason?.trim() ?? ''

  if (review.status === 'REJECTED' && !trimmedReason) {
    throw new Error('A rejection reason is required when rejecting a document.')
  }

  const body: ReviewDocumentPayload =
    review.status === 'REJECTED'
      ? { status: 'REJECTED', reason: trimmedReason }
      : { status: 'VERIFIED' }

  return api
    .post<Record<string, unknown>>(
      `/applications/${appId}/documents/${documentId}/verify`,
      body,
    )
    .then(normalizeDocument)
}

export async function getMyApplication(): Promise<Application | null> {
  try {
    const app = await api.get<Application | null | undefined>('/applications/mine')
    return app ?? null
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) {
      return null
    }
    throw err
  }
}