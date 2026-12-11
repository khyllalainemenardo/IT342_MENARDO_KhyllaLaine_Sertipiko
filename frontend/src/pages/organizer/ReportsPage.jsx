import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { openFile, org } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import Spinner from '../../components/Spinner'

// FR-46 to FR-48: attendance and completion counts for each of the organizer's seminars.
export default function OrganizerReportsPage() {
  const [rows, setRows] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([org.list({ status: 'APPROVED', size: 100 }), org.list({ status: 'COMPLETED', size: 100 })])
      .then(([a, c]) => Promise.all([...a.content, ...c.content]
        .map((s) => org.attendance(s.id).then((r) => ({ s, sum: r.summary })))))
      .then(setRows)
      .catch((e) => { setError(errorMessage(e)); setRows([]) })
  }, [])

  if (!rows) return <Spinner label="Loading reports…" />
  return (
    <section>
      <h1 className="page-title">Attendance Reports</h1>
      <p className="muted page-sub">Approved and completed seminars. Open a seminar for the full attendance list.</p>
      {error && <div className="alert alert-error">{error}</div>}
      {rows.length === 0 ? (
        <div className="card empty-state"><p className="muted">No approved seminars yet.</p></div>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Seminar</th><th>Registered</th><th>Checked in</th><th>Completed</th><th>Incomplete</th><th>Certificates</th><th className="right"></th></tr></thead>
            <tbody>
              {rows.map(({ s, sum }) => (
                <tr key={s.id}>
                  <td data-label="Seminar"><Link to={`/organizer/seminars/${s.id}`} className="strong">{s.title}</Link></td>
                  <td data-label="Registered">{sum.registered}</td>
                  <td data-label="Checked in">{sum.checkedIn}</td>
                  <td data-label="Completed">{sum.completed}</td>
                  <td data-label="Incomplete">{sum.incomplete}</td>
                  <td data-label="Certificates">{sum.certificatesIssued}</td>
                  <td className="right">
                    <button className="btn btn-sm btn-ghost" onClick={() => openFile(`/api/organizer/seminars/${s.id}/attendance/export`, `attendance-${s.id}.csv`)}>CSV</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
