import { api } from './api'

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

export function submitApplication(details: ApplicationDetails): Promise<Application> {
  return api.post<Application>('/applications', details)
}

export function uploadDocument(
  applicationId: number,
  docType: string,
  file: File,
): Promise<UploadedDocument> {
  const form = new FormData()
  form.append('docType', docType)
  form.append('file', file)
  return api.post<UploadedDocument>(`/applications/${applicationId}/documents`, form)
}

export function listDocuments(applicationId: number): Promise<UploadedDocument[]> {
  return api.get<UploadedDocument[]>(`/applications/${applicationId}/documents`)
}

export function listApplications(): Promise<Application[]> {
  return api.get<Application[]>('/applications')
}

export function getDocumentFile(applicationId: number, docId: number): Promise<Blob> {
  return api.blob(`/applications/${applicationId}/documents/${docId}/file`)
}

export function reviewDocument(
  applicationId: number,
  docId: number,
  status: 'VERIFIED' | 'REJECTED',
  reason: string,
): Promise<UploadedDocument> {
  return api.post<UploadedDocument>(`/applications/${applicationId}/documents/${docId}/verify`, {
    status,
    reason,
  })
}

export function getMyApplication(): Promise<Application | null> {
  return api.get<Application | null>('/applications/mine')
}