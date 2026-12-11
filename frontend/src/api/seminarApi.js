import api from './client'

const get = async (url, params) => (await api.get(url, { params })).data
const post = async (url, body) => (await api.post(url, body)).data
const put = async (url, body) => (await api.put(url, body)).data

// Organizer
export const org = {
  // Paginated: returns { content, page, size, totalElements, totalPages }.
  list: (params) => get('/api/organizer/seminars', params),
  get: (id) => get(`/api/organizer/seminars/${id}`),
  create: (body) => post('/api/organizer/seminars', body),
  update: (id, body) => put(`/api/organizer/seminars/${id}`, body),
  cancel: (id) => post(`/api/organizer/seminars/${id}/cancel`),
  scan: (id, qrToken) => post(`/api/organizer/seminars/${id}/scan`, { qrToken }),
  attendance: (id) => get(`/api/organizer/seminars/${id}/attendance`),
  template: (id) => get(`/api/organizer/seminars/${id}/template`),
  uploadTemplate: (id, file) => {
    const fd = new FormData()
    fd.append('file', file)
    return post(`/api/organizer/seminars/${id}/template`, fd)
  },
  saveLayout: (id, body) => put(`/api/organizer/seminars/${id}/template/layout`, body),
  release: (id) => post(`/api/organizer/seminars/${id}/certificates/release`),
  retry: (id) => post(`/api/organizer/seminars/${id}/certificates/retry`),
  driveStatus: () => get('/api/organizer/drive/status'),
  driveConnect: () => get('/api/organizer/drive/connect'),
  driveDisconnect: () => api.delete('/api/organizer/drive'),
}

// Participant
export const part = {
  seminars: () => get('/api/participant/seminars'),
  registrations: () => get('/api/participant/registrations'),
  register: (id) => post(`/api/participant/seminars/${id}/register`),
  unregister: (id) => api.delete(`/api/participant/seminars/${id}/register`),
  certificates: () => get('/api/participant/certificates'),
}

// Admin
export const admin = {
  seminars: (status, page = 0) => get('/api/admin/seminars', status ? { status, page } : { page }),
  approve: (id) => post(`/api/admin/seminars/${id}/approve`),
  reject: (id, reason) => post(`/api/admin/seminars/${id}/reject`, { reason }),
  report: (from, to) => get('/api/admin/reports', { from, to }),
  rename: (id, fullName) => api.patch(`/api/admin/users/${id}/name`, { fullName }).then((r) => r.data),
}

// Public
export const pub = {
  config: () => get('/api/public/config'),
  verify: (code, recaptchaToken) => post('/api/public/verify', { code, recaptchaToken }),
}

// Opens a protected file (PDF, image) using the session cookie.
export async function openFile(url, download) {
  const res = await api.get(url, { responseType: 'blob' })
  const href = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = href
  if (download) a.download = download
  else a.target = '_blank'
  a.click()
  setTimeout(() => URL.revokeObjectURL(href), 60000)
}
