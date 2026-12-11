import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { openFile, org } from '../../api/seminarApi'
import { Badge, fmt } from '../../utils/format'
import Spinner from '../../components/Spinner'

// One seminar: details, certificate template (FR-28, FR-29), release (FR-30 to FR-37), attendance (FR-46, FR-47).
export default function SeminarDetailPage() {
  const { id } = useParams()
  const [report, setReport] = useState(null)
  const [tpl, setTpl] = useState(null)
  const [img, setImg] = useState(null)
  const [msg, setMsg] = useState({})
  const [busy, setBusy] = useState(false)
  const [delivery, setDelivery] = useState(null)

  const load = useCallback(async () => {
    try {
      setReport(await org.attendance(id))
    } catch (e) {
      setMsg({ error: errorMessage(e) })
    }
    try {
      const t = await org.template(id)
      setTpl(t)
      const res = await api.get(`/api/organizer/seminars/${id}/template/image`, { responseType: 'blob' })
      setImg((old) => { if (old) URL.revokeObjectURL(old); return URL.createObjectURL(res.data) })
    } catch {
      setTpl(null)
    }
  }, [id])
  useEffect(() => { load() }, [load])
  useEffect(() => { org.driveStatus().then(setDelivery).catch(() => setDelivery(null)) }, [])

  async function run(fn, ok) {
    setBusy(true)
    setMsg({})
    try {
      const r = await fn()
      setMsg({ ok: r?.message || ok })
      await load()
    } catch (e) {
      setMsg({ error: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  if (!report) return msg.error ? <div className="alert alert-error">{msg.error}</div> : <Spinner />
  const s = report.seminar
  const sum = report.summary
  const editable = ['PENDING', 'APPROVED', 'REJECTED'].includes(s.status) && s.phase === 'UPCOMING'
  const locked = Boolean(s.certificatesReleasedAt)

  function place(e) {
    if (locked) return
    const r = e.currentTarget.getBoundingClientRect()
    const k = tpl.imageWidth / r.width
    setTpl({ ...tpl, nameX: Math.round((e.clientX - r.left) * k), nameY: Math.round((e.clientY - r.top) * k) })
  }

  return (
    <section>
      <Link to="/organizer/seminars" className="small">← My Seminars</Link>
      <h1 className="page-title">{s.title}</h1>
      <p className="muted page-sub">{fmt(s.startTime)} – {fmt(s.endTime)} · {s.venue} · <Badge value={s.status} /></p>
      {s.rejectionReason && <div className="alert alert-warn">Rejected: {s.rejectionReason}. Edit the seminar to resubmit it.</div>}
      {msg.error && <div className="alert alert-error" role="alert">{msg.error}</div>}
      {msg.ok && <div className="alert alert-success" role="status">{msg.ok}</div>}

      <div className="actions" style={{ marginBottom: 16 }}>
        {editable && <Link className="btn btn-sm btn-ghost" to={`/organizer/seminars/${id}/edit`}>Edit</Link>}
        {editable && (
          <button className="btn btn-sm btn-danger" disabled={busy}
            onClick={() => window.confirm('Cancel this seminar? Registered participants will be notified.') && run(() => org.cancel(id), 'Seminar cancelled.')}>
            Cancel seminar
          </button>
        )}
        {s.status === 'APPROVED' && s.phase === 'ONGOING' && <Link className="btn btn-sm btn-primary" to={`/organizer/scanner?seminar=${id}`}>Open scanner</Link>}
      </div>

      <div className="stat-grid">
        {[['Registered', sum.registered], ['Checked in', sum.checkedIn], ['Completed', sum.completed],
          ['Certificates', sum.certificatesIssued], ['Emails sent', sum.emailsSent], ['Emails failed', sum.emailsFailed]]
          .map(([label, value]) => (
            <div key={label} className="card stat"><div className="stat-value">{value}</div><div className="stat-label">{label}</div></div>
          ))}
      </div>

      <div className="card" style={{ margin: '16px 0' }}>
        <h2 className="card-title">Certificate template</h2>
        {!locked && (
          <p className="small">
            <input type="file" accept="image/png,image/jpeg" disabled={busy}
              onChange={(e) => e.target.files[0] && run(() => org.uploadTemplate(id, e.target.files[0]), 'Template uploaded.')} />
            <span className="muted"> PNG or JPG, up to 5 MB, at least 600 × 400 px.</span>
          </p>
        )}
        {tpl && img && (
          <>
            <p className="muted small">{locked ? 'Locked after release.' : 'Click the image where the participant name should be centered.'}</p>
            <div style={{ position: 'relative', maxWidth: 720, containerType: 'inline-size', cursor: locked ? 'default' : 'crosshair' }} onClick={place}>
              <img src={img} alt="Certificate template" style={{ width: '100%', display: 'block' }} />
              <span style={{
                position: 'absolute', left: `${(tpl.nameX / tpl.imageWidth) * 100}%`, top: `${(tpl.nameY / tpl.imageHeight) * 100}%`,
                transform: 'translate(-50%, -50%)', color: tpl.textColor, fontFamily: 'Times New Roman, serif', fontWeight: 700,
                fontSize: `${(tpl.fontSize / tpl.imageWidth) * 100}cqw`, whiteSpace: 'nowrap', pointerEvents: 'none',
              }}>Juan Dela Cruz</span>
            </div>
            {!locked && (
              <div className="toolbar" style={{ marginTop: 12 }}>
                <label className="small">Font size <input className="input" type="number" min={8} max={1000} value={tpl.fontSize}
                  onChange={(e) => setTpl({ ...tpl, fontSize: Number(e.target.value) })} style={{ width: 90 }} /></label>
                <label className="small">Color <input type="color" value={tpl.textColor}
                  onChange={(e) => setTpl({ ...tpl, textColor: e.target.value })} /></label>
                <label className="small"><input type="checkbox" checked={tpl.showDetails}
                  onChange={(e) => setTpl({ ...tpl, showDetails: e.target.checked })} /> Print seminar title and date</label>
                <button className="btn btn-sm btn-primary" disabled={busy}
                  onClick={() => run(() => org.saveLayout(id, tpl), 'Layout saved.')}>Save layout</button>
              </div>
            )}
            <button className="btn btn-sm btn-ghost" style={{ marginTop: 8 }}
              onClick={() => openFile(`/api/organizer/seminars/${id}/template/preview`).catch((e) => setMsg({ error: errorMessage(e) }))}>
              Preview PDF
            </button>
          </>
        )}
      </div>

      <div className="card" style={{ marginBottom: 16 }}>
        <h2 className="card-title">Release certificates</h2>
        <p className="muted small">Available after the seminar ends. Only participants who checked in and checked out during the seminar receive one.</p>
        {delivery && !delivery.emailConfigured && (
          <div className="alert alert-warn small">
            Email sending is not set up on the server, so certificates will not be emailed yet. Participants can still
            download them from My Certificates. Once email is configured, click Retry failed deliveries.
          </div>
        )}
        {delivery && (!delivery.available || !delivery.connected) && (
          <div className="alert alert-warn small">
            {delivery.available
              ? <>Google Drive is not connected, so certificates will not be saved to Drive. <Link to="/organizer/seminars">Connect Google Drive</Link> and they will be uploaded automatically.</>
              : 'Saving to Google Drive is not set up on the server. Certificates are still issued and can be downloaded.'}
          </div>
        )}
        <div className="actions">
          <button className="btn btn-sm btn-primary" disabled={busy || s.phase !== 'ENDED' || !tpl}
            onClick={() => window.confirm(locked
              ? 'Issue certificates to participants who became eligible since the last release?'
              : 'Release certificates now? The template and layout are locked after release, and certificates cannot be changed.')
              && run(() => org.release(id))}>{locked ? 'Issue to remaining eligible' : 'Release certificates'}</button>
          {locked && <button className="btn btn-sm btn-ghost" disabled={busy} onClick={() => run(() => org.retry(id))}>Retry failed deliveries</button>}
          {locked && <button className="btn btn-sm btn-ghost" onClick={load}>Refresh status</button>}
        </div>
      </div>

      <div className="toolbar" style={{ justifyContent: 'space-between' }}>
        <h2 className="card-title">Attendance</h2>
        <button className="btn btn-sm btn-ghost" onClick={() => openFile(`/api/organizer/seminars/${id}/attendance/export`, `attendance-${id}.csv`)}>Export CSV</button>
      </div>
      {report.rows.length === 0 ? (
        <div className="card empty-state"><p className="muted">No registrations yet.</p></div>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Participant</th><th>Check-in</th><th>Check-out</th><th>Status</th><th>Certificate</th></tr></thead>
            <tbody>
              {report.rows.map((r) => (
                <tr key={r.registrationId}>
                  <td data-label="Participant"><div className="strong">{r.fullName}</div><div className="muted small">{r.email}</div></td>
                  <td data-label="Check-in">{fmt(r.checkInAt)}</td>
                  <td data-label="Check-out">{fmt(r.checkOutAt)}</td>
                  <td data-label="Status"><Badge value={r.completionStatus} /></td>
                  <td data-label="Certificate">
                    {r.certificateId ? (
                      <div className="small">
                        <code>{r.verificationCode}</code><br />
                        Email: <Badge value={r.emailStatus} /> Drive: <Badge value={r.driveStatus} />
                        {(r.emailError || r.driveError) && <div className="field-error">{r.emailError || r.driveError}</div>}
                      </div>
                    ) : <span className="muted small">—</span>}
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
