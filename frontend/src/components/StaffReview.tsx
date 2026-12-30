import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { listApplications, type Application } from '../api/applications'
import { ApiError } from '../api/api'
import DocumentReview from './DocumentReview'
import '../css/StaffReview.css'

type BucketFilter = 'ALL' | 'PENDING' | 'VERIFIED' | 'REJECTED'

function formatStatus(status: string): string {
  return status.replace(/_/g, ' ').trim().toUpperCase()
}

function getBucket(status: string): Exclude<BucketFilter, 'ALL'> {
  const s = status.toUpperCase()
  if (s.includes('VERIF') || s.includes('APPROV') || s.includes('ALLOT')) return 'VERIFIED'
  if (s.includes('REJECT')) return 'REJECTED'
  return 'PENDING'
}

function getStatusClass(status: string): string {
  const bucket = getBucket(status)
  if (bucket === 'VERIFIED') return 'pill-ok'
  if (bucket === 'REJECTED') return 'pill-err'
  return 'pill-pending'
}

function getErrorMessage(problem: unknown): string {
  if (problem instanceof ApiError) return problem.message
  if (problem instanceof Error) return problem.message
  return 'Failed to load applications.'
}

function StaffReview() {
  const [applications, setApplications] = useState<Application[] | null>(null)
  const [selected, setSelected] = useState<Application | null>(null)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [bucketFilter, setBucketFilter] = useState<BucketFilter>('ALL')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestSeqRef = useRef(0)

  const loadApplications = useCallback(async () => {
    const seq = ++requestSeqRef.current
    setLoading(true)
    setError('')
    try {
      const data = await listApplications()
      if (seq !== requestSeqRef.current) return
      setApplications(Array.isArray(data) ? data : [])
    } catch (problem) {
      if (seq !== requestSeqRef.current) return
      setError(getErrorMessage(problem))
    } finally {
      if (seq === requestSeqRef.current) {
        setLoading(false)
      }
    }
  }, [])

  useEffect(() => {
    void loadApplications()
    return () => {
      requestSeqRef.current += 1
    }
  }, [loadApplications])

  const { statuses, counts } = useMemo(() => {
    const items = applications ?? []
    const statusSet = new Set<string>()
    let verified = 0
    let rejected = 0
    let pending = 0

    for (const app of items) {
      const normalized = app.status.toUpperCase()
      statusSet.add(normalized)
      const bucket = getBucket(normalized)
      if (bucket === 'VERIFIED') verified += 1
      else if (bucket === 'REJECTED') rejected += 1
      else pending += 1
    }

    return {
      statuses: Array.from(statusSet).sort(),
      counts: {
        total: items.length,
        pending,
        verified,
        rejected,
      },
    }
  }, [applications])

  const filtered = useMemo(() => {
    if (!applications) return []
    const q = search.trim().toLowerCase()
    return applications.filter((app) => {
      const normalizedStatus = app.status.toUpperCase()
      const matchesBucket = bucketFilter === 'ALL' || getBucket(normalizedStatus) === bucketFilter
      if (!matchesBucket) return false

      const matchesStatus = statusFilter === 'ALL' || normalizedStatus === statusFilter
      if (!matchesStatus) return false
      if (!q) return true

      return (
        String(app.applicationId).includes(q) ||
        app.applicationNo.toLowerCase().includes(q) ||
        app.applicantName.toLowerCase().includes(q) ||
        app.category.toLowerCase().includes(q) ||
        normalizedStatus.toLowerCase().includes(q)
      )
    })
  }, [applications, search, statusFilter, bucketFilter])

  const hasActiveFilters = Boolean(search.trim()) || statusFilter !== 'ALL' || bucketFilter !== 'ALL'

  const clearFilters = useCallback(() => {
    setSearch('')
    setStatusFilter('ALL')
    setBucketFilter('ALL')
  }, [])

  const toggleBucket = useCallback((next: BucketFilter) => {
    setStatusFilter('ALL')
    setBucketFilter((prev) => (prev === next ? 'ALL' : next))
  }, [])

  const handleBackFromReview = useCallback(() => {
    setSelected(null)
    void loadApplications()
  }, [loadApplications])

  if (selected) {
    return (
      <DocumentReview
        application={selected}
        onBack={handleBackFromReview}
      />
    )
  }

  return (
    <main className="sr-page">
      <header className="sr-header">
        <div>
          <span className="sr-eyebrow">Verification Queue</span>
          <h1>Applications to Review</h1>
          <p>Select an applicant to inspect and verify submitted documents.</p>
        </div>
        <button
          type="button"
          className="sr-btn-secondary"
          disabled={loading}
          onClick={() => void loadApplications()}
        >
          {loading ? 'Refreshing…' : 'Refresh'}
        </button>
      </header>

      {error && (
        <div className="sr-alert" role="alert">
          <span>{error}</span>
          <button
            type="button"
            className="sr-alert-retry"
            onClick={() => void loadApplications()}
          >
            Retry
          </button>
        </div>
      )}

      <section className="sr-stats" aria-label="Application review counts">
        <button
          type="button"
          className={`sr-stat ${bucketFilter === 'ALL' ? 'is-active' : ''}`}
          onClick={() => toggleBucket('ALL')}
        >
          <span>Total</span>
          <strong>{counts.total}</strong>
        </button>
        <button
          type="button"
          className={`sr-stat sr-stat-pending ${bucketFilter === 'PENDING' ? 'is-active' : ''}`}
          onClick={() => toggleBucket('PENDING')}
        >
          <span>Pending</span>
          <strong>{counts.pending}</strong>
        </button>
        <button
          type="button"
          className={`sr-stat sr-stat-ok ${bucketFilter === 'VERIFIED' ? 'is-active' : ''}`}
          onClick={() => toggleBucket('VERIFIED')}
        >
          <span>Verified</span>
          <strong>{counts.verified}</strong>
        </button>
        <button
          type="button"
          className={`sr-stat sr-stat-err ${bucketFilter === 'REJECTED' ? 'is-active' : ''}`}
          onClick={() => toggleBucket('REJECTED')}
        >
          <span>Rejected</span>
          <strong>{counts.rejected}</strong>
        </button>
      </section>

      <section className="sr-panel">
        <div className="sr-toolbar">
          <input
            type="search"
            className="sr-search"
            placeholder="Search by application no., name, category, or ID…"
            aria-label="Search applications"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select
            className="sr-select"
            value={statusFilter}
            onChange={(e) => {
              setBucketFilter('ALL')
              setStatusFilter(e.target.value)
            }}
            aria-label="Filter by exact status"
          >
            <option value="ALL">All statuses</option>
            {statuses.map((st) => (
              <option key={st} value={st}>
                {formatStatus(st)}
              </option>
            ))}
          </select>
          {hasActiveFilters && (
            <button
              type="button"
              className="sr-btn-ghost"
              onClick={clearFilters}
            >
              Reset
            </button>
          )}
        </div>

        <div className="sr-meta-row">
          <span>
            Showing <strong>{filtered.length}</strong> of <strong>{counts.total}</strong> applications
          </span>
        </div>

        {loading && !applications ? (
          <div className="sr-skeleton-list" aria-busy="true">
            <div className="sr-skeleton-row" />
            <div className="sr-skeleton-row" />
            <div className="sr-skeleton-row" />
            <div className="sr-skeleton-row" />
          </div>
        ) : filtered.length === 0 ? (
          <div className="sr-empty">
            <p>
              {applications?.length === 0
                ? 'No applications yet.'
                : 'No applications match your current filter.'}
            </p>
            {hasActiveFilters && (
              <button
                type="button"
                className="sr-btn-secondary"
                onClick={clearFilters}
              >
                Clear filters
              </button>
            )}
          </div>
        ) : (
          <div className="sr-table-wrap">
            <table className="sr-table">
              <thead>
                <tr>
                  <th>Application No.</th>
                  <th>Applicant</th>
                  <th>Category</th>
                  <th>Status</th>
                  <th className="sr-col-action">Action</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((app) => (
                  <tr key={app.applicationId}>
                    <td className="sr-mono">{app.applicationNo}</td>
                    <td className="sr-applicant-cell">{app.applicantName}</td>
                    <td>
                      <span className="sr-category-chip">{app.category}</span>
                    </td>
                    <td>
                      <span className={`sr-pill ${getStatusClass(app.status)}`}>
                        <i className="sr-pill-dot" aria-hidden="true" />
                        {formatStatus(app.status)}
                      </span>
                    </td>
                    <td className="sr-col-action">
                      <button
                        type="button"
                        className="sr-btn-review"
                        onClick={() => setSelected(app)}
                      >
                        Review
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  )
}

export default StaffReview