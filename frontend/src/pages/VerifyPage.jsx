import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { pub } from '../api/seminarApi'
import { errorMessage } from '../api/client'
import { fmtDate } from '../utils/format'
import Logo from '../components/Logo'
import Recaptcha from '../components/Recaptcha'

// FR-41 to FR-45: anyone can confirm a certificate is genuine using its code. No sign-in needed.
export default function VerifyPage() {
  const { code: initial } = useParams()
  const [code, setCode] = useState(initial || '')
  const [token, setToken] = useState('')
  const [reset, setReset] = useState(0)
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const onToken = useCallback((t) => setToken(t), [])

  async function submit(e) {
    e.preventDefault()
    if (!code.trim()) return setError('Enter a certificate code.')
    setBusy(true)
    setError('')
    setResult(null)
    try {
      setResult(await pub.verify(code.trim(), token))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
      setReset((n) => n + 1)
    }
  }

  return (
    <div className="auth-page">
      <form className="auth-card card" onSubmit={submit} noValidate>
        <Logo size={36} />
        <div>
          <h1 className="auth-title">Verify a certificate</h1>
          <p className="muted">Enter the code printed at the bottom of a Sertipiko certificate.</p>
        </div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        {result && (result.valid ? (
          <div className="alert alert-success" role="status">
            <div className="strong">Valid certificate</div>
            <div>{result.holderName}</div>
            <div className="small">attended "{result.seminarTitle}" on {fmtDate(result.seminarDate)}</div>
            <div className="small">Issued by {result.issuingDepartment || 'CIT-U'} on {fmtDate(result.issuedAt)}</div>
            <div className="small">Code {result.verificationCode}</div>
          </div>
        ) : (
          <div className="alert alert-error" role="status">No certificate matches this code. Check it and try again.</div>
        ))}
        <div className="field">
          <label htmlFor="code">Certificate code</label>
          <input id="code" className="input" value={code} maxLength={40} placeholder="XXXX-XXXX-XXXX-XXXX"
            onChange={(e) => setCode(e.target.value)} autoComplete="off" />
        </div>
        <Recaptcha onToken={onToken} resetKey={reset} />
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Checking…' : 'Verify'}</button>
        <p className="center small"><Link to="/login">Sign in to Sertipiko</Link></p>
      </form>
    </div>
  )
}
