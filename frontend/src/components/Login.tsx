import { useState } from 'react'
import type { FormEvent } from 'react'
import { login, selectLoginInstitution, type LoginChallengePayload } from '../api/auth'
import { ApiError } from '../api/api'
import '../css/Login.css'

interface LoginProps {
  onLogin: (email: string, role: string, institutionId?: number | null) => Promise<void>
}

function getErrorMessage(problem: unknown): string {
  if (problem instanceof ApiError) {
    if (problem.status === 401) return 'Invalid email or password. Please try again.'
    if (problem.status === 403) return 'Your account does not have access to this portal.'
    return problem.message
  }
  if (problem instanceof Error && problem.message) {
    return problem.message
  }
  return 'Invalid email or password. Please try again.'
}

function Login({ onLogin }: LoginProps) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [challenge, setChallenge] = useState<LoginChallengePayload | null>(null)
  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isLoading) return

    setError('')
    setIsLoading(true)

    const cleanEmail = email.trim().toLowerCase()
    try {
      if (challenge) {
        const institutionId = Number(selectedInstitutionId)
        if (!Number.isInteger(institutionId) || institutionId <= 0) {
          setError('Please select an institution to continue.')
          return
        }
        const session = await selectLoginInstitution(challenge.challengeToken, institutionId)
        await onLogin(cleanEmail, session.role, session.institutionId ?? null)
        return
      }

      const result = await login(cleanEmail, password)

      if (result.status === 'authenticated') {
        await onLogin(
          cleanEmail,
          result.session.role,
          result.session.institutionId ?? null
        )
        return
      }

      setChallenge(result.challenge)
      setSelectedInstitutionId(
        result.challenge.institutions.length === 1
          ? String(result.challenge.institutions[0].institutionId)
          : ''
      )
    } catch (problem) {
      if (challenge && problem instanceof ApiError && problem.status === 401) {
        setChallenge(null)
        setSelectedInstitutionId('')
        setError('Your sign-in session expired. Please enter your password again.')
      } else {
        setError(getErrorMessage(problem))
      }
    } finally {
    setIsLoading(false)
  }
}

function handleBackToCredentials() {
  setChallenge(null)
  setSelectedInstitutionId('')
  setError('')
}

return (
  <div className="login-shell">
    <aside className="login-brand-panel" aria-label="About Admit Flow">
      <div className="brand-mark">
        <div className="brand-icon" aria-hidden="true">AF</div>
        <span className="brand-name">Admit Flow</span>
      </div>

      <div className="brand-copy">
        <h1>Streamlined admissions for modern institutes.</h1>
        <p>
          Review applications, manage applicant documents, and coordinate
          decisions from a single, secure workspace.
        </p>
      </div>

      <div className="brand-footer">
        <span className="status-dot" aria-hidden="true" />
        <span>Admissions Portal • Secure Sign-In</span>
      </div>
    </aside>

    <main className="login-form-panel">
      <div className="login-card">
        <header className="login-header">
          <h2>{challenge ? 'Select your institution' : 'Sign in to your account'}</h2>
          <p>
            {challenge
              ? 'Your account belongs to multiple institutions. Choose one to continue.'
              : 'Enter your institutional credentials to continue.'}
          </p>
        </header>

        {error && (
          <div className="login-alert" role="alert" aria-live="polite">
            {error}
          </div>
        )}

        <form className="login-form" onSubmit={handleSubmit}>
          {challenge ? (
            <>
              <div className="form-group">
                <label htmlFor="institution">Institution</label>
                <select
                  id="institution"
                  name="institution"
                  required
                  disabled={isLoading}
                  value={selectedInstitutionId}
                  onChange={(event) => setSelectedInstitutionId(event.target.value)}
                >
                  <option value="">Choose an institution…</option>
                  {challenge.institutions.map((inst) => (
                    <option key={inst.institutionId} value={inst.institutionId}>
                      {inst.name} ({inst.code})
                    </option>
                  ))}
                </select>
              </div>

              <button
                type="submit"
                className="login-submit"
                disabled={isLoading || !selectedInstitutionId}
              >
                {isLoading ? 'Continuing…' : 'Continue'}
              </button>

              <button
                type="button"
                className="toggle-password"
                disabled={isLoading}
                onClick={handleBackToCredentials}
              >
                Use a different account
              </button>
            </>
          ) : (
            <>
              <div className="form-group">
                <label htmlFor="email">Email address</label>
                <input
                  id="email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  placeholder="name@institute.edu"
                  required
                  disabled={isLoading}
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                />
              </div>

              <div className="form-group">
                <label htmlFor="password">Password</label>
                <div className="password-wrapper">
                  <input
                    id="password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    placeholder="Enter your password"
                    required
                    disabled={isLoading}
                    value={password}
                    onChange={(event) => setPassword(event.target.value)}
                  />
                  <button
                    type="button"
                    className="toggle-password"
                    onClick={() => setShowPassword((prev) => !prev)}
                    disabled={isLoading}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    aria-pressed={showPassword}
                  >
                    {showPassword ? 'Hide' : 'Show'}
                  </button>
                </div>
              </div>

              <button
                type="submit"
                className="login-submit"
                disabled={isLoading}
              >
                {isLoading ? 'Signing in…' : 'Sign in'}
              </button>
            </>
          )}
        </form>

        <footer className="login-help">
          Need access or forgot your password? Contact your institute
          administrator.
        </footer>
      </div>
    </main>
  </div>
)
}

export default Login