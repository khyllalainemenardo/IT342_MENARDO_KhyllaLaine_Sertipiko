import { useEffect, useState } from 'react'
import { openFile, part } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { fmtDate } from '../../utils/format'
import Spinner from '../../components/Spinner'

// FR-38 to FR-40: view and download earned certificates and copy their verification link.
export default function CertificatesPage() {
  const [certs, setCerts] = useState(null)
  const [msg, setMsg] = useState({})

  useEffect(() => {
    part.certificates().then(setCerts).catch((e) => { setMsg({ error: errorMessage(e) }); setCerts([]) })
  }, [])

  async function download(c) {
    setMsg({})
    try {
      await openFile(`/api/participant/certificates/${c.id}/pdf`, `Certificate - ${c.seminarTitle}.pdf`)
    } catch (e) {
      setMsg({ error: errorMessage(e, 'Could not download the certificate.') })
    }
  }

  async function copy(c) {
    await navigator.clipboard?.writeText(c.verifyUrl)
    setMsg({ ok: 'Verification link copied.' })
  }

  if (!certs) return <Spinner label="Loading certificates…" />
  return (
    <section>
      <h1 className="page-title">My Certificates</h1>
      <p className="muted page-sub">Certificates are issued after you check in and check out of a seminar and the organizer releases them.</p>
      {msg.error && <div className="alert alert-error" role="alert">{msg.error}</div>}
      {msg.ok && <div className="alert alert-success" role="status">{msg.ok}</div>}
      {certs.length === 0 ? (
        <div className="card empty-state"><p className="muted">No certificates yet.</p></div>
      ) : (
        <div className="tool-grid">
          {certs.map((c) => (
            <div key={c.id} className="card">
              <h3>{c.seminarTitle}</h3>
              <p className="muted small">{c.issuingDepartment} · {fmtDate(c.seminarDate)}</p>
              <p className="small">Code: <code>{c.verificationCode}</code></p>
              <div className="actions">
                <button className="btn btn-sm btn-primary" onClick={() => download(c)}>Download PDF</button>
                <button className="btn btn-sm btn-ghost" onClick={() => copy(c)}>Copy verify link</button>
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
