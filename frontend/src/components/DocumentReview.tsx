import { useEffect, useMemo, useState } from 'react'
import { getDocumentFile, listDocuments, reviewDocument } from '../api/applications'
import type { Application, UploadedDocument } from '../api/applications'
import { requiredDocuments } from '../documents'
import '../css/DocumentReview.css'

type Props = {
  application: Application
  onBack: () => void
}

function getStatusClass(status?: UploadedDocument['status']): string {
  if (status === 'VERIFIED') return 'pill-ok'
  if (status === 'REJECTED') return 'pill-err'
  if (status === 'PENDING') return 'pill-pending'
  return 'pill-muted'
}

function DocumentReview({ application, onBack }: Props) {
  const [documents, setDocuments] = useState<UploadedDocument[] | null>(null)
  const [reasons, setReasons] = useState<Record<number, string>>({})
  const [busyDocId, setBusyDocId] = useState<number | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const { applicationId } = application

  async function loadDocuments() {
    setLoading(true)
    setError('')
    try {
      const docs = await listDocuments(applicationId)
      setDocuments(Array.isArray(docs) ? docs : [])
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'Failed to load documents.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void loadDocuments()
  }, [applicationId])

  const requiredDocs = useMemo(
    () => requiredDocuments(application.category),
    [application.category],
  )

  const summary = useMemo(() => {
    if (!documents) return { verified: 0, pending: 0, rejected: 0 }
    return requiredDocs.reduce(
      (acc, { type }) => {
        const doc = documents.find((item) => item.docType === type)
        if (doc?.status === 'VERIFIED') acc.verified += 1
        else if (doc?.status === 'REJECTED') acc.rejected += 1
        else if (doc?.status === 'PENDING') acc.pending += 1
        return acc
      },
      { verified: 0, pending: 0, rejected: 0 },
    )
  }, [documents, requiredDocs])

  async function openFile(docId: number) {
    setError('')
    setBusyDocId(docId)
    // Open the tab first: browsers block tabs opened after awaiting a request
    const tab = window.open('', '_blank', 'noopener,noreferrer')
    let objectUrl: string | null = null

    try {
      const file = await getDocumentFile(applicationId, docId)
      objectUrl = URL.createObjectURL(file)
      if (tab) {
        tab.location.href = objectUrl
      }
      window.setTimeout(() => {
        if (objectUrl) URL.revokeObjectURL(objectUrl)
      }, 60_000)
    } catch (problem) {
      if (objectUrl) URL.revokeObjectURL(objectUrl)
      tab?.close()
      setError(problem instanceof Error ? problem.message : 'Could not open document.')
    } finally {
      setBusyDocId(null)
    }
  }

  async function review(docId: number, status: 'VERIFIED' | 'REJECTED') {
    const reason = (reasons[docId] ?? '').trim()
    if (status === 'REJECTED' && !reason) {
      setError('Enter a reason before rejecting a document.')
      return
    }

    setError('')
    setBusyDocId(docId)
    try {
      await reviewDocument(applicationId, docId, status, reason)
      const updated = await listDocuments(applicationId)
      setDocuments(updated)
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'Review action failed.')
    } finally {
      setBusyDocId(null)
    }
  }

  return (
    <main className="dr-page">
      <div className="dr-topbar">
        <button type="button" className="dr-btn-back" onClick={onBack}>
          ← Back to all applications
        </button>
        <button
          type="button"
          className="dr-btn-secondary"
          disabled={loading || busyDocId !== null}
          onClick={() => void loadDocuments()}
        >
          {loading ? 'Refreshing…' : 'Refresh'}
        </button>
      </div>

      <header className="dr-header">
        <div>
          <h1>{application.applicantName}</h1>
          <p className="dr-meta">
            <span className="dr-mono">{application.applicationNo}</span> • Category:{' '}
            <strong>{application.category}</strong> • Status:{' '}
            <strong>{application.status.replace(/_/g, ' ')}</strong>
          </p>
        </div>

        {documents && (
          <div className="dr-summary" aria-label="Verification summary">
            <span className="dr-pill pill-ok">{summary.verified} Verified</span>
            <span className="dr-pill pill-pending">{summary.pending} Pending</span>
            <span className="dr-pill pill-err">{summary.rejected} Rejected</span>
          </div>
        )}
      </header>

      {error && (
        <div className="dr-alert" role="alert">
          {error}
        </div>
      )}

      {loading && !documents && <p className="dr-empty">Loading documents…</p>}

      {documents && (
        <div className="dr-list">
          {requiredDocs.map(({ type, label }) => {
            const doc = documents.find((item) => item.docType === type)
            const isBusy = doc ? busyDocId === doc.docId : false
            const statusText = doc ? doc.status : 'NOT UPLOADED'

            return (
              <section key={type} className="dr-card">
                <div className="dr-card-head">
                  <div>
                    <h2>{label}</h2>
                    {doc?.rejectionReason && (
                      <p className="dr-reason">Rejection reason: {doc.rejectionReason}</p>
                    )}
                  </div>
                  <span className={`dr-pill ${getStatusClass(doc?.status)}`}>
                    {statusText.replace(/_/g, ' ')}
                  </span>
                </div>

                <div className="dr-card-actions">
                  {doc && (
                    <button
                      type="button"
                      className="dr-btn-secondary"
                      disabled={isBusy}
                      onClick={() => void openFile(doc.docId)}
                    >
                      {isBusy ? 'Opening…' : 'View file'}
                    </button>
                  )}

                  {doc?.status === 'PENDING' && (
                    <div className="dr-review-controls">
                      <button
                        type="button"
                        className="dr-btn-verify"
                        disabled={isBusy}
                        onClick={() => void review(doc.docId, 'VERIFIED')}
                      >
                        Verify
                      </button>

                      <input
                        id={`reason-${doc.docId}`}
                        type="text"
                        className="dr-reason-input"
                        maxLength={500}
                        placeholder="Rejection reason (required to reject)"
                        aria-label={`Reason for rejecting ${label}`}
                        disabled={isBusy}
                        value={reasons[doc.docId] ?? ''}
                        onChange={(event) =>
                          setReasons((prev) => ({ ...prev, [doc.docId]: event.target.value }))
                        }
                      />

                      <button
                        type="button"
                        className="dr-btn-reject"
                        disabled={isBusy}
                        onClick={() => void review(doc.docId, 'REJECTED')}
                      >
                        Reject
                      </button>
                    </div>
                  )}
                </div>
              </section>
            )
          })}
        </div>
      )}
    </main>
  )
}

export default DocumentReview