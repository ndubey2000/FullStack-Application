import { useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import {
  listInstitutions,
  createInstitution,
  updateInstitution,
  updateInstitutionStatus,
  deactivateInstitution,
  type Institution,
} from '../api/institutions'
import {
  registerStaff,
  changeUserRole,
  USER_ROLES,
  type UserRole,
} from '../api/auth'
import { ROLE_LABELS } from '../config/roles'
import '../css/SuperAdminDashboard.css'

interface SuperAdminDashboardProps {
  actorEmail: string
  onLogout: () => Promise<void> | void
}

type ActiveTab = 'institutions' | 'staff'

function getStatusLabel(inst: Institution): string {
  if (inst.status) return inst.status.toUpperCase()
  if (typeof inst.active === 'boolean') return inst.active ? 'ACTIVE' : 'INACTIVE'
  return 'UNKNOWN'
}

export default function SuperAdminDashboard({
  actorEmail,
  onLogout,
}: SuperAdminDashboardProps) {
  const [tab, setTab] = useState<ActiveTab>('institutions')
  const [institutions, setInstitutions] = useState<Institution[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [banner, setBanner] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  // Create / Edit institution modal state
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Institution | null>(null)
  const [code, setCode] = useState('')
  const [name, setName] = useState('')
  const [status, setStatus] = useState('ACTIVE')
  const [savingInst, setSavingInst] = useState(false)

  // Register staff form state — strictly matches SignUpDTO { institutionId, email, password }
  const [staffInstitutionId, setStaffInstitutionId] = useState<string>('')
  const [staffEmail, setStaffEmail] = useState('')
  const [staffPassword, setStaffPassword] = useState('')
  const [registeringStaff, setRegisteringStaff] = useState(false)

  // Role update form state
  const [targetUserId, setTargetUserId] = useState('')
  const [targetRole, setTargetRole] = useState<UserRole>('ADMIN_STAFF')
  const [updatingRole, setUpdatingRole] = useState(false)

  async function loadInstitutions() {
    setLoading(true)
    setBanner(null)
    try {
      const list = await listInstitutions()
      setInstitutions(Array.isArray(list) ? list : [])
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Failed to load institutions.',
      })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void loadInstitutions()
  }, [])

  const filteredInstitutions = useMemo(() => {
    const q = search.trim().toLowerCase()
    if (!q) return institutions
    return institutions.filter(
      (i) =>
        i.name.toLowerCase().includes(q) ||
        i.code.toLowerCase().includes(q) ||
        getStatusLabel(i).toLowerCase().includes(q),
    )
  }, [institutions, search])

  const stats = useMemo(() => {
    const total = institutions.length
    const active = institutions.filter((i) => getStatusLabel(i) === 'ACTIVE').length
    return { total, active, inactive: total - active }
  }, [institutions])

  function openCreateModal() {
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
    setStatus(getStatusLabel(inst))
    setModalOpen(true)
  }

  async function handleSaveInstitution(e: FormEvent) {
    e.preventDefault()
    setSavingInst(true)
    setBanner(null)
    try {
      if (editing) {
        await updateInstitution(editing.id, {
          code: code.trim().toUpperCase(),
          name: name.trim(),
          status,
        })
        setBanner({ type: 'ok', text: `Updated ${name.trim()}.` })
      } else {
        await createInstitution(code.trim().toUpperCase(), name.trim())
        setBanner({ type: 'ok', text: `Created ${name.trim()}.` })
      }
      setModalOpen(false)
      await loadInstitutions()
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Could not save institution.',
      })
    } finally {
      setSavingInst(false)
    }
  }

  async function handleToggleStatus(inst: Institution) {
    const current = getStatusLabel(inst)
    const nextStatus = current === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    setBusyId(inst.id)
    setBanner(null)
    try {
      await updateInstitutionStatus(inst.id, nextStatus)
      setBanner({
        type: 'ok',
        text: `${inst.code} marked as ${nextStatus}.`,
      })
      await loadInstitutions()
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Status update failed.',
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleDeactivate(inst: Institution) {
    if (!window.confirm(`Deactivate institute "${inst.name}" (${inst.code})?`)) return
    setBusyId(inst.id)
    setBanner(null)
    try {
      await deactivateInstitution(inst.id)
      setBanner({ type: 'ok', text: `Deactivated ${inst.code}.` })
      await loadInstitutions()
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Deactivation failed.',
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleRegisterStaff(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    const instId = Number(staffInstitutionId)
    if (!Number.isInteger(instId) || instId <= 0) {
      setBanner({ type: 'err', text: 'Please select a valid institution.' })
      return
    }

    setRegisteringStaff(true)
    try {
      await registerStaff({
        institutionId: instId,
        email: staffEmail.trim().toLowerCase(),
        password: staffPassword,
      })
      setBanner({
        type: 'ok',
        text: `Staff account created for ${staffEmail.trim().toLowerCase()}.`,
      })
      setStaffInstitutionId('')
      setStaffEmail('')
      setStaffPassword('')
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Staff registration failed.',
      })
    } finally {
      setRegisteringStaff(false)
    }
  }

  async function handleRoleChange(e: FormEvent) {
    e.preventDefault()
    setBanner(null)

    const id = Number(targetUserId)
    if (!Number.isInteger(id) || id <= 0) {
      setBanner({ type: 'err', text: 'Enter a valid positive integer User ID.' })
      return
    }

    setUpdatingRole(true)
    try {
      await changeUserRole(id, targetRole)
      setBanner({
        type: 'ok',
        text: `Updated user #${id} to ${ROLE_LABELS[targetRole]} (${targetRole}).`,
      })
      setTargetUserId('')
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Role update failed.',
      })
    } finally {
      setUpdatingRole(false)
    }
  }

  return (
    <div className="sa-shell">
      <aside className="sa-sidebar">
        <div className="sa-brand">
          <span className="sa-badge">AF</span>
          <div>
            <div className="sa-title">Admit Flow</div>
            <div className="sa-subtitle">SuperAdmin Console</div>
          </div>
        </div>

        <nav className="sa-nav" aria-label="SuperAdmin sections">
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
        </nav>

        <div className="sa-sidebar-footer">
          <div className="sa-actor" title={actorEmail}>
            {actorEmail}
          </div>
          <button type="button" className="btn-ghost" onClick={() => void onLogout()}>
            Sign out
          </button>
        </div>
      </aside>

      <main className="sa-main">
        <header className="sa-topbar">
          <div>
            <h1>{tab === 'institutions' ? 'Institutions' : 'Staff & Role Management'}</h1>
            <p>
              {tab === 'institutions'
                ? 'Onboard institutes, update codes and names, and control active status.'
                : 'Provision institute staff accounts and manage role assignments.'}
            </p>
          </div>
          {tab === 'institutions' && (
            <button type="button" className="btn-primary" onClick={openCreateModal}>
              + New Institution
            </button>
          )}
        </header>

        {banner && (
          <div
            className={`sa-banner ${banner.type === 'ok' ? 'is-ok' : 'is-err'}`}
            role="status"
          >
            {banner.text}
          </div>
        )}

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

        {tab === 'institutions' ? (
          <section className="sa-panel">
            <div className="sa-toolbar">
              <input
                type="search"
                className="sa-search"
                placeholder="Search by code, name, or status…"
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
                      const isBusy = busyId === inst.id
                      return (
                        <tr key={inst.id}>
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
        ) : (
          <section className="sa-grid-2">
            <form className="sa-card" onSubmit={handleRegisterStaff}>
              <h2>Register Staff Account</h2>
              <p className="card-sub">
                Calls <code>POST /api/v1/auth/register/staff</code>
              </p>

              <label>
                Institution
                <select
                  required
                  value={staffInstitutionId}
                  onChange={(e) => setStaffInstitutionId(e.target.value)}
                >
                  <option value="">Select an institution</option>
                  {institutions.map((i) => (
                    <option key={i.id} value={String(i.id)}>
                      {i.code} — {i.name}
                    </option>
                  ))}
                </select>
              </label>

              <label>
                Institutional email
                <input
                  type="email"
                  required
                  placeholder="staff@institute.edu"
                  value={staffEmail}
                  onChange={(e) => setStaffEmail(e.target.value)}
                />
              </label>

              <label>
                Temporary password (8–15 characters)
                <input
                  type="password"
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
              <h2>Change User Role</h2>
              <p className="card-sub">
                Calls <code>PATCH /api/v1/auth/&#123;userId&#125;/role</code>
              </p>

              <label>
                User ID
                <input
                  type="number"
                  min={1}
                  step={1}
                  required
                  placeholder="e.g. 42"
                  value={targetUserId}
                  onChange={(e) => setTargetUserId(e.target.value)}
                />
              </label>

              <label>
                New role
                <select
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
          </section>
        )}
      </main>

      {modalOpen && (
        <div className="sa-modal-backdrop" role="dialog" aria-modal="true">
          <form className="sa-modal" onSubmit={handleSaveInstitution}>
            <h2>{editing ? 'Edit Institution' : 'Create Institution'}</h2>

            <label>
              Institute Code
              <input
                type="text"
                required
                placeholder="IITG-ADMIT"
                value={code}
                onChange={(e) => setCode(e.target.value)}
              />
            </label>

            <label>
              Institute Name
              <input
                type="text"
                required
                placeholder="Institute of Technology & Sciences"
                value={name}
                onChange={(e) => setName(e.target.value)}
              />
            </label>

            {editing && (
              <label>
                Status
                <select value={status} onChange={(e) => setStatus(e.target.value)}>
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="INACTIVE">INACTIVE</option>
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