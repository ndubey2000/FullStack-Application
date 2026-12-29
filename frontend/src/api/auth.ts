import { api, clearSession, setSession } from './api'

export const USER_ROLES = [
  'APPLICANT',
  'PRINCIPAL',
  'ACCOUNTS',
  'OFFICE_STAFF',
  'ADMIN_STAFF',
  'SUPER_ADMIN',
  'STAFF_USER',
  'ADMISSIONS_IN_CHARGE',
] as const

export type UserRole = (typeof USER_ROLES)[number]

export type LoginPayload = {
  accessToken: string
  role: UserRole
  institutionId: number | null
}

/** Matches `com.admitflow.Security.Auth.DTO.SignUpDTO`. */
export type SignUpPayload = {
  institutionId: number
  email: string
  password: string
}

export type ChangePasswordPayload = {
  currentPassword: string
  newPassword: string
}

// --- Runtime validators ---

const EMAIL_REGEX = /^\S+@\S+\.\S+$/
const PASSWORD_MIN = 8
const PASSWORD_MAX = 15

export function isUserRole(value: unknown): value is UserRole {
  return typeof value === 'string' && (USER_ROLES as readonly string[]).includes(value)
}

function assertEmail(email: string): string {
  const clean = email.trim().toLowerCase()
  if (!EMAIL_REGEX.test(clean)) {
    throw new Error('Enter a valid email address.')
  }
  return clean
}

function assertPasswordRange(password: string, field = 'Password'): string {
  if (!password || !password.trim()) {
    throw new Error(`${field} is required.`)
  }
  if (password.length < PASSWORD_MIN || password.length > PASSWORD_MAX) {
    throw new Error(`${field} must be between ${PASSWORD_MIN} and ${PASSWORD_MAX} characters long.`)
  }
  return password
}

function assertPositiveId(id: number, label: string): number {
  if (!Number.isInteger(id) || id <= 0) {
    throw new Error(`${label} must be a positive integer.`)
  }
  return id
}

function assertRole(role: unknown): UserRole {
  if (!isUserRole(role)) {
    throw new Error(`Invalid or unrecognized role: ${String(role)}`)
  }
  return role
}

function validateSignUpPayload(data: SignUpPayload): SignUpPayload {
  return {
    institutionId: assertPositiveId(data.institutionId, 'Institution ID'),
    email: assertEmail(data.email),
    password: assertPasswordRange(data.password),
  }
}

function validateAuthPayload(raw: unknown): LoginPayload {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Invalid authentication response from server.')
  }

  const candidate = raw as Partial<LoginPayload>
  if (typeof candidate.accessToken !== 'string' || !candidate.accessToken.trim()) {
    throw new Error('Authentication response is missing an access token.')
  }

  const role = assertRole(candidate.role)
  const institutionId =
    candidate.institutionId === null || candidate.institutionId === undefined
      ? null
      : typeof candidate.institutionId === 'number' && Number.isInteger(candidate.institutionId)
        ? candidate.institutionId
        : null

  return {
    accessToken: candidate.accessToken,
    role,
    institutionId,
  }
}

// --- Auth API ---

export async function loginWithSession(email: string, password: string): Promise<LoginPayload> {
  const cleanEmail = assertEmail(email)
  if (!password || !password.trim()) {
    throw new Error('Password is required.')
  }

  clearSession()
  const raw = await api.post<unknown>(
    '/auth/login',
    { email: cleanEmail, password },
    { skipAuthRefresh: true, skipAuthHeader: true },
  )
  const session = validateAuthPayload(raw)
  setSession(session.accessToken, session.institutionId)
  return session
}

export async function login(email: string, password: string): Promise<UserRole> {
  const session = await loginWithSession(email, password)
  return session.role
}

export async function refresh(): Promise<LoginPayload> {
  const raw = await api.post<unknown>('/auth/refresh', undefined, {
    skipAuthRefresh: true,
    skipAuthHeader: true,
  })
  const session = validateAuthPayload(raw)
  setSession(session.accessToken, session.institutionId)
  return session
}

export async function logout(): Promise<void> {
  try {
    await api.post<void>('/auth/logout', undefined, { skipAuthRefresh: true })
  } finally {
    clearSession()
  }
}

export function registerStaff(data: SignUpPayload): Promise<string> {
  return api.post<string>('/auth/register/staff', validateSignUpPayload(data))
}

export function registerApplicant(data: SignUpPayload): Promise<string> {
  return api.post<string>('/auth/register/applicant', validateSignUpPayload(data))
}

export function changeUserRole(userId: number, role: UserRole): Promise<void> {
  const id = assertPositiveId(userId, 'User ID')
  const validRole = assertRole(role)
  return api.patch<void>(`/auth/${id}/role`, { role: validRole })
}

export function changePassword(userId: number, data: ChangePasswordPayload): Promise<void> {
  const id = assertPositiveId(userId, 'User ID')
  if (!data.currentPassword || !data.currentPassword.trim()) {
    throw new Error('Current password is required.')
  }
  const newPassword = assertPasswordRange(data.newPassword, 'New password')
  if (data.currentPassword === newPassword) {
    throw new Error('New password must be different from your current password.')
  }

  return api.patch<void>(`/auth/${id}/password`, {
    currentPassword: data.currentPassword,
    newPassword,
  })
}