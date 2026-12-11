import { useCallback, useEffect, useState } from 'react'
import { admin } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { Badge, fmt } from '../../utils/format'
import Spinner from '../../components/Spinner'
import Pager from '../../components/Pager'

// FR-10, FR-11: approve or reject seminars before registration opens.
export default function ApprovalsPage() {
  const [status, setStatus] = useState('PENDING')
  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  const list = data?.content
  const [msg, setMsg] = useState({})
  const [busy, setBusy] = useState(null)

  const load = useCallback(() => {
    setData(null)
    admin.seminars(status, page).then(setData)
      .catch((e) => { setMsg({ error: errorMessage(e) }); setData({ content: [], page: 0, totalPages: 0 }) })
  }, [status, page])
  useEffect(() => { load() }, [load])

  async function decide(s, approve) {
    let reason
    if (!approve) {
      reason = window.prompt(`Reason for rejecting "${s.title}":`)
      if (!reason?.trim()) return
    }
    setBusy(s.id)
    setMsg({})
    try {
      await (approve ? admin.approve(s.id) : admin.reject(s.id, reason.trim()))
      setMsg({ ok: `"${s.title}" was ${approve ? 'approved' : 'rejected'}.` })
      load()
    } catch (e) {
      setMsg({ error: errorMessage(e) })
    } finally {
      setBusy(null)
    }
  }

  return (
    <section>
      <h1 className="page-title">Seminar Approvals</h1>
      <div className="toolbar">
        <select className="input" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }} aria-label="Status">
          {['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED', ''].map((v) => <option key={v} value={v}>{v ? v.toLowerCase() : 'all'}</option>)}
        </select>
      </div>
      {msg.error && <div className="alert alert-error" role="alert">{msg.error}</div>}
      {msg.ok && <div className="alert alert-success" role="status">{msg.ok}</div>}
      {!list ? <Spinner /> : list.length === 0 ? (
        <div className="card empty-state"><p className="muted">Nothing here.</p></div>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Seminar</th><th>Organizer</th><th>Schedule</th><th>Capacity</th><th>Status</th><th className="right"></th></tr></thead>
            <tbody>
              {list.map((s) => (
                <tr key={s.id}>
                  <td data-label="Seminar"><div className="strong">{s.title}</div><div className="muted small">{s.venue}</div>
                    <div className="small">{s.description}</div></td>
                  <td data-label="Organizer">{s.organizerName}<div className="muted small">{s.organizerDepartment}</div></td>
                  <td data-label="Schedule">{fmt(s.startTime)}<div className="muted small">to {fmt(s.endTime)}</div></td>
                  <td data-label="Capacity">{s.capacity}</td>
                  <td data-label="Status"><Badge value={s.status} />{s.rejectionReason && <div className="muted small">{s.rejectionReason}</div>}</td>
                  <td className="right">
                    {s.status === 'PENDING' && (
                      <div className="actions">
                        <button className="btn btn-sm btn-primary" disabled={busy === s.id} onClick={() => decide(s, true)}>Approve</button>
                        <button className="btn btn-sm btn-danger" disabled={busy === s.id} onClick={() => decide(s, false)}>Reject</button>
                      </div>
                    )}
                  </td>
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
