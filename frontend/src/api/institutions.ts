import { api } from './api'

export const INSTITUTION_STATUSES = ['ACTIVE', 'INACTIVE', 'SUSPENDED'] as const
export type InstitutionStatus = (typeof INSTITUTION_STATUSES)[number]

export type Institution = {
  institutionId: number
  code: string
  name: string
  status?: InstitutionStatus | string
  active?: boolean
}

export type CreateInstitutionPayload = {
  code: string
  name: string
}

export type UpdateInstitutionPayload = {
  code: string
  name: string
  status?: InstitutionStatus | string
}

function assertPositiveId(id: number, label = 'Institution ID'): number {
  if (!Number.isInteger(id) || id <= 0) {
    throw new Error(`${label} must be a positive integer.`)
  }
  return id
}

function normalizeCode(code: string): string {
  const clean = code.trim().toUpperCase()
  if (!clean) {
    throw new Error('Institution code is required.')
  }
  return clean
}

function normalizeName(name: string): string {
  const clean = name.trim()
  if (!clean) {
    throw new Error('Institution name is required.')
  }
  return clean
}

function normalizeInstitution(raw: Record<string, unknown>): Institution {
  const rawId = raw.institutionId ?? raw.id
  const institutionId =
    typeof rawId === 'number' && Number.isInteger(rawId) && rawId > 0
      ? rawId
      : assertPositiveId(Number(rawId))

  return {
    institutionId,
    code: typeof raw.code === 'string' ? raw.code : '',
    name: typeof raw.name === 'string' ? raw.name : '',
    status: typeof raw.status === 'string' ? raw.status : undefined,
    active: typeof raw.active === 'boolean' ? raw.active : undefined,
  }
}

function normalizeInstitutionList(raw: unknown): Institution[] {
  if (!Array.isArray(raw)) return []
  return raw
    .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
    .map(normalizeInstitution)
}

export function listInstitutions(): Promise<Institution[]> {
  return api.get<unknown>('/institution').then(normalizeInstitutionList)
}

export async function createInstitution(data: CreateInstitutionPayload): Promise<Institution> {
  const payload: CreateInstitutionPayload = {
    code: normalizeCode(data.code),
    name: normalizeName(data.name),
  }
  const raw = await api.post<Record<string, unknown>>('/institution', payload)
  return normalizeInstitution(raw)
}

export async function updateInstitution(
  institutionId: number,
  data: UpdateInstitutionPayload,
): Promise<Institution> {
  const id = assertPositiveId(institutionId)
  const payload: UpdateInstitutionPayload = {
    code: normalizeCode(data.code),
    name: normalizeName(data.name),
    ...(data.status ? { status: data.status.trim().toUpperCase() } : {}),
  }
  const raw = await api.put<Record<string, unknown>>(`/institution/${id}`, payload)
  return normalizeInstitution(raw)
}

export function updateInstitutionStatus(
  institutionId: number,
  status: InstitutionStatus | string,
): Promise<void> {
  const id = assertPositiveId(institutionId)
  const cleanStatus = status.trim().toUpperCase()
  if (!cleanStatus) {
    throw new Error('Institution status is required.')
  }

  const query = new URLSearchParams({ status: cleanStatus }).toString()
  return api.patch<void>(`/institution/${id}/status?${query}`)
}

export function deactivateInstitution(institutionId: number): Promise<void> {
  const id = assertPositiveId(institutionId)
  return api.delete<void>(`/institution/${id}`)
}