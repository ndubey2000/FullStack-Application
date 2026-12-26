import { useEffect, useState } from 'react'
import type { ChangeEvent } from 'react'
import { listDocuments, uploadDocument } from '../api/applications'
import type { Application, UploadedDocument } from '../api/applications'
import { checkFile, requiredDocuments } from '../documents'
import './ApplicationForm.css'

const STATUS_TEXT = {
  PENDING: 'Uploaded – waiting to be checked',
  VERIFIED: 'Verified',
  REJECTED: 'Rejected',
}

function ApplicationStatus({ application }: { application: Application }) {
  const [documents, setDocuments] = useState<UploadedDocument[] | null>(null)
  const [error, setError] = useState('')
  const { applicationId } = application

  useEffect(() => {
    listDocuments(applicationId)
      .then(setDocuments)
      .catch((problem: Error) => setError(problem.message))
  }, [applicationId])

  async function handleUpload(type: string, event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return

    const problem = checkFile(file)
    setError(problem)
    if (problem) {
      event.target.value = ''
      return
    }
    try {
      await uploadDocument(applicationId, type, file)
      setDocuments(await listDocuments(applicationId))
    } catch (uploadProblem) {
      setError((uploadProblem as Error).message)
    }
  }

  return (
    <main className="application-page">
      <h1>Application submitted</h1>
      <p>
        {application.applicantName}, your application number is <strong>{application.applicationNo}</strong>.
      </p>

      <section className="document-section">
        <h2>Your documents</h2>
        {error && <p className="field-error">{error}</p>}
        {!documents && !error && <p>Loading…</p>}

        {documents &&
          requiredDocuments(application.category).map(({ type, label }) => {
            const document = documents.find((item) => item.docType === type)
            const canUpload = !document || document.status === 'REJECTED'

            return (
              <div key={type} className="document-row">
                <label htmlFor={type}>{label}</label>
                <p className={document?.status === 'VERIFIED' ? 'form-success' : undefined}>
                  {document ? STATUS_TEXT[document.status] : 'Not uploaded yet'}
                </p>
                {document?.rejectionReason && <p className="field-error">Reason: {document.rejectionReason}</p>}
                {canUpload && (
                  <input
                    id={type}
                    type="file"
                    accept=".pdf,.jpg,.jpeg,.png"
                    onChange={(event) => handleUpload(type, event)}
                  />
                )}
              </div>
            )
          })}
      </section>
    </main>
  )
}

export default ApplicationStatus