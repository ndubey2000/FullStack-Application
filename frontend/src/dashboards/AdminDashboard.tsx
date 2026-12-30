import { useCallback, useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import {
  listInstitutions,
  createInstitution,
  updateInstitution,
  updateInstitutionStatus,
  deactivateInstitution,
  type Institution,
  type InstitutionStatus,
} from '../api/institutions'
import {
  registerStaff,
  changeUserRole,
  changePassword,
  listStaffByInstitution,
  USER_ROLES,
  type UserRole,
  type StaffMember,
} from '../api/auth'
import { ApiError, sessionStore } from '../api/api'
import { ROLE_LABELS } from '../config/roles'
import '../css/SuperAdminDashboard.css'

interface SuperAdminDashboardProps {
  actorEmail: string
  actorRole?: UserRole | string | null
  actorInstitutionId?: number | null
  onLogout: () => Promise<void> | void
}

type ActiveTab = 'institutions' | 'staff' | 'directory' | 'password'
type Banner = { type: 'ok' | 'err'; text: string }

function getStatusLabel(inst: Institution): string {
  if (inst.status) return inst.status.toUpperCase()
  if (typeof inst.active === 'boolean') return inst.active ? 'ACTIVE' : 'INACTIVE'
  return 'UNKNOWN'
}

function getErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) return err.message
  if (err instanceof Error) return err.message
  return fallback
}

function generateTempPassword(length = 12): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%'
  const clamped = Math.min(15, Math.max(8, length))
  const bytes = new Uint8Array(clamped)
  crypto.getRandomValues(bytes)
  return Array.from(bytes, (b) => chars[b % chars.length]).join('')
}

export default function AdminDashboard({
  actorEmail,
  actorRole = null,
  actorInstitutionId = null,
  onLogout,
}: SuperAdminDashboardProps) {
  const normalizedRole = typeof actorRole === 'string' ? actorRole.trim().toUpperCase() : ''
  const isSuperAdmin = normalizedRole === 'SUPER_ADMIN'
  const canViewDirectory =
    normalizedRole === 'SUPER_ADMIN' || normalizedRole === 'ADMIN_STAFF'

  const [tab, setTab] = useState<ActiveTab>('institutions')
  const [institutions, setInstitutions] = useState<Institution[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [banner, setBanner] = useState<Banner | null>(null)

  // Create / Edit institution modal state
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Institution | null>(null)
  const [code, setCode] = useState('')
  const [name, setName] = useState('')
  const [status, setStatus] = useState<InstitutionStatus>('ACTIVE')
  const [savingInst, setSavingInst] = useState(false)

  // Register staff form state
  const [staffInstitutionId, setStaffInstitutionId] = useState('')
  const [staffEmail, setStaffEmail] = useState('')
  const [staffPassword, setStaffPassword] = useState('')
  const [registeringStaff, setRegisteringStaff] = useState(false)

  // Role update form state
  const [targetEmail, setTargetEmail] = useState('')
  const [targetRole, setTargetRole] = useState<UserRole>('ADMIN_STAFF')
  const [updatingRole, setUpdatingRole] = useState(false)

  // Admin password reset state
  const [resetEmail, setResetEmail] = useState('')
  const [resettingPassword, setResettingPassword] = useState(false)
  const [generatedPassword, setGeneratedPassword] = useState<{
    email: string
    password: string
    copied: boolean
  } | null>(null)

  // Self-service change password state
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [changingOwnPassword, setChangingOwnPassword] = useState(false)

  // Institute staff directory state (accessible to SUPER_ADMIN and ADMIN_STAFF)
  const [directoryInstId, setDirectoryInstId] = useState('')
  const [directorySearch, setDirectorySearch] = useState('')
  const [staffList, setStaffList] = useState<StaffMember[]>([])
  const [loadingStaff, setLoadingStaff] = useState(false)

  const resolvedActorInstId = useMemo(() => {
    const fromProp = actorInstitutionId
    if (typeof fromProp === 'number' && Number.isInteger(fromProp) && fromProp > 0) {
      return fromProp
    }
    const fromStore = sessionStore.get().institutionId
    if (typeof fromStore === 'number' && Number.isInteger(fromStore) && fromStore > 0) {
      return fromStore
    }
    return null
  }, [actorInstitutionId])

  const loadInstitutions = useCallback(async () => {
    setLoading(true)
    setBanner(null)
    try {
      const list = await listInstitutions()
      const safeList = Array.isArray(list) ? list : []
      setInstitutions(safeList)
      if (isSuperAdmin && safeList.length > 0) {
        const firstId = String(safeList[0].institutionId)
        setDirectoryInstId((prev) => prev || firstId)
        setStaffInstitutionId((prev) => prev || firstId)
      }
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Failed to load institutions.') })
    } finally {
      setLoading(false)
    }
  }, [isSuperAdmin])

  const loadDirectory = useCallback(
    async (instIdRaw?: string) => {
      if (!canViewDirectory) return

      setLoadingStaff(true)
      setBanner(null)
      try {
        let members: StaffMember[]
        if (isSuperAdmin) {
          const instId = Number(instIdRaw)
          if (!Number.isInteger(instId) || instId <= 0) {
            setStaffList([])
            return
          }
          members = await listStaffByInstitution(instId)
        } else {
          // ADMIN_STAFF: omit institutionId so backend scopes to actor.getInstitutionId()
          members = await listStaffByInstitution()
        }
        setStaffList(Array.isArray(members) ? members : [])
      } catch (err) {
        setBanner({ type: 'err', text: getErrorMessage(err, 'Failed to load institute staff.') })
        setStaffList([])
      } finally {
        setLoadingStaff(false)
      }
    },
    [canViewDirectory, isSuperAdmin],
  )

  useEffect(() => {
    void loadInstitutions()
  }, [loadInstitutions])

  useEffect(() => {
    if (tab !== 'directory' || !canViewDirectory) return
    if (isSuperAdmin) {
      if (directoryInstId) void loadDirectory(directoryInstId)
    } else {
      void loadDirectory()
    }
  }, [tab, canViewDirectory, isSuperAdmin, directoryInstId, loadDirectory])

  useEffect(() => {
    if (!modalOpen || savingInst) return
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setModalOpen(false)
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [modalOpen, savingInst])

  const filteredInstitutions = useMemo(() => {
    const q = search.trim().toLowerCase()
    if (!q) return institutions
    return institutions.filter(
      (i) =>
        i.name.toLowerCase().includes(q) ||
        i.code.toLowerCase().includes(q) ||
        String(i.institutionId).includes(q) ||
        getStatusLabel(i).toLowerCase().includes(q),
    )
  }, [institutions, search])

  const filteredStaff = useMemo(() => {
    const q = directorySearch.trim().toLowerCase()
    if (!q) return staffList
    return staffList.filter(
      (m) =>
        m.email.toLowerCase().includes(q) ||
        String(m.role).toLowerCase().includes(q) ||
        String(m.userId).includes(q),
    )
  }, [staffList, directorySearch])

  const stats = useMemo(() => {
    let active = 0
    for (const inst of institutions) {
      if (getStatusLabel(inst) === 'ACTIVE') active += 1
    }
    const total = institutions.length
    return { total, active, inactive: total - active }
  }, [institutions])

  function openCreateModal() {
    if (!isSuperAdmin) {
      setBanner({ type: 'err', text: 'Only Super Admin can create new institutions.' })
      return
    }
    setEditing(null)
    setCode('')
    setName('')
    setStatus('ACTIVE')
    setModalOpen(true)
  }

  function openEditModal(inst: Institution) {
    setEditing(inst)
    setCode(inst.code)
    setName(inst.name)
    const label = getStatusLabel(inst)
    setStatus(label === 'INACTIVE' || label === 'SUSPENDED' ? label : 'ACTIVE')
    setModalOpen(true)
  }

  async function handleSaveInstitution(e: FormEvent) {
    e.preventDefault()
    setSavingInst(true)
    setBanner(null)
    const cleanCode = code.trim().toUpperCase()
    const cleanName = name.trim()

    try {
      if (editing) {
        await updateInstitution(editing.institutionId, {
          code: cleanCode,
          name: cleanName,
          status,
        })
        setBanner({ type: 'ok', text: `Updated ${cleanName}.` })
      } else {
        if (!isSuperAdmin) {
          setBanner({ type: 'err', text: 'Only Super Admin can create new institutions.' })
          return
        }
        await createInstitution({ code: cleanCode, name: cleanName })
        setBanner({ type: 'ok', text: `Created ${cleanName}.` })
      }
      setModalOpen(false)
      await loadInstitutions()
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Could not save institution.') })
    } finally {
      setSavingInst(false)
    }
  }

  async function handleToggleStatus(inst: Institution) {
    const nextStatus: InstitutionStatus =
      getStatusLabel(inst) === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    setBusyId(inst.institutionId)
    setBanner(null)
    try {
      await updateInstitutionStatus(inst.institutionId, nextStatus)
      setBanner({ type: 'ok', text: `${inst.code} marked as ${nextStatus}.` })
      await loadInstitutions()
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Status update failed.') })
    } finally {
      setBusyId(null)
    }
  }

  async function handleDeactivate(inst: Institution) {
    if (!window.confirm(`Deactivate institute "${inst.name}" (${inst.code})?`)) return
    setBusyId(inst.institutionId)
    setBanner(null)
    try {
      await deactivateInstitution(inst.institutionId)
      setBanner({ type: 'ok', text: `Deactivated ${inst.code}.` })
      await loadInstitutions()
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Deactivation failed.') })
    } finally {
      setBusyId(null)
    }
  }

  async function handleRegisterStaff(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    const instId = isSuperAdmin
      ? Number(staffInstitutionId)
      : Number(resolvedActorInstId ?? institutions[0]?.institutionId ?? 0)

    if (!Number.isInteger(instId) || instId <= 0) {
      setBanner({
        type: 'err',
        text: isSuperAdmin
          ? 'Please select a valid institution.'
          : 'Your account is missing an institution context. Please sign in again.',
      })
      return
    }

    const cleanEmail = staffEmail.trim().toLowerCase()
    setRegisteringStaff(true)
    try {
      await registerStaff({
        institutionId: instId,
        email: cleanEmail,
        password: staffPassword,
      })
      setBanner({ type: 'ok', text: `Staff account created for ${cleanEmail}.` })
      if (isSuperAdmin) setStaffInstitutionId('')
      setStaffEmail('')
      setStaffPassword('')
      if (tab === 'directory') {
        await loadDirectory(isSuperAdmin ? directoryInstId : undefined)
      }
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Staff registration failed.') })
    } finally {
      setRegisteringStaff(false)
    }
  }

  async function handleRoleChange(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    const cleanEmail = targetEmail.trim().toLowerCase()
    if (!cleanEmail) {
      setBanner({ type: 'err', text: 'Enter a valid email address.' })
      return
    }

    setUpdatingRole(true)
    try {
      await changeUserRole(cleanEmail, targetRole)
      setBanner({
        type: 'ok',
        text: `Updated ${cleanEmail} to ${ROLE_LABELS[targetRole]} (${targetRole}).`,
      })
      setTargetEmail('')
      if (canViewDirectory) {
        if (isSuperAdmin && directoryInstId) {
          await loadDirectory(directoryInstId)
        } else if (!isSuperAdmin) {
          await loadDirectory()
        }
      }
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Role update failed.') })
    } finally {
      setUpdatingRole(false)
    }
  }

  async function handleResetPassword(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    const cleanEmail = resetEmail.trim().toLowerCase()
    if (!cleanEmail) {
      setBanner({ type: 'err', text: 'Enter a valid email address.' })
      return
    }

    const tempPassword = generateTempPassword(12)
    setResettingPassword(true)
    try {
      await changePassword({ email: cleanEmail, newPassword: tempPassword })
      setGeneratedPassword({ email: cleanEmail, password: tempPassword, copied: false })
      setBanner({
        type: 'ok',
        text: `Temporary password generated for ${cleanEmail}. Share it securely and instruct them to rotate it.`,
      })
      setResetEmail('')
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Password reset failed.') })
    } finally {
      setResettingPassword(false)
    }
  }

  async function handleSelfPasswordChange(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    if (!currentPassword.trim()) {
      setBanner({ type: 'err', text: 'Enter your current password.' })
      return
    }
    if (newPassword.length < 8 || newPassword.length > 15) {
      setBanner({ type: 'err', text: 'New password must be between 8 and 15 characters.' })
      return
    }
    if (newPassword === currentPassword) {
      setBanner({
        type: 'err',
        text: 'New password must be different from your current password.',
      })
      return
    }
    if (newPassword !== confirmPassword) {
      setBanner({ type: 'err', text: 'New password and confirmation do not match.' })
      return
    }

    setChangingOwnPassword(true)
    try {
      // Omit email so backend executes self-service password change for actor
      await changePassword({
        currentPassword,
        newPassword,
      })
      setBanner({ type: 'ok', text: 'Your password has been updated successfully.' })
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Could not update your password.') })
    } finally {
      setChangingOwnPassword(false)
    }
  }

  async function handleCopyTempPassword() {
    if (!generatedPassword) return
    try {
      await navigator.clipboard.writeText(generatedPassword.password)
      setGeneratedPassword((prev) => (prev ? { ...prev, copied: true } : prev))
    } catch {
      setBanner({ type: 'err', text: 'Clipboard access blocked. Copy the password manually.' })
    }
  }

  return (
    <div className="sa-shell">
      <aside className="sa-sidebar">
        <div className="sa-brand">
          <span className="sa-badge">AF</span>
          <div>
            <div className="sa-title">Admit Flow</div>
            <div className="sa-subtitle">
              {isSuperAdmin ? 'SuperAdmin Console' : 'Admin Console'}
            </div>
          </div>
        </div>

        <nav className="sa-nav" aria-label="Admin sections">
          <button
            type="button"
            className={`sa-nav-item ${tab === 'institutions' ? 'is-active' : ''}`}
            onClick={() => setTab('institutions')}
          >
            Institutions
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'staff' ? 'is-active' : ''}`}
            onClick={() => setTab('staff')}
          >
            Staff &amp; Roles
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'directory' ? 'is-active' : ''} ${
              !canViewDirectory ? 'is-locked' : ''
            }`}
            aria-disabled={!canViewDirectory}
            title={
              canViewDirectory
                ? isSuperAdmin
                  ? 'View all staff across a selected institute'
                  : 'View staff in your institute'
                : 'Locked: Admin access required'
            }
            onClick={() => {
              if (!canViewDirectory) {
                setBanner({
                  type: 'err',
                  text: 'Institute staff directory is locked to Admin accounts.',
                })
                return
              }
              setTab('directory')
            }}
          >
            <span>Institute Staff</span>
            {!canViewDirectory && <span className="sa-lock-tag">Locked</span>}
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'password' ? 'is-active' : ''}`}
            onClick={() => {
              setBanner(null)
              setTab('password')
            }}
          >
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: '8px' }}>
              <svg
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <circle cx="12" cy="8" r="4" />
                <path d="M4 20c0-4 3.6-7 8-7s8 3 8 7" />
              </svg>
              <span>Change Password</span>
            </span>
          </button>
        </nav>

        <div className="sa-sidebar-footer">
          <button
            type="button"
            className="sa-actor"
            title={`${actorEmail} — Change password`}
            onClick={() => {
              setBanner(null)
              setTab('password')
            }}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              background: 'transparent',
              border: 'none',
              color: 'inherit',
              cursor: 'pointer',
              padding: 0,
              textAlign: 'left',
              width: '100%',
            }}
          >
            <svg
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
              style={{ flexShrink: 0 }}
            >
              <circle cx="12" cy="8" r="4" />
              <path d="M4 20c0-4 3.6-7 8-7s8 3 8 7" />
            </svg>
            <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {actorEmail}
            </span>
          </button>
          <button type="button" className="btn-ghost" onClick={() => void onLogout()}>
            Sign out
          </button>
        </div>
      </aside>

      <main className="sa-main">
        <header className="sa-topbar">
          <div>
            <h1>
              {tab === 'institutions'
                ? 'Institutions'
                : tab === 'staff'
                  ? 'Staff & Role Management'
                  : tab === 'directory'
                    ? 'Institute Staff Directory'
                    : 'Change Password'}
            </h1>
            <p>
              {tab === 'institutions'
                ? 'Onboard institutes, update codes and names, and control active status.'
                : tab === 'staff'
                  ? 'Provision staff accounts, update roles, and issue temporary password resets.'
                  : tab === 'directory'
                    ? isSuperAdmin
                      ? 'Inspect all staff accounts belonging to a selected institution regardless of role.'
                      : 'Inspect staff accounts belonging to your institution.'
                    : `Update the password for your own account (${actorEmail}).`}
            </p>
          </div>
          {tab === 'institutions' && (
            <button
              type="button"
              className={`btn-primary ${!isSuperAdmin ? 'is-locked' : ''}`}
              aria-disabled={!isSuperAdmin}
              title={
                isSuperAdmin
                  ? 'Create a new institution'
                  : 'Locked: Only Super Admin can add institutions'
              }
              onClick={openCreateModal}
            >
              {isSuperAdmin ? '+ New Institution' : 'Locked · New Institution'}
            </button>
          )}
        </header>

        {banner && (
          <div
            className={`sa-banner ${banner.type === 'ok' ? 'is-ok' : 'is-err'}`}
            role={banner.type === 'err' ? 'alert' : 'status'}
            aria-live={banner.type === 'err' ? 'assertive' : 'polite'}
          >
            {banner.text}
          </div>
        )}

        {tab !== 'password' && (
          <section className="sa-kpis" aria-label="Summary metrics">
            <div className="kpi-card">
              <span>Total Institutes</span>
              <strong>{stats.total}</strong>
            </div>
            <div className="kpi-card">
              <span>Active</span>
              <strong className="text-ok">{stats.active}</strong>
            </div>
            <div className="kpi-card">
              <span>Inactive / Deactivated</span>
              <strong className="text-muted">{stats.inactive}</strong>
            </div>
          </section>
        )}

        {tab === 'institutions' ? (
          <section className="sa-panel">
            <div className="sa-toolbar">
              <input
                type="search"
                className="sa-search"
                placeholder="Search by code, name, ID, or status…"
                aria-label="Search institutions"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
              <button
                type="button"
                className="btn-secondary"
                disabled={loading}
                onClick={() => void loadInstitutions()}
              >
                {loading ? 'Refreshing…' : 'Refresh'}
              </button>
            </div>

            {loading && institutions.length === 0 ? (
              <p className="sa-empty">Loading institutions…</p>
            ) : filteredInstitutions.length === 0 ? (
              <p className="sa-empty">No matching institutions found.</p>
            ) : (
              <div className="table-wrap">
                <table className="sa-table">
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Institute Name</th>
                      <th>Status</th>
                      <th className="col-actions">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredInstitutions.map((inst) => {
                      const st = getStatusLabel(inst)
                      const isBusy = busyId === inst.institutionId
                      return (
                        <tr key={inst.institutionId}>
                          <td className="mono">{inst.code}</td>
                          <td>{inst.name}</td>
                          <td>
                            <span className={`pill ${st === 'ACTIVE' ? 'pill-ok' : 'pill-muted'}`}>
                              {st}
                            </span>
                          </td>
                          <td className="col-actions">
                            <button
                              type="button"
                              className="btn-sm"
                              disabled={isBusy}
                              onClick={() => openEditModal(inst)}
                            >
                              Edit
                            </button>
                            <button
                              type="button"
                              className="btn-sm"
                              disabled={isBusy}
                              onClick={() => void handleToggleStatus(inst)}
                            >
                              {st === 'ACTIVE' ? 'Set Inactive' : 'Set Active'}
                            </button>
                            <button
                              type="button"
                              className="btn-sm btn-danger"
                              disabled={isBusy}
                              onClick={() => void handleDeactivate(inst)}
                            >
                              Deactivate
                            </button>
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        ) : tab === 'staff' ? (
          <section className="sa-grid-2">
            <form className="sa-card" onSubmit={handleRegisterStaff}>
              <div className="card-head">
                <h2>Register Staff Account</h2>
                <span className="card-tag">Onboarding</span>
              </div>

              {isSuperAdmin && (
                <label htmlFor="sa-staff-institution">
                  Institution
                  <select
                    id="sa-staff-institution"
                    name="institutionId"
                    required
                    value={staffInstitutionId}
                    onChange={(e) => setStaffInstitutionId(e.target.value)}
                  >
                    <option value="">Select an institution</option>
                    {institutions.map((i) => (
                      <option key={i.institutionId} value={String(i.institutionId)}>
                        {i.code} — {i.name}
                      </option>
                    ))}
                  </select>
                </label>
              )}

              <label htmlFor="sa-staff-email">
                Institutional email
                <input
                  id="sa-staff-email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  required
                  placeholder="staff@institute.edu"
                  value={staffEmail}
                  onChange={(e) => setStaffEmail(e.target.value)}
                />
              </label>

              <label htmlFor="sa-staff-password">
                Temporary password (8–15 characters)
                <input
                  id="sa-staff-password"
                  name="password"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                  maxLength={15}
                  placeholder="8 to 15 characters"
                  value={staffPassword}
                  onChange={(e) => setStaffPassword(e.target.value)}
                />
              </label>

              <button type="submit" className="btn-primary" disabled={registeringStaff}>
                {registeringStaff ? 'Registering…' : 'Register Staff'}
              </button>
            </form>

            <form className="sa-card" onSubmit={handleRoleChange}>
              <div className="card-head">
                <h2>Change User Role</h2>
                <span className="card-tag">Access</span>
              </div>

              <label htmlFor="sa-role-email">
                User email
                <input
                  id="sa-role-email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  required
                  placeholder="staff@institute.edu"
                  value={targetEmail}
                  onChange={(e) => setTargetEmail(e.target.value)}
                />
              </label>

              <label htmlFor="sa-role-select">
                New role
                <select
                  id="sa-role-select"
                  name="role"
                  value={targetRole}
                  onChange={(e) => setTargetRole(e.target.value as UserRole)}
                >
                  {USER_ROLES.map((role) => (
                    <option key={role} value={role}>
                      {ROLE_LABELS[role]} ({role})
                    </option>
                  ))}
                </select>
              </label>

              <button type="submit" className="btn-secondary" disabled={updatingRole}>
                {updatingRole ? 'Updating…' : 'Update Role'}
              </button>
            </form>

            <form className="sa-card sa-card-span" onSubmit={handleResetPassword}>
              <div className="card-head">
                <h2>Reset Password (Temporary Credential)</h2>
                <span className="card-tag">Recovery</span>
              </div>

              <div className="sa-inline-form">
                <label htmlFor="sa-reset-email" className="grow">
                  Account email
                  <input
                    id="sa-reset-email"
                    name="email"
                    type="email"
                    autoComplete="email"
                    required
                    placeholder="user@institute.edu"
                    value={resetEmail}
                    onChange={(e) => setResetEmail(e.target.value)}
                  />
                </label>

                <button type="submit" className="btn-primary" disabled={resettingPassword}>
                  {resettingPassword ? 'Resetting…' : 'Generate & Reset'}
                </button>
              </div>

              {generatedPassword && (
                <div className="sa-secret-box" role="region" aria-label="Generated temporary password">
                  <div>
                    <div className="sa-secret-label">
                      Temporary password for <strong>{generatedPassword.email}</strong>
                    </div>
                    <code className="sa-secret-value">{generatedPassword.password}</code>
                  </div>
                  <div className="sa-secret-actions">
                    <button
                      type="button"
                      className="btn-sm"
                      onClick={() => void handleCopyTempPassword()}
                    >
                      {generatedPassword.copied ? 'Copied' : 'Copy'}
                    </button>
                    <button
                      type="button"
                      className="btn-ghost"
                      onClick={() => setGeneratedPassword(null)}
                    >
                      Dismiss
                    </button>
                  </div>
                </div>
              )}
            </form>
          </section>
        ) : tab === 'directory' ? (
          <section className="sa-panel">
            {!canViewDirectory ? (
              <p className="sa-empty">Locked: Admin access is required.</p>
            ) : (
              <>
                <div className="sa-toolbar">
                  {isSuperAdmin && (
                    <select
                      className="sa-select-inline"
                      aria-label="Select institution for staff directory"
                      value={directoryInstId}
                      onChange={(e) => setDirectoryInstId(e.target.value)}
                    >
                      <option value="">Select an institution</option>
                      {institutions.map((i) => (
                        <option key={i.institutionId} value={String(i.institutionId)}>
                          {i.code} — {i.name}
                        </option>
                      ))}
                    </select>
                  )}

                  <input
                    type="search"
                    className="sa-search"
                    placeholder="Filter staff by email, role, or ID…"
                    aria-label="Filter staff"
                    value={directorySearch}
                    onChange={(e) => setDirectorySearch(e.target.value)}
                  />

                  <button
                    type="button"
                    className="btn-secondary"
                    disabled={loadingStaff || (isSuperAdmin && !directoryInstId)}
                    onClick={() => void loadDirectory(isSuperAdmin ? directoryInstId : undefined)}
                  >
                    {loadingStaff ? 'Loading…' : 'Reload'}
                  </button>
                </div>

                {loadingStaff ? (
                  <p className="sa-empty">Loading staff members…</p>
                ) : filteredStaff.length === 0 ? (
                  <p className="sa-empty">No staff accounts found for this institution.</p>
                ) : (
                  <div className="table-wrap">
                    <table className="sa-table">
                      <thead>
                        <tr>
                          <th>ID</th>
                          <th>Email</th>
                          <th>Role</th>
                          <th>Created</th>
                        </tr>
                      </thead>
                      <tbody>
                        {filteredStaff.map((member) => (
                          <tr key={member.userId}>
                            <td className="mono">#{member.userId}</td>
                            <td>{member.email}</td>
                            <td>
                              <span className="pill">
                                {ROLE_LABELS[member.role] ?? member.role} ({member.role})
                              </span>
                            </td>
                            <td className="mono">
                              {member.createdAt
                                ? new Date(member.createdAt).toLocaleDateString()
                                : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </>
            )}
          </section>
        ) : (
          <section className="sa-panel">
            <form className="sa-card" onSubmit={handleSelfPasswordChange}>
              <div className="card-head">
                <h2>Change Password</h2>
                <span className="card-tag">Self-Service</span>
              </div>

              <label htmlFor="sa-self-current-password">
                Current password
                <input
                  id="sa-self-current-password"
                  name="currentPassword"
                  type="password"
                  autoComplete="current-password"
                  required
                  placeholder="Enter your current password"
                  value={currentPassword}
                  onChange={(e) => setCurrentPassword(e.target.value)}
                />
              </label>

              <label htmlFor="sa-self-new-password">
                New password (8–15 characters)
                <input
                  id="sa-self-new-password"
                  name="newPassword"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                  maxLength={15}
                  placeholder="8 to 15 characters"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                />
              </label>

              <label htmlFor="sa-self-confirm-password">
                Confirm new password
                <input
                  id="sa-self-confirm-password"
                  name="confirmPassword"
                  type="password"
                  autoComplete="new-password"
                  required
                  minLength={8}
                  maxLength={15}
                  placeholder="Re-enter your new password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                />
              </label>

              <button type="submit" className="btn-primary" disabled={changingOwnPassword}>
                {changingOwnPassword ? 'Updating…' : 'Change Password'}
              </button>
            </form>
          </section>
        )}
      </main>

      {modalOpen && (
        <div
          className="sa-modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="sa-inst-modal-title"
          onClick={(e) => {
            if (e.target === e.currentTarget && !savingInst) setModalOpen(false)
          }}
        >
          <form className="sa-modal" onSubmit={handleSaveInstitution}>
            <h2 id="sa-inst-modal-title">
              {editing ? 'Edit Institution' : 'Create Institution'}
            </h2>

            <label htmlFor="sa-inst-code">
              Institute Code
              <input
                id="sa-inst-code"
                name="code"
                type="text"
                required
                placeholder="IITG-ADMIT"
                value={code}
                onChange={(e) => setCode(e.target.value)}
              />
            </label>

            <label htmlFor="sa-inst-name">
              Institute Name
              <input
                id="sa-inst-name"
                name="name"
                type="text"
                required
                placeholder="Institute of Technology & Sciences"
                value={name}
                onChange={(e) => setName(e.target.value)}
              />
            </label>

            {editing && (
              <label htmlFor="sa-inst-status">
                Status
                <select
                  id="sa-inst-status"
                  name="status"
                  value={status}
                  onChange={(e) => setStatus(e.target.value as InstitutionStatus)}
                >
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="INACTIVE">INACTIVE</option>
                  <option value="SUSPENDED">SUSPENDED</option>
                </select>
              </label>
            )}

            <div className="sa-modal-actions">
              <button
                type="button"
                className="btn-ghost"
                disabled={savingInst}
                onClick={() => setModalOpen(false)}
              >
                Cancel
              </button>
              <button type="submit" className="btn-primary" disabled={savingInst}>
                {savingInst ? 'Saving…' : editing ? 'Save Changes' : 'Create'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  )
}