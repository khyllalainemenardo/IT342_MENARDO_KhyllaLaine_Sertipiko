import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { org } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { Badge, fmt } from '../../utils/format'
import Spinner from '../../components/Spinner'
import Pager from '../../components/Pager'

// FR-08 to FR-12: the organizer's seminars and their approval status, plus the Google Drive connection.
export default function OrganizerSeminarsPage() {
  const [params] = useSearchParams()
  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  const [drive, setDrive] = useState(null)
  const [error, setError] = useState('')
  const driveResult = params.get('drive')

  useEffect(() => {
    // Drive is optional: if its status cannot be loaded, the Drive card is simply hidden.
    org.driveStatus().then(setDrive).catch(() => setDrive(null))
  }, [])
  useEffect(() => {
    org.list({ page }).then(setData).catch((e) => { setError(errorMessage(e)); setData({ content: [], page: 0, totalPages: 0 }) })
  }, [page])
  const list = data?.content

  async function connect() {
    try {
      window.location.href = (await org.driveConnect()).url
    } catch (e) {
      setError(errorMessage(e))
    }
  }
  async function disconnect() {
    if (!window.confirm('Disconnect Google Drive? Certificates already saved stay in your Drive.')) return
    setError('')
    try {
      await org.driveDisconnect()
      setDrive((d) => ({ ...d, connected: false }))
    } catch (e) {
      setError(errorMessage(e, 'Google Drive could not be disconnected.'))
    }
  }

  if (!list) return <Spinner label="Loading seminars…" />
  return (
    <section>
      <div className="toolbar" style={{ justifyContent: 'space-between' }}>
        <div>
          <h1 className="page-title">My Seminars</h1>
          <p className="muted page-sub">New seminars need administrator approval before participants can register.</p>
        </div>
        <Link className="btn btn-primary" to="/organizer/seminars/new">+ New seminar</Link>
      </div>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {driveResult === 'connected' && <div className="alert alert-success">Google Drive connected.</div>}
      {driveResult === 'error' && <div className="alert alert-error">Google Drive could not be connected. Please try again.</div>}

      {drive?.available && (
        <div className="card" style={{ marginBottom: 16 }}>
          <strong>Google Drive:</strong>{' '}
          {drive.connected ? (
            <>connected. Released certificates are saved to one folder per seminar.{' '}
              <button className="btn btn-sm btn-ghost" onClick={disconnect}>Disconnect</button></>
          ) : (
            <>not connected. Certificates will still be emailed.{' '}
              <button className="btn btn-sm btn-primary" onClick={connect}>Connect Google Drive</button></>
          )}
        </div>
      )}

      {list.length === 0 ? (
        <div className="card empty-state"><p className="muted">No seminars yet. Create your first one.</p></div>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Seminar</th><th>Schedule</th><th>Registered</th><th>Status</th><th className="right"></th></tr></thead>
            <tbody>
              {list.map((s) => (
                <tr key={s.id}>
                  <td data-label="Seminar"><div className="strong">{s.title}</div><div className="muted small">{s.venue}</div>
                    {s.rejectionReason && <div className="small field-error">Rejected: {s.rejectionReason}</div>}</td>
                  <td data-label="Schedule">{fmt(s.startTime)}</td>
                  <td data-label="Registered">{s.registeredCount} / {s.capacity}</td>
                  <td data-label="Status"><Badge value={s.status} /> <span className="muted small">{s.phase.toLowerCase()}</span></td>
                  <td className="right"><Link className="btn btn-sm btn-ghost" to={`/organizer/seminars/${s.id}`}>Manage</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Pager data={data} onPage={setPage} />
    </section>
  )
}
