import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { apiFetch, getToken, setToken } from '../services/api.js'
import { clearDataCache } from '../services/data.js'

const AuthContext = createContext(null)
const USER_KEY = 'bmsathi_user'

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      if (!getToken()) {
        localStorage.removeItem(USER_KEY)
        return null
      }
      const saved = localStorage.getItem(USER_KEY)
      return saved ? JSON.parse(saved) : null
    } catch {
      return null
    }
  })
  const [loading, setLoading] = useState(() => Boolean(getToken()))

  const saveSession = useCallback((token, userObj) => {
    setToken(token)
    if (userObj) {
      localStorage.setItem(USER_KEY, JSON.stringify(userObj))
      setUser(userObj)
    } else {
      localStorage.removeItem(USER_KEY)
      setUser(null)
    }
  }, [])

  const logout = useCallback(() => {
    clearDataCache()
    saveSession('', null)
  }, [saveSession])

  const refreshMe = useCallback(async () => {
    const token = getToken()
    if (!token) {
      setLoading(false)
      return null
    }
    try {
      const res = await apiFetch('/api/auth/me')
      saveSession(token, res.user)
      return res.user
    } catch {
      logout()
      return null
    } finally {
      setLoading(false)
    }
  }, [logout, saveSession])

  useEffect(() => {
    const token = getToken()
    if (!token) return
    let active = true
    apiFetch('/api/auth/me')
      .then((res) => {
        if (active) saveSession(token, res.user)
      })
      .catch(() => {
        if (active) logout()
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [logout, saveSession])

  const login = async ({ email, password }) => {
    const res = await apiFetch('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    })
    saveSession(res.token, res.user)
    return res.user
  }

  const register = async ({ name, email, password, adminCode, department, semester }) => {
    const res = await apiFetch('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ name, email, password, adminCode, department, semester }),
    })
    saveSession(res.token, res.user)
    return res.user
  }

  const updateProfile = async (updates) => {
    const res = await apiFetch('/api/auth/me', {
      method: 'PATCH',
      body: JSON.stringify(updates),
    })
    saveSession(getToken(), res.user)
    return res.user
  }

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        isAuthenticated: Boolean(user),
        isAdmin: user?.role === 'admin',
        login,
        register,
        logout,
        refreshMe,
        updateProfile,
      }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
