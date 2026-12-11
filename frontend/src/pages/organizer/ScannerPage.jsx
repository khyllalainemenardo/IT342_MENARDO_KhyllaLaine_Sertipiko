import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import QrScanner from 'qr-scanner'
import { org } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { fmt } from '../../utils/format'

// Browsers expose the camera only on HTTPS pages or localhost (ISS-04).
const cameraAllowed = typeof window !== 'undefined' && window.isSecureContext && !!navigator.mediaDevices?.getUserMedia

// FR-18 to FR-23: scan participant QR codes; first scan checks in, second checks out.
export default function ScannerPage() {
  const [params] = useSearchParams()
  const [seminars, setSeminars] = useState([])
  const [seminarId, setSeminarId] = useState(params.get('seminar') || '')
  const [camera, setCamera] = useState(false)
  const [manual, setManual] = useState('')
  const [result, setResult] = useState(null)
  const video = useRef(null)
  const last = useRef({ token: '', at: 0 })
  const busy = useRef(false)

  useEffect(() => {
    org.list({ status: 'APPROVED', size: 100 }).then((p) => setSeminars(p.content.filter((s) => s.status === 'APPROVED' && s.phase === 'ONGOING'))).catch((e) => setResult({ ok: false, text: errorMessage(e, 'Could not load your seminars.') }))
  }, [])

  async function submit(token) {
    const now = Date.now()
    if (!seminarId || !token || busy.current) return
    if (token === last.current.token && now - last.current.at < 4000) return // ignore the same code held in view
    last.current = { token, at: now }
    busy.current = true
    try {
      const r = await org.scan(seminarId, token)
      setResult({ ok: true, text: `${r.action === 'CHECK_IN' ? 'Checked in' : 'Checked out'}: ${r.fullName}`, sub: `${r.department || ''} · ${fmt(r.time)}` })
    } catch (e) {
      setResult({ ok: false, text: errorMessage(e, 'Scan failed.') })
    } finally {
      busy.current = false
    }
  }

  useEffect(() => {
    if (!camera || !video.current) return
    const scanner = new QrScanner(video.current, (r) => submit(r.data), { returnDetailedScanResult: true, highlightScanRegion: true })
    scanner.start().catch(() => { setResult({ ok: false, text: 'Camera unavailable. Allow camera access or use manual entry.' }); setCamera(false) })
    return () => scanner.destroy()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [camera, seminarId])

  return (
    <section>
      <h1 className="page-title">Attendance Scanner</h1>
      <p className="muted page-sub">Scanning works only while the seminar is in progress.</p>
      <div className="toolbar">
        <select className="input" value={seminarId} onChange={(e) => setSeminarId(e.target.value)} aria-label="Seminar">
          <option value="">Choose an ongoing seminar</option>
          {seminars.map((s) => <option key={s.id} value={s.id}>{s.title}</option>)}
        </select>
        <button className="btn btn-primary" disabled={!seminarId || !cameraAllowed} onClick={() => setCamera((c) => !c)}>
          {camera ? 'Stop camera' : 'Start camera'}
        </button>
      </div>
      {!cameraAllowed && (
        <div className="alert alert-warn" role="status">
          The camera is blocked because this page is not opened over HTTPS. Use Manual entry below, or open
          Sertipiko with an https:// address (or on this computer at localhost) to scan with the camera.
        </div>
      )}
      {seminars.length === 0 && <div className="alert alert-warn">None of your approved seminars is in progress right now.</div>}

      {result && (
        <div className={`alert ${result.ok ? 'alert-success' : 'alert-error'}`} role="status">
          <div className="strong">{result.text}</div>{result.sub && <div className="small">{result.sub}</div>}
        </div>
      )}

      {camera && <video ref={video} style={{ width: '100%', maxWidth: 480, borderRadius: 12 }} muted playsInline />}

      <form className="card form-card" style={{ marginTop: 16 }} onSubmit={(e) => { e.preventDefault(); last.current = {}; submit(manual.trim()); setManual('') }}>
        <label className="small" htmlFor="manual">Manual entry (if the camera cannot read a code)</label>
        <div className="toolbar">
          <input id="manual" className="input" value={manual} maxLength={128} onChange={(e) => setManual(e.target.value)} placeholder="QR token" />
          <button className="btn btn-ghost" disabled={!seminarId || !manual.trim()}>Submit</button>
        </div>
      </form>
    </section>
  )
}
