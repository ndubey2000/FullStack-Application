import { useState } from 'react'
import { getMyApplication } from './api/applications'
import type { Application } from './api/applications'
import ApplicationForm from './pages/ApplicationForm'
import ApplicationStatus from './pages/ApplicationStatus'
import StaffReview from './pages/StaffReview'
import TemporaryLogin from './pages/TemporaryLogin'

function App() {
  const [email, setEmail] = useState('')
  const [role, setRole] = useState('')
  const [application, setApplication] = useState<Application | null>(null)

  async function handleLogin(loginEmail: string, loginRole: string) {
    if (loginRole === 'APPLICANT') {
      setApplication(await getMyApplication())
    }
    setEmail(loginEmail)
    setRole(loginRole)
  }

  if (!email) return <TemporaryLogin onLogin={handleLogin} />
  if (role !== 'APPLICANT') return <StaffReview />
  if (!application) return <ApplicationForm loginEmail={email} onSubmitted={setApplication} />
  return <ApplicationStatus application={application} />
}

export default App