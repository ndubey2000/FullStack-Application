import { useCallback, useState } from 'react'
import type { FormEvent } from 'react'
import { changePassword, type UserRole } from '../api/auth'
import { ApiError } from '../api/api'
import { ROLE_LABELS } from '../config/roles'
import StaffReview from '../components/StaffReview'
import '../css/SuperAdminDashboard.css'

type StaffTab = 'queue' | 'sop' | 'password'
type Banner = { type: 'ok' | 'err'; text: string }

interface StaffDashboardProps {
  actorEmail: string
  actorRole: UserRole
  onLogout: () => Promise<void> | void
}

function getErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) return err.message
  if (err instanceof Error) return err.message
  return fallback
}

export default function StaffDashboard({
  actorEmail,
  actorRole,
  onLogout,
}: StaffDashboardProps) {
  const [tab, setTab] = useState<StaffTab>('queue')
  const [reviewKey, setReviewKey] = useState(0)
  const [banner, setBanner] = useState<Banner | null>(null)

  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [changingPassword, setChangingPassword] = useState(false)

  const handleResetQueue = useCallback(() => {
    setBanner(null)
    setTab('queue')
    setReviewKey((k) => k + 1)
  }, [])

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

    setChangingPassword(true)
    try {
      await changePassword({ currentPassword, newPassword })
      setBanner({ type: 'ok', text: 'Your password has been updated successfully.' })
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
    } catch (err) {
      setBanner({ type: 'err', text: getErrorMessage(err, 'Could not update your password.') })
    } finally {
      setChangingPassword(false)
    }
  }

  return (
    <div className="sa-shell">
      <aside className="sa-sidebar">
        <div className="sa-brand">
          <span className="sa-badge">AF</span>
          <div>
            <div className="sa-title">Admit Flow</div>
            <div className="sa-subtitle">{ROLE_LABELS[actorRole] ?? actorRole}</div>
          </div>
        </div>

        <nav className="sa-nav" aria-label="Staff sections">
          <button
            type="button"
            className={`sa-nav-item ${tab === 'queue' ? 'is-active' : ''}`}
            onClick={handleResetQueue}
          >
            Review Queue
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'sop' ? 'is-active' : ''}`}
            onClick={() => {
              setBanner(null)
              setTab('sop')
            }}
          >
            Verification SOP
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'password' ? 'is-active' : ''}`}
            onClick={() => {
              setBanner(null)
              setTab('password')
            }}
          >
            Change Password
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
              background: 'transparent',
              border: 'none',
              color: 'inherit',
              cursor: 'pointer',
              padding: 0,
              textAlign: 'left',
              width: '100%',
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              whiteSpace: 'nowrap',
            }}
          >
            {actorEmail}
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
              {tab === 'queue'
                ? 'Admissions Review Console'
                : tab === 'sop'
                  ? 'Verification SOP'
                  : 'Change Password'}
            </h1>
            <p>
              {tab === 'queue'
                ? 'Filter incoming applications, inspect uploaded documents, and record decisions.'
                : tab === 'sop'
                  ? 'Standard checks for identity, category certificates, and allotment readiness.'
                  : `Update the password for your account (${actorEmail}).`}
            </p>
          </div>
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

        {tab === 'queue' ? (
          <StaffReview key={reviewKey} />
        ) : tab === 'sop' ? (
          <section className="sa-card">
            <div className="card-head">
              <h2>Standard Operating Checks</h2>
              <span className="card-tag">{actorRole}</span>
            </div>
            <ul className="sa-list">
              <li>Confirm applicant name, DOB, and CET roll number match uploaded records.</li>
              <li>Validate category certificate validity and issuing authority before approval.</li>
              <li>Provide clear rejection remarks whenever re-upload is required.</li>
            </ul>
          </section>
        ) : (
          <section className="sa-panel">
            <form className="sa-card" onSubmit={handleSelfPasswordChange}>
              <div className="card-head">
                <h2>Change Password</h2>
                <span className="card-tag">Self-Service</span>
              </div>

              <label htmlFor="staff-self-current-password">
                Current password
                <input
                  id="staff-self-current-password"
                  name="currentPassword"
                  type="password"
                  autoComplete="current-password"
                  required
                  placeholder="Enter your current password"
                  value={currentPassword}
                  onChange={(e) => setCurrentPassword(e.target.value)}
                />
              </label>

              <label htmlFor="staff-self-new-password">
                New password (8–15 characters)
                <input
                  id="staff-self-new-password"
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

              <label htmlFor="staff-self-confirm-password">
                Confirm new password
                <input
                  id="staff-self-confirm-password"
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

              <button type="submit" className="btn-primary" disabled={changingPassword}>
                {changingPassword ? 'Updating…' : 'Change Password'}
              </button>
            </form>
          </section>
        )}
      </main>
    </div>
  )
}