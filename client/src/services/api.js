const TOKEN_KEY = 'bmsathi_token'
const CLIENT_KEY = 'bmsathi_client_key'
const API_BASE = (import.meta.env.VITE_API_URL || '').trim().replace(/\/+$/, '')

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

export function getClientKey() {
  let key = localStorage.getItem(CLIENT_KEY)
  if (!key) {
    key = `guest-${Math.random().toString(36).slice(2)}-${Date.now()}`
    localStorage.setItem(CLIENT_KEY, key)
  }
  return key
}

export async function apiFetch(path, options = {}) {
  const token = getToken()
  const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData
  const headers = {
    ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
    'X-Client-Key': getClientKey(),
    ...(options.headers || {}),
  }
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }

  const url = /^https?:\/\//i.test(path) ? path : `${API_BASE}${path}`
  const res = await fetch(url, {
    ...options,
    headers,
  })

  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(data.message || `Request failed (${res.status})`)
  }
  return data
}
