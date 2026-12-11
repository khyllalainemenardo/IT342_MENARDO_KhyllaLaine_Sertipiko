import api from './client'

// Paginated: returns { content, page, size, totalElements, totalPages }.
export async function listUsers({ search = '', role = '', page = 0 } = {}) {
  const params = { page }
  if (search) params.search = search
  if (role) params.role = role
  const { data } = await api.get('/api/admin/users', { params })
  return data
}

export async function updateUserRole(id, role) {
  const { data } = await api.patch(`/api/admin/users/${id}/role`, { role })
  return data
}

export async function updateUserStatus(id, enabled) {
  const { data } = await api.patch(`/api/admin/users/${id}/status`, { enabled })
  return data
}
