import { useCallback, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import {
  fetchPublicInstitutions,
  registerApplicant,
  type InstitutionOption,
} from '../api/auth'
import { ApiError } from '../api/api'
import '../css/ApplicantRegistration.css'

interface ApplicantRegistrationProps {
  onBackToLogin: (prefilledEmail?: string, notice?: string) => void
}

function getErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) return err.message
  if (err instanceof Error) return err.message
  return fallback
}

export default function ApplicantRegistration({
  onBackToLogin,
}: ApplicantRegistrationProps) {
  const [institutions, setInstitutions] = useState<InstitutionOption[]>([])
  const [loadingInstitutions, setLoadingInstitutions] = useState(true)
  const [institutionId, setInstitutionId] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [registeredEmail, setRegisteredEmail] = useState('')

  const loadInstitutions = useCallback(async () => {
    setLoadingInstitutions(true)
    setError('')
    try {
      const list = await fetchPublicInstitutions()
      const safeList = Array.isArray(list) ? list : []
      setInstitutions(safeList)
      setInstitutionId((prev) => {
        if (prev && safeList.some((inst) => String(inst.institutionId) === prev)) {
          return prev
        }
        return safeList.length === 1 ? String(safeList[0].institutionId) : ''
      })
    } catch (err) {
      setError(getErrorMessage(err, 'Could not load available institutions.'))
      setInstitutions([])
    } finally {
      setLoadingInstitutions(false)
    }
  }, [])

  useEffect(() => {
    void loadInstitutions()
  }, [loadInstitutions])

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setError('')
    setSuccessMessage('')

    const parsedInstId = Number(institutionId)
    const allowedInstitution = institutions.find(
      (inst) => inst.institutionId === parsedInstId,
    )

    if (!allowedInstitution) {
      setError('Please select a valid institution from the available list.')
      return
    }

    const cleanEmail = email.trim().toLowerCase()
    if (!cleanEmail) {
      setError('Enter a valid email address.')
      return
    }

    if (password.length < 8 || password.length > 15) {
      setError('Password must be between 8 and 15 characters long.')
      return
    }

    if (password !== confirmPassword) {
      setError('Password and confirmation do not match.')
      return
    }

    setSubmitting(true)
    try {
      const serverMessage = await registerApplicant({
        institutionId: allowedInstitution.institutionId,
        email: cleanEmail,
        password,
      })
      setRegisteredEmail(cleanEmail)
      setSuccessMessage(
        typeof serverMessage === 'string' && serverMessage.trim()
          ? serverMessage
          : `Applicant account registered for ${cleanEmail}. You can now sign in.`,
      )
      setPassword('')
      setConfirmPassword('')
    } catch (err) {
      setError(getErrorMessage(err, 'Could not complete applicant registration.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="ar-page">
      <section className="ar-card" aria-labelledby="applicant-reg-title">
        <div className="ar-head">
          <div>
            <h1 id="applicant-reg-title">Applicant Registration</h1>
            <p className="ar-subtitle">
              Create your applicant account for an approved institution.
            </p>
          </div>
          <span className="ar-tag">Public</span>
        </div>

        {error && (
          <div className="ar-banner is-err" role="alert">
            <div className="ar-banner-row">
              <span>{error}</span>
              {!loadingInstitutions && institutions.length === 0 && (
                <button
                  type="button"
                  className="ar-btn-ghost"
                  onClick={() => void loadInstitutions()}
                >
                  Retry
                </button>
              )}
            </div>
          </div>
        )}

        {successMessage && (
          <div className="ar-banner is-ok" role="status">
            <p>{successMessage}</p>
            <div className="ar-actions">
              <button
                type="button"
                className="ar-btn-primary"
                onClick={() =>
                  onBackToLogin(
                    registeredEmail || email.trim().toLowerCase(),
                    'Registration complete. Sign in with your new applicant credentials.',
                  )
                }
              >
                Proceed to Login
              </button>
            </div>
          </div>
        )}

        <form className="ar-form" onSubmit={handleSubmit}>
          <label className="ar-field" htmlFor="reg-institution">
            Institution
            <select
              id="reg-institution"
              name="institutionId"
              required
              disabled={loadingInstitutions || submitting || institutions.length === 0}
              value={institutionId}
              onChange={(e) => setInstitutionId(e.target.value)}
            >
              <option value="">
                {loadingInstitutions
                  ? 'Loading institutions…'
                  : institutions.length === 0
                    ? 'No institutions available'
                    : 'Select an institution'}
              </option>
              {institutions.map((inst) => (
                <option key={inst.institutionId} value={String(inst.institutionId)}>
                  {inst.code ? `${inst.code} — ${inst.name}` : inst.name}
                </option>
              ))}
            </select>
          </label>

          <label className="ar-field" htmlFor="reg-email">
            Email address
            <input
              id="reg-email"
              name="email"
              type="email"
              autoComplete="email"
              required
              disabled={submitting}
              placeholder="applicant@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </label>

          <label className="ar-field" htmlFor="reg-password">
            Password (8–15 characters)
            <input
              id="reg-password"
              name="password"
              type="password"
              autoComplete="new-password"
              required
              minLength={8}
              maxLength={15}
              disabled={submitting}
              placeholder="8 to 15 characters"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </label>

          <label className="ar-field" htmlFor="reg-confirm-password">
            Confirm password
            <input
              id="reg-confirm-password"
              name="confirmPassword"
              type="password"
              autoComplete="new-password"
              required
              minLength={8}
              maxLength={15}
              disabled={submitting}
              placeholder="Re-enter your password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </label>

          <div className="ar-actions">
            <button
              type="button"
              className="ar-btn-ghost"
              disabled={submitting}
              onClick={() => onBackToLogin()}
            >
              Back to Login
            </button>
            <button
              type="submit"
              className="ar-btn-primary"
              disabled={submitting || loadingInstitutions || institutions.length === 0}
            >
              {submitting ? 'Registering…' : 'Register Applicant'}
            </button>
          </div>
        </form>
      </section>
    </main>
  )
}