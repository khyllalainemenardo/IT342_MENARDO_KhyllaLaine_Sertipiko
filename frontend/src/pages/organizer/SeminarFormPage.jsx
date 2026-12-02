import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { org } from '../../api/seminarApi'
import { errorMessage } from '../../api/client'
import { fromLocalInput, toLocalInput } from '../../utils/format'
import FormField from '../../components/FormField'
import Spinner from '../../components/Spinner'

const EMPTY = { title: '', description: '', venue: '', startTime: '', endTime: '', capacity: '' }

function validate(f) {
  const e = {}
  if (!f.title.trim()) e.title = 'Title is required.'
  if (!f.description.trim()) e.description = 'Description is required.'
  if (!f.venue.trim()) e.venue = 'Venue is required.'
  if (!f.startTime) e.startTime = 'Start date and time is required.'
  else if (new Date(f.startTime) <= new Date()) e.startTime = 'Start time must be in the future.'
  if (!f.endTime) e.endTime = 'End date and time is required.'
  else if (f.startTime && new Date(f.endTime) <= new Date(f.startTime)) e.endTime = 'End time must be after the start time.'
  const c = Number(f.capacity)
  if (!Number.isInteger(c) || c < 1 || c > 5000) e.capacity = 'Capacity must be a whole number from 1 to 5000.'
  return e
}

// FR-08, FR-09, FR-12: create or edit a seminar.
export default function SeminarFormPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [form, setForm] = useState(id ? null : EMPTY)
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (id) {
      org.get(id)
        .then((s) => setForm({ ...s, capacity: String(s.capacity), startTime: toLocalInput(s.startTime), endTime: toLocalInput(s.endTime) }))
        .catch((e) => setError(errorMessage(e)))
    }
  }, [id])

  if (!form) return error ? <div className="alert alert-error">{error}</div> : <Spinner />
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  async function submit(e) {
    e.preventDefault()
    const errs = validate(form)
    setErrors(errs)
    if (Object.keys(errs).length) return
    setSaving(true)
    setError('')
    const body = {
      title: form.title.trim(), description: form.description.trim(), venue: form.venue.trim(),
      startTime: fromLocalInput(form.startTime), endTime: fromLocalInput(form.endTime), capacity: Number(form.capacity),
    }
    try {
      const s = id ? await org.update(id, body) : await org.create(body)
      navigate(`/organizer/seminars/${s.id}`)
    } catch (err) {
      if (err.response?.data?.errors) setErrors(err.response.data.errors)
      setError(errorMessage(err))
      setSaving(false)
    }
  }

  return (
    <section>
      <h1 className="page-title">{id ? 'Edit seminar' : 'New seminar'}</h1>
      <form className="card form-card" onSubmit={submit} noValidate>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <FormField label="Title" value={form.title} onChange={set('title')} error={errors.title} maxLength={150} />
        <div className={errors.description ? 'field has-error' : 'field'}>
          <label htmlFor="desc">Description</label>
          <textarea id="desc" className="input" rows={4} maxLength={2000} value={form.description} onChange={set('description')} />
          {errors.description && <p className="field-error">{errors.description}</p>}
        </div>
        <FormField label="Venue" value={form.venue} onChange={set('venue')} error={errors.venue} maxLength={150} />
        <div className="grid-2">
          <FormField label="Starts" type="datetime-local" value={form.startTime} onChange={set('startTime')} error={errors.startTime} />
          <FormField label="Ends" type="datetime-local" value={form.endTime} onChange={set('endTime')} error={errors.endTime} />
        </div>
        <FormField label="Capacity" type="number" min={1} max={5000} value={form.capacity} onChange={set('capacity')} error={errors.capacity} />
        <div className="form-actions">
          <button type="button" className="btn btn-ghost" onClick={() => navigate(-1)}>Back</button>
          <button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : id ? 'Save changes' : 'Submit for approval'}</button>
        </div>
      </form>
    </section>
  )
}
