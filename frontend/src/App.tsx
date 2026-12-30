import { useCallback, useEffect, useRef, useState } from 'react'
import { sessionStore } from './api/api'
import { logout, refresh, type UserRole } from './api/auth'
import { getMyApplication, type Application } from './api/applications'
import { getDashboardForRole, isUserRole } from './config/roles'
import Login from './components/Login'
import AdminDashboard from './dashboards/AdminDashboard'
import ApplicationDashboard from './dashboards/ApplicantDashboard'
import StaffDashboard from './dashboards/StaffDashboard'
import ApplicantRegistration from './components/ApplicantRegistration'
import './css/ApplicantRegistration.css'

const EMAIL_STORAGE_KEY = 'admitflow:userEmail'

function decodeEmailFromJwt(token: string): string {
  try {
    const [, payload] = token.split('.')
    if (!payload) return ''
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const json = JSON.parse(atob(base64)) as Record<string, unknown>
    if (typeof json.email === 'string' && json.email.trim()) return json.email
    if (typeof json.sub === 'string' && json.sub.trim()) return json.sub
    return ''
  } catch {
    return ''
  }
}

function App() {
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<UserRole | ''>('')
  const [institutionId, setInstitutionId] = useState<number | null>(null)
  const [application, setApplication] = useState<Application | null>(null)
  const [sessionNotice, setSessionNotice] = useState('')
  const [authScreen, setAuthScreen] = useState<'login' | 'register'>('login')
  const [registeredEmailHint, setRegisteredEmailHint] = useState('')
  const [isInitializing, setIsInitializing] = useState(true)

  const resetLocalSession = useCallback((notice = '') => {
    sessionStore.clear(false)
    sessionStorage.removeItem(EMAIL_STORAGE_KEY)
    setEmail('')
    setRole('')
    setInstitutionId(null)
    setApplication(null)
    setAuthScreen('login')
    setRegisteredEmailHint('')
    setSessionNotice(notice)
  }, [])

  const resetRef = useRef(resetLocalSession)
  resetRef.current = resetLocalSession

  useEffect(() => {
    sessionStore.configure({
      onChange: (session) => {
        setInstitutionId(session.institutionId)
      },
      onExpired: () => {
        resetRef.current('Your session expired. Please sign in again.')
      },
    })
    return () => {
      sessionStore.configure({})
    }
  }, [])

  useEffect(() => {
    let cancelled = false

    async function hydrate() {
      try {
        const session = await refresh()
        if (cancelled) return

        if (!isUserRole(session.role)) {
          sessionStore.clear(false)
          return
        }

        let existingApplication: Application | null = null
        if (session.role === 'APPLICANT') {
          existingApplication = await getMyApplication()
        }

        if (cancelled) return

        const restoredEmail =
          sessionStorage.getItem(EMAIL_STORAGE_KEY) ||
          decodeEmailFromJwt(session.accessToken)

        if (!restoredEmail) {
          sessionStore.clear(false)
          return
        }

        setSessionNotice('')
        setRegisteredEmailHint('')
        setApplication(existingApplication)
        setEmail(restoredEmail)
        setRole(session.role)
        setInstitutionId(session.institutionId)
      } catch {
        if (!cancelled) {
          sessionStore.clear(false)
          sessionStorage.removeItem(EMAIL_STORAGE_KEY)
        }
      } finally {
        if (!cancelled) {
          setIsInitializing(false)
        }
      }
    }

    void hydrate()
    return () => {
      cancelled = true
    }
  }, [])

  async function handleLogin(loginEmail: string, loginRole: string) {
    if (!isUserRole(loginRole)) {
      sessionStore.clear(false)
      throw new Error(`Unsupported role returned by server: ${loginRole}`)
    }

    try {
      let existingApplication: Application | null = null
      if (loginRole === 'APPLICANT') {
        existingApplication = await getMyApplication()
      }

      sessionStorage.setItem(EMAIL_STORAGE_KEY, loginEmail)
      setSessionNotice('')
      setRegisteredEmailHint('')
      setApplication(existingApplication)
      setEmail(loginEmail)
      setRole(loginRole)
      setInstitutionId(sessionStore.get().institutionId)
    } catch (err) {
      sessionStore.clear(false)
      sessionStorage.removeItem(EMAIL_STORAGE_KEY)
      throw err
    }
  }

  async function handleLogout() {
    try {
      await logout()
    } finally {
      resetLocalSession()
    }
  }

  if (isInitializing) {
    return (
      <main className="application-page">
        <p>Restoring session…</p>
      </main>
    )
  }

  if (!email || !role) {
    return (
      <div className="af-auth-shell">
        {sessionNotice && (
          <div className="session-banner" role="status">
            {sessionNotice}
            {registeredEmailHint ? ` (${registeredEmailHint})` : ''}
          </div>
        )}

        {authScreen === 'register' ? (
          <ApplicantRegistration
            onBackToLogin={(nextEmail, notice) => {
              setRegisteredEmailHint(nextEmail ?? '')
              if (notice) setSessionNotice(notice)
              setAuthScreen('login')
            }}
          />
        ) : (
          <div className="af-auth-card-wrap">
            <Login onLogin={handleLogin} />
            <div className="af-auth-footer">
              <span>New applicant?</span>
              <button
                type="button"
                className="af-auth-link"
                onClick={() => {
                  setSessionNotice('')
                  setRegisteredEmailHint('')
                  setAuthScreen('register')
                }}
              >
                Applicant Registration
              </button>
            </div>
          </div>
        )}
      </div>
    )
  }

  const dashboard = getDashboardForRole(role)

  switch (dashboard) {
    case 'SUPER_ADMIN':
      return (
        <AdminDashboard
          actorEmail={email}
          actorRole={role}
          actorInstitutionId={institutionId}
          onLogout={handleLogout}
        />
      )

    case 'ADMISSIONS':
      if (role === 'ADMIN_STAFF') {
        return (
          <AdminDashboard
            actorEmail={email}
            actorRole={role}
            actorInstitutionId={institutionId}
            onLogout={handleLogout}
          />
        )
      }
      return (
        <StaffDashboard
          actorEmail={email}
          actorRole={role}
          onLogout={handleLogout}
        />
      )

    case 'APPLICANT':
      return (
        <ApplicationDashboard
          initialApplication={application}
          applicantEmail={email}
          onLogout={handleLogout}
          onApplicationChange={setApplication}
        />
      )

    case 'STAFF_REVIEW':
    case 'PRINCIPAL':
    case 'ACCOUNTS':
      return (
        <StaffDashboard
          actorEmail={email}
          actorRole={role}
          onLogout={handleLogout}
        />
      )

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