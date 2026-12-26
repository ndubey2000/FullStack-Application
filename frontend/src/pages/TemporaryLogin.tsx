import { useState } from 'react'
import type { FormEvent } from 'react'
import { login } from '../api/applications'
import './ApplicationForm.css'

// TEMPORARY: remove this page when the team's real login screen is ready
function TemporaryLogin({ onLogin }: { onLogin: (email: string, role: string) => Promise<void> }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    const cleanEmail = email.trim().toLowerCase()
    try {
      const role = await login(cleanEmail, password)
      await onLogin(cleanEmail, role)
    } catch (problem) {
      setError((problem as Error).message)
    }
  }

  return (
    <main className="application-page">
      <h1>Log in (temporary)</h1>
      <form onSubmit={handleSubmit}>
        <label htmlFor="email">Email</label>
        <input id="email" type="email" required value={email} onChange={(event) => setEmail(event.target.value)} />

        <label htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
        />

        <button type="submit">Log in</button>
      </form>
      {error && <p className="field-error">{error}</p>}
    </main>
  )
}

export default TemporaryLogin