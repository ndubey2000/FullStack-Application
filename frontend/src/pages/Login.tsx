import { useState } from 'react'
import type { FormEvent } from 'react'
import { login } from '../api/auth'
import '../css/Login.css'

interface LoginProps {
  onLogin: (email: string, role: string, institutionId?: number | null) => Promise<void>
}

function Login({ onLogin }: LoginProps) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isLoading) return

    setError('')
    setIsLoading(true)

    const cleanEmail = email.trim().toLowerCase()
    try {
      const role = await login(cleanEmail, password)
      await onLogin(cleanEmail, role)
    } catch (problem) {
      setError(
        problem instanceof Error && problem.message
          ? problem.message
          : 'Invalid email or password. Please try again.'
      )
    } finally {
      setIsLoading(false)
    }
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
            <h2>Sign in to your account</h2>
            <p>Enter your institutional credentials to continue.</p>
          </header>

          {error && (
            <div className="login-alert" role="alert" aria-live="polite">
              {error}
            </div>
          )}

          <form className="login-form" onSubmit={handleSubmit} noValidate={false}>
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