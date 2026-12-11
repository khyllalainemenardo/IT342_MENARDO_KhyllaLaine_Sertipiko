import { useCallback, useEffect, useState } from 'react'
import { part } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { Badge, fmt } from '../../utils/format'
import Spinner from '../../components/Spinner'

// FR-13 to FR-16: browse approved seminars, register, cancel, and see attendance status.
export default function SeminarsPage() {
  const [seminars, setSeminars] = useState(null)
  const [mine, setMine] = useState([])
  const [msg, setMsg] = useState({})
  const [busy, setBusy] = useState(null)

  const load = useCallback(async () => {
    try {
      const [s, r] = await Promise.all([part.seminars(), part.registrations()])
      setSeminars(s)
      setMine(r)
    } catch (e) {
      setMsg({ error: errorMessage(e) })
      setSeminars([])
    }
  }, [])
  useEffect(() => { load() }, [load])

  async function act(id, fn, ok) {
    setBusy(id)
    setMsg({})
    try {
      await fn()
      setMsg({ ok })
      await load()
    } catch (e) {
      setMsg({ error: errorMessage(e) })
    } finally {
      setBusy(null)
    }
  }

  if (!seminars) return <Spinner label="Loading seminars…" />
  return (
    <section>
      <h1 className="page-title">Seminars</h1>
      <p className="muted page-sub">Register for upcoming seminars. Show your QR code at check-in and check-out.</p>
      {msg.error && <div className="alert alert-error" role="alert">{msg.error}</div>}
      {msg.ok && <div className="alert alert-success" role="status">{msg.ok}</div>}

      <h2 className="card-title">Upcoming</h2>
      {seminars.length === 0 ? (
        <div className="card empty-state"><p className="muted">No upcoming seminars right now.</p></div>
      ) : (
        <div className="tool-grid">
          {seminars.map((s) => {
            const registered = s.myRegistrationStatus === 'REGISTERED'
            return (
              <div key={s.id} className="card">
                <h3>{s.title}</h3>
                <p className="muted small">{s.organizerDepartment} · {s.organizerName}</p>
                <p>{s.description}</p>
                <p className="small"><strong>When:</strong> {fmt(s.startTime)} – {fmt(s.endTime)}<br />
                  <strong>Where:</strong> {s.venue}<br />
                  <strong>Seats left:</strong> {s.seatsLeft} of {s.capacity}</p>
                {registered ? (
                  <button className="btn btn-sm btn-ghost" disabled={busy === s.id}
                    onClick={() => window.confirm(`Cancel your registration for "${s.title}"?`) && act(s.id, () => part.unregister(s.id), 'Registration cancelled.')}>Cancel registration</button>
                ) : (
                  <button className="btn btn-sm btn-primary" disabled={busy === s.id || s.seatsLeft === 0}
                    onClick={() => act(s.id, () => part.register(s.id), `Registered for ${s.title}. A confirmation email is on its way.`)}>
                    {s.seatsLeft === 0 ? 'Full' : 'Register'}
                  </button>
                )}
              </div>
            )
          })}
        </div>
      )}

      <h2 className="card-title" style={{ marginTop: 24 }}>My registrations</h2>
      {mine.length === 0 ? (
        <div className="card empty-state"><p className="muted">You have not registered for any seminar yet.</p></div>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Seminar</th><th>Schedule</th><th>Registration</th><th>Check-in</th><th>Check-out</th><th>Attendance</th></tr></thead>
            <tbody>
              {mine.map((r) => (
                <tr key={r.registrationId}>
                  <td data-label="Seminar"><div className="strong">{r.seminarTitle}</div><div className="muted small">{r.venue}</div></td>
                  <td data-label="Schedule">{fmt(r.startTime)}</td>
                  <td data-label="Registration"><Badge value={r.seminarStatus === 'CANCELLED' ? 'CANCELLED' : r.status} /></td>
                  <td data-label="Check-in">{fmt(r.checkInAt)}</td>
                  <td data-label="Check-out">{fmt(r.checkOutAt)}</td>
                  <td data-label="Attendance"><Badge value={r.completionStatus} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
