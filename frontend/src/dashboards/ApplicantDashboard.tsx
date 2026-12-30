import { useCallback, useEffect, useState } from 'react'
import { getMyApplication, type Application } from '../api/applications'
import { ApiError } from '../api/api'
import ApplicationForm from '../components/ApplicationForm'
import ApplicationStatus from '../components/ApplicationStatus'
import '../css/SuperAdminDashboard.css'

type ApplicantTab = 'workspace' | 'guidelines'

interface ApplicationDashboardProps {
  applicantEmail: string
  initialApplication: Application | null
  onApplicationChange?: (app: Application | null) => void
  onLogout: () => Promise<void> | void
}

function getErrorMessage(problem: unknown): string {
  if (problem instanceof ApiError) return problem.message
  if (problem instanceof Error) return problem.message
  return 'Could not refresh application status.'
}

export default function ApplicationDashboard({
  applicantEmail,
  initialApplication,
  onApplicationChange,
  onLogout,
}: ApplicationDashboardProps) {
  const [tab, setTab] = useState<ApplicantTab>('workspace')
  const [application, setApplication] = useState<Application | null>(initialApplication)
  const [syncing, setSyncing] = useState(false)
  const [notice, setNotice] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  useEffect(() => {
    setApplication(initialApplication)
  }, [initialApplication])

  const handleSubmitted = useCallback(
    (created: Application) => {
      setApplication(created)
      onApplicationChange?.(created)
      setNotice({
        type: 'ok',
        text: `Application ${created.applicationNo} submitted and queued for verification.`,
      })
    },
    [onApplicationChange],
  )

  const handleRefreshStatus = useCallback(async () => {
    setSyncing(true)
    setNotice(null)
    try {
      const latest = await getMyApplication()
      setApplication(latest)
      onApplicationChange?.(latest)
      setNotice({ type: 'ok', text: 'Application status synced.' })
    } catch (problem) {
      setNotice({ type: 'err', text: getErrorMessage(problem) })
    } finally {
      setSyncing(false)
    }
  }, [onApplicationChange])

  return (
    <div className="sa-shell">
      <aside className="sa-sidebar">
        <div className="sa-brand">
          <span className="sa-badge">AF</span>
          <div>
            <div className="sa-title">Admit Flow</div>
            <div className="sa-subtitle">Applicant Portal</div>
          </div>
        </div>

        <nav className="sa-nav" aria-label="Applicant sections">
          <button
            type="button"
            className={`sa-nav-item ${tab === 'workspace' ? 'is-active' : ''}`}
            onClick={() => setTab('workspace')}
          >
            {application ? 'Application Status' : 'New Application'}
          </button>
          <button
            type="button"
            className={`sa-nav-item ${tab === 'guidelines' ? 'is-active' : ''}`}
            onClick={() => setTab('guidelines')}
          >
            Checklist &amp; Rules
          </button>
        </nav>

        <div className="sa-sidebar-footer">
          <div className="sa-actor" title={applicantEmail}>
            {applicantEmail}
          </div>
          <button type="button" className="btn-ghost" onClick={() => void onLogout()}>
            Sign out
          </button>
        </div>
      </aside>

      <main className="sa-main">
        <header className="sa-topbar">
          <div>
            <h1>
              {tab === 'guidelines'
                ? 'Submission Checklist'
                : application
                  ? 'Application Status'
                  : 'Admission Application'}
            </h1>
            <p>
              {tab === 'guidelines'
                ? 'Verify document formats, category requirements, and post-submission rules.'
                : application
                  ? `Tracking reference ${application.applicationNo}`
                  : 'Submit your personal details and category documents for verification.'}
            </p>
          </div>

          {application && tab === 'workspace' && (
            <button
              type="button"
              className="btn-secondary"
              disabled={syncing}
              onClick={() => void handleRefreshStatus()}
            >
              {syncing ? 'Syncing…' : 'Refresh Status'}
            </button>
          )}
        </header>

        {notice && (
          <div
            className={`sa-banner ${notice.type === 'ok' ? 'is-ok' : 'is-err'}`}
            role={notice.type === 'err' ? 'alert' : 'status'}
          >
            {notice.text}
          </div>
        )}

        {tab === 'guidelines' ? (
          <section className="sa-card">
            <div className="card-head">
              <h2>Before You Submit</h2>
              <span className="card-tag">Requirements</span>
            </div>
            <ul className="sa-list">
              <li>Ensure your name and date of birth match your CET scorecard.</li>
              <li>Enter a 10-digit Indian mobile number without the country code.</li>
              <li>Attach all category-specific certificates; partial uploads can be retried before completion.</li>
              <li>Once submitted, use Refresh Status to monitor document verification and allotment.</li>
            </ul>
          </section>
        ) : application ? (
          <ApplicationStatus application={application} />
        ) : (
          <ApplicationForm loginEmail={applicantEmail} onSubmitted={handleSubmitted} />
        )}
      </main>
    </div>
  )
}