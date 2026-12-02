import { useEffect, useRef, useState } from 'react'
import { pub } from '../api/seminarApi'

let configPromise
const loadConfig = () => (configPromise ??= pub.config().catch(() => ({})))

// Google reCAPTCHA v2 checkbox. Renders nothing when the server has it disabled.
// `onToken` receives the token (or '' when it expires); `resetKey` change re-renders the widget.
export default function Recaptcha({ onToken, resetKey }) {
  const box = useRef(null)
  const widget = useRef(null)
  const [siteKey, setSiteKey] = useState(null)

  useEffect(() => {
    loadConfig().then((c) => setSiteKey(c.recaptchaSiteKey || null))
  }, [])

  useEffect(() => {
    if (!siteKey) return
    const render = () => {
      if (!box.current || widget.current !== null) return
      widget.current = window.grecaptcha.render(box.current, {
        sitekey: siteKey,
        callback: onToken,
        'expired-callback': () => onToken(''),
      })
    }
    if (window.grecaptcha?.render) render()
    else {
      window.__recaptchaReady = render
      if (!document.getElementById('recaptcha-js')) {
        const s = document.createElement('script')
        s.id = 'recaptcha-js'
        s.src = 'https://www.google.com/recaptcha/api.js?onload=__recaptchaReady&render=explicit'
        s.async = true
        document.head.appendChild(s)
      }
    }
  }, [siteKey, onToken])

  useEffect(() => {
    if (widget.current !== null && resetKey) {
      window.grecaptcha.reset(widget.current)
      onToken('')
    }
  }, [resetKey, onToken])

  return siteKey ? <div ref={box} style={{ margin: '8px 0' }} /> : null
}
