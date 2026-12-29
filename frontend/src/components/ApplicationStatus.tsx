import { useEffect, useMemo, useRef, useState } from 'react'
import type { ChangeEvent } from 'react'
import { listDocuments, uploadDocument } from '../api/applications'
import type { Application, UploadedDocument } from '../api/applications'
import { checkFile, requiredDocuments } from '../documents'
import '../css/ApplicationStatus.css'

const STATUS_TEXT: Record<UploadedDocument['status'], string> = {
  PENDING: 'Uploaded – waiting to be checked',
  VERIFIED: 'Verified',
  REJECTED: 'Rejected – re-upload required',
}

function getStatusPillClass(status?: UploadedDocument['status']): string {
  if (status === 'VERIFIED') return 'pill-ok'
  if (status === 'REJECTED') return 'pill-err'
  if (status === 'PENDING') return 'pill-pending'
  return 'pill-muted'
}

function ApplicationStatus({ application }: { application: Application }) {
  const [documents, setDocuments] = useState<UploadedDocument[] | null>(null)
  const [busyType, setBusyType] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const inputRefs = useRef<Record<string, HTMLInputElement | null>>({})
  const { applicationId } = application

  async function loadDocuments(cancelledRef?: { current: boolean }) {
    setLoading(true)
    setError('')
    try {
      const docs = await listDocuments(applicationId)
      if (!cancelledRef?.current) {
        setDocuments(Array.isArray(docs) ? docs : [])
      }
    } catch (problem) {
      if (!cancelledRef?.current) {
        setError(problem instanceof Error ? problem.message : 'Failed to load documents.')
      }
    } finally {
      if (!cancelledRef?.current) {
        setLoading(false)
      }
    }
  }

  useEffect(() => {
    const cancelledRef = { current: false }
    void loadDocuments(cancelledRef)
    return () => {
      cancelledRef.current = true
    }
  }, [applicationId])

  const requiredDocs = useMemo(
    () => requiredDocuments(application.category),
    [application.category],
  )

  const summary = useMemo(() => {
    if (!documents) return { verified: 0, pending: 0, rejected: 0, missing: requiredDocs.length }
    let verified = 0
    let pending = 0
    let rejected = 0
    let missing = 0

    for (const { type } of requiredDocs) {
      const doc = documents.find((item) => item.docType === type)
      if (!doc) missing += 1
      else if (doc.status === 'VERIFIED') verified += 1
      else if (doc.status === 'REJECTED') rejected += 1
      else pending += 1
    }
    return { verified, pending, rejected, missing }
  }, [documents, requiredDocs])

  async function handleUpload(type: string, event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return

    const problem = checkFile(file)
    if (problem) {
      setError(problem)
      event.target.value = ''
      return
    }

    setError('')
    setBusyType(type)
    try {
      await uploadDocument(applicationId, type, file)
      const updated = await listDocuments(applicationId)
      setDocuments(Array.isArray(updated) ? updated : [])
    } catch (uploadProblem) {
      setError(uploadProblem instanceof Error ? uploadProblem.message : 'Upload failed.')
    } finally {
      setBusyType(null)
      const input = inputRefs.current[type]
      if (input) input.value = ''
    }
  }

  return (
    <main className="as-page">
      <header className="as-header">
        <div>
          <span className="as-eyebrow">Application Submitted</span>
          <h1>{application.applicantName}</h1>
          <p className="as-meta">
            Application No: <strong className="as-mono">{application.applicationNo}</strong> • Category:{' '}
            <strong>{application.category}</strong> • Status:{' '}
            <strong>{application.status.replace(/_/g, ' ')}</strong>
          </p>
        </div>

        <button
          type="button"
          className="as-btn-secondary"
          disabled={loading || busyType !== null}
          onClick={() => void loadDocuments()}
        >
          {loading ? 'Refreshing…' : 'Refresh status'}
        </button>
      </header>

      <section className="as-kpis" aria-label="Document status summary">
        <div className="as-kpi">
          <span>Verified</span>
          <strong className="text-ok">{summary.verified}</strong>
        </div>
        <div className="as-kpi">
          <span>Pending Review</span>
          <strong className="text-pending">{summary.pending}</strong>
        </div>
        <div className="as-kpi">
          <span>Action Needed</span>
          <strong className="text-err">{summary.rejected + summary.missing}</strong>
        </div>
      </section>

      {error && (
        <div className="as-alert" role="alert">
          {error}
        </div>
      )}

      <section className="as-panel" aria-labelledby="as-docs-heading">
        <div className="as-panel-head">
          <div>
            <h2 id="as-docs-heading">Your documents</h2>
            <p>PDF, JPG, or PNG • Up to 2 MB each. Rejected items can be re-uploaded.</p>
          </div>
          <span className="as-counter">
            {summary.verified} / {requiredDocs.length} verified
          </span>
        </div>

        {loading && !documents && <p className="as-empty">Loading documents…</p>}

        {documents && (
          <div className="as-list">
            {requiredDocs.map(({ type, label }) => {
              const doc = documents.find((item) => item.docType === type)
              const canUpload = !doc || doc.status === 'REJECTED'
              const isBusy = busyType === type
              const cardClass =
                doc?.status === 'VERIFIED'
                  ? 'is-ok'
                  : doc?.status === 'REJECTED'
                    ? 'is-err'
                    : ''

              return (
                <div key={type} className={`as-item ${cardClass}`}>
                  <div className="as-item-main">
                    <div className="as-item-top">
                      <label className="as-label" htmlFor={type}>
                        {label}
                      </label>
                      <span className={`as-pill ${getStatusPillClass(doc?.status)}`}>
                        {doc ? doc.status : 'NOT UPLOADED'}
                      </span>
                    </div>

                    <p className="as-status-copy">
                      {doc ? STATUS_TEXT[doc.status] : 'Not uploaded yet'}
                    </p>

                    {doc?.rejectionReason && (
                      <p className="as-reason">Reason: {doc.rejectionReason}</p>
                    )}
                  </div>

                  {canUpload && (
                    <div className="as-actions">
                      <input
                        ref={(el) => {
                          inputRefs.current[type] = el
                        }}
                        id={type}
                        type="file"
                        className="as-file-input"
                        accept=".pdf,.jpg,.jpeg,.png"
                        disabled={isBusy}
                        onChange={(event) => void handleUpload(type, event)}
                      />
                      <label htmlFor={type} className="as-btn-upload">
                        {isBusy
                          ? 'Uploading…'
                          : doc?.status === 'REJECTED'
                            ? 'Re-upload'
                            : 'Upload file'}
                      </label>
                    </div>
                  )}
                </div>
              )
            })}
          </div>
        )}
      </section>
    </main>
  )
}

export default ApplicationStatus