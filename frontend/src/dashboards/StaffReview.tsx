import { useEffect, useMemo, useState } from 'react'
import { listApplications } from '../api/applications'
import type { Application } from '../api/applications'
import DocumentReview from '../components/DocumentReview'
import '../css/StaffReview.css'

function formatStatus(status: string): string {
  return status.replace(/_/g, ' ').toUpperCase()
}

function getStatusClass(status: string): string {
  const s = status.toUpperCase()
  if (s.includes('VERIF') || s.includes('APPROV') || s.includes('ALLOT')) return 'pill-ok'
  if (s.includes('REJECT')) return 'pill-err'
  return 'pill-pending'
}

function StaffReview() {
  const [applications, setApplications] = useState<Application[] | null>(null)
  const [selected, setSelected] = useState<Application | null>(null)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  async function loadApplications() {
    setLoading(true)
    setError('')
    try {
      const data = await listApplications()
      setApplications(Array.isArray(data) ? data : [])
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'Failed to load applications.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void loadApplications()
  }, [])

  const statuses = useMemo(() => {
    if (!applications) return []
    return Array.from(new Set(applications.map((a) => a.status))).sort()
  }, [applications])

  const filtered = useMemo(() => {
    if (!applications) return []
    const q = search.trim().toLowerCase()
    return applications.filter((app) => {
      const matchesStatus = statusFilter === 'ALL' || app.status === statusFilter
      const matchesQuery =
        !q ||
        app.applicationNo.toLowerCase().includes(q) ||
        app.applicantName.toLowerCase().includes(q) ||
        app.category.toLowerCase().includes(q)
      return matchesStatus && matchesQuery
    })
  }, [applications, search, statusFilter])

  if (selected) {
    return (
      <DocumentReview
        application={selected}
        onBack={() => {
          setSelected(null)
          void loadApplications()
        }}
      />
    )
  }

  return (
    <main className="sr-page">
      <header className="sr-header">
        <div>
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
          {error}
        </div>
      )}

      <section className="sr-panel">
        <div className="sr-toolbar">
          <input
            type="search"
            className="sr-search"
            placeholder="Search by application no., name, or category…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select
            className="sr-select"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            aria-label="Filter by status"
          >
            <option value="ALL">All statuses</option>
            {statuses.map((st) => (
              <option key={st} value={st}>
                {formatStatus(st)}
              </option>
            ))}
          </select>
        </div>

        {loading && !applications ? (
          <p className="sr-empty">Loading applications…</p>
        ) : filtered.length === 0 ? (
          <p className="sr-empty">
            {applications?.length === 0
              ? 'No applications yet.'
              : 'No applications match your current filter.'}
          </p>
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
                    <td>{app.applicantName}</td>
                    <td>{app.category}</td>
                    <td>
                      <span className={`sr-pill ${getStatusClass(app.status)}`}>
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