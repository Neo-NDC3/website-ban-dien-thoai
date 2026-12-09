import { useCallback, useEffect, useState } from 'react'
import apiClient, { sessionStorageKey } from '../api/client'
import { mergeGuestCartIntoAccount } from '../cart/cartStorage'
import { AuthContext } from './AuthContext'

function readSession() {
  const savedSession = localStorage.getItem(sessionStorageKey)
  if (!savedSession) return null

  try {
    const session = JSON.parse(savedSession)
    if (!session || typeof session.accessToken !== 'string' || !session.user) {
      localStorage.removeItem(sessionStorageKey)
      return null
    }

    apiClient.defaults.headers.common.Authorization = `Bearer ${session.accessToken}`
    return session
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error
    localStorage.removeItem(sessionStorageKey)
    return null
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(readSession)

  useEffect(() => {
    function syncSession(event) {
      if (event.key !== sessionStorageKey && event.key !== null) return

      if (!event.newValue) {
        delete apiClient.defaults.headers.common.Authorization
        setSession(null)
        return
      }

      try {
        const nextSession = JSON.parse(event.newValue)
        if (!nextSession || typeof nextSession.accessToken !== 'string' || !nextSession.user) {
          delete apiClient.defaults.headers.common.Authorization
          setSession(null)
          return
        }

        apiClient.defaults.headers.common.Authorization = `Bearer ${nextSession.accessToken}`
        setSession(nextSession)
      } catch (error) {
        if (!(error instanceof SyntaxError)) throw error
        delete apiClient.defaults.headers.common.Authorization
        setSession(null)
      }
    }

    function handleExpiredSession() {
      delete apiClient.defaults.headers.common.Authorization
      setSession(null)
    }

    window.addEventListener('storage', syncSession)
    window.addEventListener('phonestore:session-expired', handleExpiredSession)
    return () => {
      window.removeEventListener('storage', syncSession)
      window.removeEventListener('phonestore:session-expired', handleExpiredSession)
    }
  }, [])

  function saveSession(nextSession) {
    mergeGuestCartIntoAccount(nextSession.user.id)
    localStorage.setItem(sessionStorageKey, JSON.stringify(nextSession))
    apiClient.defaults.headers.common.Authorization = `Bearer ${nextSession.accessToken}`
    setSession(nextSession)
  }

  async function login(credentials) {
    const { data } = await apiClient.post('/auth/login', credentials, {
      headers: { Authorization: null },
    })
    saveSession(data)
    return data
  }

  async function register(details) {
    const { data } = await apiClient.post('/auth/register', details, {
      headers: { Authorization: null },
    })
    saveSession(data)
    return data
  }

  const updateUser = useCallback((user) => {
    setSession((current) => {
      if (!current) return current
      const updated = { ...current, user }
      localStorage.setItem(sessionStorageKey, JSON.stringify(updated))
      return updated
    })
  }, [])

  function logout() {
    localStorage.removeItem(sessionStorageKey)
    delete apiClient.defaults.headers.common.Authorization
    setSession(null)
  }

  return (
    <AuthContext.Provider value={{ user: session?.user ?? null, login, register, updateUser, logout }}>
      {children}
    </AuthContext.Provider>
  )
}
