import { USER_ROLES, type UserRole } from '../api/auth'

export type DashboardKey =
  | 'SUPER_ADMIN'
  | 'PRINCIPAL'
  | 'ADMISSIONS'
  | 'STAFF_REVIEW'
  | 'ACCOUNTS'
  | 'APPLICANT'

export const ROLE_TO_DASHBOARD: Record<UserRole, DashboardKey> = {
  SUPER_ADMIN: 'SUPER_ADMIN',
  PRINCIPAL: 'PRINCIPAL',
  ADMISSIONS_IN_CHARGE: 'ADMISSIONS',
  ADMIN_STAFF: 'ADMISSIONS',
  OFFICE_STAFF: 'STAFF_REVIEW',
  STAFF_USER: 'STAFF_REVIEW',
  ACCOUNTS: 'ACCOUNTS',
  APPLICANT: 'APPLICANT',
}

export const ROLE_LABELS: Record<UserRole, string> = {
  SUPER_ADMIN: 'Super Admin',
  PRINCIPAL: 'Principal',
  ADMISSIONS_IN_CHARGE: 'Admissions In-Charge',
  ADMIN_STAFF: 'Admin Staff',
  OFFICE_STAFF: 'Office Staff',
  STAFF_USER: 'Staff',
  ACCOUNTS: 'Accounts',
  APPLICANT: 'Applicant',
}

export function isUserRole(value: unknown): value is UserRole {
  return typeof value === 'string' && (USER_ROLES as readonly string[]).includes(value)
}

export function getDashboardForRole(role: string): DashboardKey | null {
  return isUserRole(role) ? ROLE_TO_DASHBOARD[role] : null
}