import { useEffect, useState } from 'react'
import { admin } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import Spinner from '../../components/Spinner'

const iso = (d) => d.toISOString().slice(0, 10)

// FR-49: system-wide totals per department for a date range.
export default function SystemReportsPage() {
  const today = new Date()
  const [from, setFrom] = useState(iso(new Date(today.getFullYear(), 0, 1)))
  const [to, setTo] = useState(iso(today))
  const [report, setReport] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!from || !to) return
    setError('')
    admin.report(from, to).then(setReport).catch((e) => setError(errorMessage(e)))
  }, [from, to])

  const row = (r, strong) => (
    <tr key={r.department} className={strong ? 'strong' : undefined}>
      <td data-label="Department">{r.department}</td>
      <td data-label="Seminars">{r.seminars}</td>
      <td data-label="Participants">{r.participants}</td>
      <td data-label="Completed">{r.completed}</td>
      <td data-label="Certificates">{r.certificates}</td>
    </tr>
  )

  return (
    <section>
      <h1 className="page-title">System Reports</h1>
      <p className="muted page-sub">Approved and completed seminars by start date, grouped by the organizer department.</p>
      <div className="toolbar">
        <label className="small">From <input className="input" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label className="small">To <input className="input" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
      </div>
      {error && <div className="alert alert-error">{error}</div>}
      {!report ? <Spinner /> : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Department</th><th>Seminars</th><th>Participants</th><th>Completed</th><th>Certificates</th></tr></thead>
            <tbody>
              {report.rows.map((r) => row(r))}
              {row(report.totals, true)}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
