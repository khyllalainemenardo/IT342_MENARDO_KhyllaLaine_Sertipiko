const dt = new Intl.DateTimeFormat('en-PH', { dateStyle: 'medium', timeStyle: 'short' })
const d = new Intl.DateTimeFormat('en-PH', { dateStyle: 'long' })

export const fmt = (v) => (v ? dt.format(new Date(v)) : '—')
export const fmtDate = (v) => (v ? d.format(new Date(v)) : '—')

// <input type="datetime-local"> value <-> ISO instant
export function toLocalInput(iso) {
  if (!iso) return ''
  const t = new Date(iso)
  return new Date(t.getTime() - t.getTimezoneOffset() * 60000).toISOString().slice(0, 16)
}
export const fromLocalInput = (v) => (v ? new Date(v).toISOString() : null)

export const STATUS_CLASS = {
  APPROVED: 'status-on', COMPLETED: 'status-on', REGISTERED: 'status-on', SENT: 'status-on', UPLOADED: 'status-on',
  PENDING: '', ONGOING: '', UPCOMING: '',
}
export const Badge = ({ value }) =>
  value ? <span className={`status ${STATUS_CLASS[value] ?? 'status-off'}`}>{value.replace('_', ' ').toLowerCase()}</span> : null
