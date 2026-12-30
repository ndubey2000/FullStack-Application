import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { getDocumentFile, listDocuments, reviewDocument } from '../api/applications'
import type { Application, DocumentReviewStatus, UploadedDocument } from '../api/applications'
import { ApiError } from '../api/api'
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

function getErrorMessage(problem: unknown, fallback: string): string {
  if (problem instanceof ApiError) {
    if (problem.status === 409) {
      return `Conflict while reviewing document: ${problem.message}`
    }
    return problem.message
  }
  if (problem instanceof Error) return problem.message
  return fallback
}

function DocumentReview({ application, onBack }: Props) {
  const { applicationId, applicationNo, applicantName, category, status } = application

  const [documents, setDocuments] = useState<UploadedDocument[] | null>(null)
  const [reasons, setReasons] = useState<Record<number, string>>({})
  const [busyDocId, setBusyDocId] = useState<number | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestSeqRef = useRef(0)

  const loadDocuments = useCallback(async () => {
    const seq = ++requestSeqRef.current
    setLoading(true)
    setError('')
    try {
      const docs = await listDocuments(applicationId)
      if (seq !== requestSeqRef.current) return
      setDocuments(Array.isArray(docs) ? docs : [])
    } catch (problem) {
      if (seq !== requestSeqRef.current) return
      setError(getErrorMessage(problem, 'Failed to load documents.'))
    } finally {
      if (seq === requestSeqRef.current) {
        setLoading(false)
      }
    }
  }, [applicationId])

  useEffect(() => {
    void loadDocuments()
    return () => {
      requestSeqRef.current += 1
    }
  }, [loadDocuments])

  const requiredDocs = useMemo(() => requiredDocuments(category), [category])

  const docByType = useMemo(() => {
    const map = new Map<string, UploadedDocument>()
    if (!documents) return map
    for (const doc of documents) {
      map.set(doc.docType, doc)
    }
    return map
  }, [documents])

  const summary = useMemo(() => {
    if (!documents) return { verified: 0, pending: 0, rejected: 0 }
    let verified = 0
    let pending = 0
    let rejected = 0

    for (const { type } of requiredDocs) {
      const doc = docByType.get(type)
      if (doc?.status === 'VERIFIED') verified += 1
      else if (doc?.status === 'REJECTED') rejected += 1
      else if (doc?.status === 'PENDING') pending += 1
    }
    return { verified, pending, rejected }
  }, [documents, docByType, requiredDocs])

  async function openFile(docId: number) {
    setError('')
    setBusyDocId(docId)
    // Open the tab synchronously before awaiting so popup blockers don't drop it.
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
      setError(getErrorMessage(problem, 'Could not open document.'))
    } finally {
      setBusyDocId(null)
    }
  }

  async function handleReview(docId: number, nextStatus: DocumentReviewStatus) {
    const reason = (reasons[docId] ?? '').trim()
    if (nextStatus === 'REJECTED' && !reason) {
      setError('Enter a reason before rejecting a document.')
      return
    }

    setError('')
    setBusyDocId(docId)
    const seq = ++requestSeqRef.current

    try {
      await reviewDocument(applicationId, docId, {
        status: nextStatus,
        reason: nextStatus === 'REJECTED' ? reason : undefined,
      })

      setReasons((prev) => {
        if (!(docId in prev)) return prev
        const next = { ...prev }
        delete next[docId]
        return next
      })

      const updated = await listDocuments(applicationId)
      if (seq !== requestSeqRef.current) return
      setDocuments(Array.isArray(updated) ? updated : [])
    } catch (problem) {
      if (seq !== requestSeqRef.current) return
      setError(getErrorMessage(problem, 'Review action failed.'))
    } finally {
      if (seq === requestSeqRef.current) {
        setBusyDocId(null)
      }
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
          <h1>{applicantName}</h1>
          <p className="dr-meta">
            <span className="dr-mono">{applicationNo}</span> • Category:{' '}
            <strong>{category}</strong> • Status:{' '}
            <strong>{status.replace(/_/g, ' ')}</strong>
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
            const doc = docByType.get(type)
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
                        onClick={() => void handleReview(doc.docId, 'VERIFIED')}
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
                        onClick={() => void handleReview(doc.docId, 'REJECTED')}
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