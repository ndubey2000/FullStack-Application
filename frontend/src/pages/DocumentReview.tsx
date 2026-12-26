import { useEffect, useState } from 'react'
import { getDocumentFile, listDocuments, reviewDocument } from '../api/applications'
import type { Application, UploadedDocument } from '../api/applications'
import { requiredDocuments } from '../documents'

type Props = {
  application: Application
  onBack: () => void
}

function DocumentReview({ application, onBack }: Props) {
  const [documents, setDocuments] = useState<UploadedDocument[] | null>(null)
  const [reasons, setReasons] = useState<Record<number, string>>({})
  const [error, setError] = useState('')
  const { applicationId } = application

  useEffect(() => {
    listDocuments(applicationId)
      .then(setDocuments)
      .catch((problem: Error) => setError(problem.message))
  }, [applicationId])

  async function openFile(docId: number) {
    setError('')
    // Open the tab first: browsers block tabs opened after waiting for the server
    const tab = window.open('')
    try {
      const file = await getDocumentFile(applicationId, docId)
      if (tab) tab.location.href = URL.createObjectURL(file)
    } catch (problem) {
      tab?.close()
      setError((problem as Error).message)
    }
  }

  async function review(docId: number, status: 'VERIFIED' | 'REJECTED') {
    const reason = (reasons[docId] ?? '').trim()
    if (status === 'REJECTED' && !reason) {
      setError('Type a reason before rejecting')
      return
    }
    setError('')
    try {
      await reviewDocument(applicationId, docId, status, reason)
      setDocuments(await listDocuments(applicationId))
    } catch (problem) {
      setError((problem as Error).message)
    }
  }

  return (
    <main className="application-page">
      <button type="button" onClick={onBack}>
        Back to all applications
      </button>
      <h1>{application.applicantName}</h1>
      <p>
        {application.applicationNo}, category {application.category}
      </p>
      {error && <p className="field-error">{error}</p>}
      {!documents && !error && <p>Loading…</p>}

      {documents &&
        requiredDocuments(application.category).map(({ type, label }) => {
          const document = documents.find((item) => item.docType === type)

          return (
            <section key={type} className="document-section">
              <h2>{label}</h2>
              <p>Status: {document ? document.status : 'Not uploaded yet'}</p>
              {document?.rejectionReason && <p>Reason: {document.rejectionReason}</p>}

              {document && (
                <button type="button" onClick={() => openFile(document.docId)}>
                  View file
                </button>
              )}

              {document?.status === 'PENDING' && (
                <>
                  <button type="button" onClick={() => review(document.docId, 'VERIFIED')}>
                    Verify
                  </button>
                  <label htmlFor={`reason-${document.docId}`}>Reason, if rejecting</label>
                  <input
                    id={`reason-${document.docId}`}
                    maxLength={500}
                    value={reasons[document.docId] ?? ''}
                    onChange={(event) => setReasons({ ...reasons, [document.docId]: event.target.value })}
                  />
                  <button type="button" className="reject-button" onClick={() => review(document.docId, 'REJECTED')}>
                    Reject
                  </button>
                </>
              )}
            </section>
          )
        })}
    </main>
  )
}

export default DocumentReview