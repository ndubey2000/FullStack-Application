import { useEffect, useState } from 'react'
import { clearSession, setSessionExpiredHandler } from './api/api'
import { logout, type UserRole } from './api/auth'
import { getMyApplication, type Application } from './api/applications'
import { getDashboardForRole, isUserRole } from './config/roles'
import Login from './pages/Login'
import ApplicationForm from './dashboards/ApplicationForm'
import ApplicationStatus from './components/ApplicationStatus'
import StaffReview from './dashboards/StaffReview'
import SuperAdminDashboard from './dashboards/SuperAdminDashboard'

function App() {
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<UserRole | ''>('')
  const [application, setApplication] = useState<Application | null>(null)
  const [sessionNotice, setSessionNotice] = useState('')

  function resetLocalSession(notice = '') {
    clearSession()
    setEmail('')
    setRole('')
    setApplication(null)
    setSessionNotice(notice)
  }

  useEffect(() => {
    setSessionExpiredHandler(() => {
      resetLocalSession('Your session expired. Please sign in again.')
    })
    return () => setSessionExpiredHandler(null)
  }, [])

  async function handleLogin(loginEmail: string, loginRole: string) {
    if (!isUserRole(loginRole)) {
      throw new Error(`Unsupported role returned by server: ${loginRole}`)
    }

    let existingApplication: Application | null = null
    if (loginRole === 'APPLICANT') {
      existingApplication = await getMyApplication()
    }

    setSessionNotice('')
    setApplication(existingApplication)
    setEmail(loginEmail)
    setRole(loginRole)
  }

  async function handleLogout() {
    try {
      await logout()
    } finally {
      resetLocalSession()
    }
  }

  if (!email || !role) {
    return (
      <>
        {sessionNotice && (
          <div className="session-banner" role="status">
            {sessionNotice}
          </div>
        )}
        <Login onLogin={handleLogin} />
      </>
    )
  }

  const dashboard = getDashboardForRole(role)

  switch (dashboard) {
    case 'SUPER_ADMIN':
      return <SuperAdminDashboard actorEmail={email} onLogout={handleLogout} />

    case 'APPLICANT':
      if (!application) {
        return <ApplicationForm loginEmail={email} onSubmitted={setApplication} />
      }
      return <ApplicationStatus application={application} />

    case 'STAFF_REVIEW':
    case 'ADMISSIONS':
    case 'PRINCIPAL':
    case 'ACCOUNTS':
      // Swap these cases to dedicated dashboards as you build them
      return <StaffReview />

    default:
      return (
        <main className="application-page">
          <h1>Unsupported role</h1>
          <p>No workspace is configured for role: {role}</p>
          <button type="button" onClick={() => void handleLogout()}>
            Sign out
          </button>
        </main>
      )
  }
}

export default App