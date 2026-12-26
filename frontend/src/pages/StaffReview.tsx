import { useEffect, useState } from 'react'
import { listApplications } from '../api/applications'
import type { Application } from '../api/applications'
import DocumentReview from './DocumentReview'
import './ApplicationForm.css'

function StaffReview() {
  const [applications, setApplications] = useState<Application[] | null>(null)
  const [selected, setSelected] = useState<Application | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    listApplications()
      .then(setApplications)
      .catch((problem: Error) => setError(problem.message))
  }, [])

  if (selected) return <DocumentReview application={selected} onBack={() => setSelected(null)} />

  return (
    <main className="application-page">
      <h1>Applications to check</h1>
      {error && <p className="field-error">{error}</p>}
      {!applications && !error && <p>Loading…</p>}
      {applications?.length === 0 && <p>No applications yet.</p>}

      {applications?.map((application) => (
        <button key={application.applicationId} type="button" onClick={() => setSelected(application)}>
          {application.applicationNo} – {application.applicantName} ({application.category})
        </button>
      ))}
    </main>
  )
}

export default StaffReview