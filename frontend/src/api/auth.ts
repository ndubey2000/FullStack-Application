import { api, sessionStore, type RequestOptions } from './api'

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

export type InstitutionOption = {
  institutionId: number
  code: string
  name: string
}

export type SessionPayload = {
  accessToken: string
  role: UserRole
  institutionId: number | null
}

// Matches StaffRegisteredDTO(Long userId, String email, Role role, Instant createdAt)
export type StaffMember = {
  userId: number
  email: string
  role: UserRole
  createdAt: string
}

export type StaffListItem = StaffMember

export type LoginChallengePayload = {
  institutionSelectionRequired: true
  challengeToken: string
  institutions: InstitutionOption[]
}

export type LoginResult =
  | { status: 'authenticated'; session: SessionPayload }
  | { status: 'challenge'; challenge: LoginChallengePayload }

export type SignUpPayload = {
  institutionId: number
  email: string
  password: string
}

export type ChangePasswordPayload = {
  email?: string
  currentPassword?: string
  newPassword: string
}

const EMAIL_REGEX = /^\S+@\S+\.\S+$/
const PASSWORD_MIN = 8
const PASSWORD_MAX = 15

const AUTH_PUBLIC_OPTS: RequestOptions = {
  skipRefresh: true,
  skipAuth: true,
}

// --- Runtime validators ---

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

function assertNonEmptyString(value: unknown, message: string): string {
  if (typeof value !== 'string' || !value.trim()) {
    throw new Error(message)
  }
  return value.trim()
}

function normalizeInstitutionId(value: unknown): number | null {
  if (value === null || value === undefined) return null
  return typeof value === 'number' && Number.isInteger(value) ? value : null
}

function validateSignUpPayload(data: SignUpPayload): SignUpPayload {
  return {
    institutionId: assertPositiveId(data.institutionId, 'Institution ID'),
    email: assertEmail(data.email),
    password: assertPasswordRange(data.password),
  }
}

function validateInstitutionOptions(raw: unknown): InstitutionOption[] {
  if (!Array.isArray(raw)) return []
  return raw
    .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
    .map((item) => ({
      institutionId: assertPositiveId(Number(item.institutionId), 'Institution ID'),
      code: typeof item.code === 'string' ? item.code : '',
      name: typeof item.name === 'string' ? item.name : '',
    }))
}

function validateStaffMembers(raw: unknown): StaffMember[] {
  if (!Array.isArray(raw)) return []
  return raw
    .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
    .map((item) => ({
      userId: assertPositiveId(Number(item.userId), 'User ID'),
      email: typeof item.email === 'string' ? item.email : '',
      role: assertRole(item.role),
      createdAt: typeof item.createdAt === 'string' ? item.createdAt : '',
    }))
}

function validateSessionPayload(raw: unknown): SessionPayload {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Invalid authentication response from server.')
  }
  const candidate = raw as Record<string, unknown>
  const accessToken = assertNonEmptyString(
    candidate.accessToken,
    'Authentication response is missing an access token.',
  )
  return {
    accessToken,
    role: assertRole(candidate.role),
    institutionId: normalizeInstitutionId(candidate.institutionId),
  }
}

function parseLoginResult(raw: unknown): LoginResult {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Invalid authentication response from server.')
  }
  const candidate = raw as Record<string, unknown>

  if (candidate.institutionSelectionRequired === true) {
    const challengeToken = assertNonEmptyString(
      candidate.challengeToken,
      'Login challenge is missing a token.',
    )
    return {
      status: 'challenge',
      challenge: {
        institutionSelectionRequired: true,
        challengeToken,
        institutions: validateInstitutionOptions(candidate.institutions),
      },
    }
  }

  return {
    status: 'authenticated',
    session: validateSessionPayload(candidate),
  }
}

function commitSession(session: SessionPayload): SessionPayload {
  sessionStore.set({
    accessToken: session.accessToken,
    role: session.role,
    institutionId: session.institutionId,
  })
  sessionStore.startRefreshLoop()
  return session
}

// --- Auth API ---

export function fetchPublicInstitutions(): Promise<InstitutionOption[]> {
  return api.get<unknown>('/public/institutions', AUTH_PUBLIC_OPTS).then(validateInstitutionOptions)
}

export async function login(email: string, password: string): Promise<LoginResult> {
  const cleanEmail = assertEmail(email)
  if (!password || !password.trim()) {
    throw new Error('Password is required.')
  }

  sessionStore.clear(false)
  const raw = await api.post<unknown>('/auth/login', { email: cleanEmail, password }, AUTH_PUBLIC_OPTS)
  const result = parseLoginResult(raw)

  if (result.status === 'authenticated') {
    commitSession(result.session)
  }
  return result
}

export async function selectLoginInstitution(
  challengeToken: string,
  institutionId: number,
): Promise<SessionPayload> {
  const cleanToken = assertNonEmptyString(challengeToken, 'Challenge token is required.')
  const validInstitutionId = assertPositiveId(institutionId, 'Institution ID')

  const raw = await api.post<unknown>(
    '/auth/login/institution',
    { challengeToken: cleanToken, institutionId: validInstitutionId },
    AUTH_PUBLIC_OPTS,
  )
  return commitSession(validateSessionPayload(raw))
}

let inflightAuthRefresh: Promise<SessionPayload> | null = null

export async function refresh(): Promise<SessionPayload> {
  if (inflightAuthRefresh) return inflightAuthRefresh

  inflightAuthRefresh = (async () => {
    const raw = await api.post<unknown>('/auth/refresh', undefined, AUTH_PUBLIC_OPTS)
    return commitSession(validateSessionPayload(raw))
  })().finally(() => {
    inflightAuthRefresh = null
  })

  return inflightAuthRefresh
}

export async function logout(): Promise<void> {
  try {
    await api.post<void>('/auth/logout', undefined, { skipRefresh: true })
  } finally {
    sessionStore.clear(false)
  }
}

export function registerStaff(data: SignUpPayload): Promise<string> {
  return api.post<string>('/auth/register/staff', validateSignUpPayload(data))
}

export async function listStaffByInstitution(institutionId?: number): Promise<StaffMember[]> {
  const query =
    typeof institutionId === 'number' && Number.isInteger(institutionId) && institutionId > 0
      ? `?institutionId=${institutionId}`
      : ''
  const raw = await api.get<unknown>(`/auth/staff${query}`)
  return validateStaffMembers(raw)
}

export function registerApplicant(data: SignUpPayload): Promise<string> {
  return api.post<string>('/auth/register/applicant', validateSignUpPayload(data), AUTH_PUBLIC_OPTS)
}

export function changeUserRole(email: string, role: UserRole): Promise<void> {
  const cleanEmail = assertEmail(email)
  const validRole = assertRole(role)
  return api.patch<void>('/auth/role', { email: cleanEmail, role: validRole })
}

export function changePassword(data: ChangePasswordPayload): Promise<void> {
  const newPassword = assertPasswordRange(data.newPassword, 'New password')
  const payload: {
    email?: string
    currentPassword?: string
    newPassword: string
  } = { newPassword }

  if (data.email && data.email.trim()) {
    payload.email = assertEmail(data.email)
  } else {
    if (!data.currentPassword || !data.currentPassword.trim()) {
      throw new Error('Current password is required.')
    }
    if (data.currentPassword === newPassword) {
      throw new Error('New password must be different from your current password.')
    }
    payload.currentPassword = data.currentPassword
  }

  return api.patch<void>('/auth/password', payload)
}