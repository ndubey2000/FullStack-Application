import { api } from './api'

export type Institution = {
  id: number
  code: string
  name: string
  status?: string
  active?: boolean
}

export function listInstitutions(): Promise<Institution[]> {
  return api.get<Institution[]>('/institution')
}

export function createInstitution(code: string, name: string): Promise<Institution> {
  return api.post<Institution>('/institution', { code, name })
}

export function updateInstitution(
  id: number,
  data: { code: string; name: string; status?: string },
): Promise<Institution> {
  return api.put<Institution>(`/institution/${id}`, data)
}

export function updateInstitutionStatus(id: number, status: string): Promise<void> {
  const params = new URLSearchParams({ status })
  return api.patch<void>(`/institution/${id}/status?${params.toString()}`)
}

export function deactivateInstitution(id: number): Promise<void> {
  return api.delete<void>(`/institution/${id}`)
}