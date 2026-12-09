import axios from 'axios'

export const sessionStorageKey = 'phonestore.session'

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 75000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
})

apiClient.interceptors.request.use((config) => {
  if (config.data instanceof FormData) {
    delete config.headers['Content-Type']
  }

  if (config.headers.Authorization === null) return config

  const savedSession = localStorage.getItem(sessionStorageKey)
  let accessToken = ''
  if (savedSession) {
    try {
      const session = JSON.parse(savedSession)
      accessToken = typeof session?.accessToken === 'string' ? session.accessToken : ''
    } catch (error) {
      if (!(error instanceof SyntaxError)) throw error
      localStorage.removeItem(sessionStorageKey)
    }
  }

  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  } else {
    delete config.headers.Authorization
  }

  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status
    const config = error?.config
    if (status === 401 && config && !config._retriedWithoutAuth) {
      const hadSession = Boolean(localStorage.getItem(sessionStorageKey))
      if (hadSession || apiClient.defaults.headers.common.Authorization) {
        localStorage.removeItem(sessionStorageKey)
        delete apiClient.defaults.headers.common.Authorization
        window.dispatchEvent(new Event('phonestore:session-expired'))

        const url = String(config.url || '')
        const isProtectedPath = /^\/?(notifications|support|orders|customer|admin|staff|profile)(\/|$)/.test(url)
        if ((config.method || 'get').toLowerCase() === 'get' && !isProtectedPath) {
          return apiClient.request({
            ...config,
            _retriedWithoutAuth: true,
            headers: {
              ...config.headers,
              Authorization: null,
            },
          })
        }
      }
    }
    return Promise.reject(error)
  },
)

export default apiClient
