import axios from 'axios'

const TOKEN_KEY = 'rs_access_token'
const REFRESH_KEY = 'rs_refresh_token'
const GUEST_KEY = 'rs_guest_token'

/** 生成 UUID v4（优先使用 crypto.randomUUID） */
export function generateUuid() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0
    const v = c === 'x' ? r : (r & 0x3) | 0x8
    return v.toString(16)
  })
}

export function getOrCreateGuestToken() {
  let token = localStorage.getItem(GUEST_KEY)
  if (!token) {
    token = generateUuid()
    localStorage.setItem(GUEST_KEY, token)
  }
  return token
}

export function rotateGuestToken() {
  const token = generateUuid()
  localStorage.setItem(GUEST_KEY, token)
  return token
}

export function getAccessToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getRefreshToken() {
  return localStorage.getItem(REFRESH_KEY) || ''
}

export function setTokens(accessToken, refreshToken) {
  if (accessToken) localStorage.setItem(TOKEN_KEY, accessToken)
  if (refreshToken) localStorage.setItem(REFRESH_KEY, refreshToken)
}

export function clearTokens() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_KEY)
}

/** 需要自动注入 X-Request-Id 的写接口路径特征 */
const IDEMPOTENT_PATTERNS = [
  /\/auth\/register$/,
  /\/auth\/sms\/login$/,
  /\/auth\/password\/reset$/,
  /\/users\/me\/phone$/,
  /\/guest\/merge$/,
  /\/play\/scripts\/[^/]+\/start$/,
  /\/play\/scripts\/[^/]+\/nodes\/[^/]+\/advance$/,
  /\/play\/scripts\/[^/]+\/nodes\/[^/]+\/answer$/,
  /\/play\/scripts\/[^/]+\/reset$/,
  /\/archive\/wrong-book\/[^/]+\/replay$/
]

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

let isRefreshing = false
let refreshSubscribers = []
let guestRefreshPromise = null

async function ensureFreshGuestSession() {
  if (guestRefreshPromise) return guestRefreshPromise
  guestRefreshPromise = (async () => {
    const newToken = rotateGuestToken()
    const res = await axios.post('/api/guest/session', null, {
      headers: { 'X-Guest-Token': newToken },
      timeout: 15000
    })
    if (res.data?.code !== 0) {
      throw new Error(res.data?.message || '游客会话初始化失败')
    }
    return newToken
  })().finally(() => {
    guestRefreshPromise = null
  })
  return guestRefreshPromise
}

function subscribeTokenRefresh(cb) {
  refreshSubscribers.push(cb)
}

function onTokenRefreshed(newAccessToken) {
  refreshSubscribers.forEach((cb) => cb(newAccessToken))
  refreshSubscribers = []
}

function onRefreshFailed(err) {
  refreshSubscribers.forEach((cb) => cb(null, err))
  refreshSubscribers = []
}

request.interceptors.request.use(
  (config) => {
    const accessToken = getAccessToken()
    const guestToken = getOrCreateGuestToken()

    if (accessToken) {
      config.headers.Authorization = `Bearer ${accessToken}`
    }
    // 游客身份头始终附带或按需附带；后端除 merge 外均以 Authorization 为准
    if (!accessToken || config.url?.includes('/guest/')) {
      config.headers['X-Guest-Token'] = guestToken
    }

    const urlPath = config.url || ''
    if (
      (config.method || '').toLowerCase() === 'post' &&
      IDEMPOTENT_PATTERNS.some((re) => re.test(urlPath)) &&
      !config.headers['X-Request-Id']
    ) {
      config.headers['X-Request-Id'] = generateUuid()
    }

    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(
  async (response) => {
    const res = response.data
    // 兼容二进制流下载
    if (response.config.responseType === 'blob') {
      return res
    }
    if (res && typeof res.code === 'number') {
      if (res.code === 0) {
        return res.data
      }
      // 游客态下若遇游客凭证无效(10005)或已归档(10006)，自动轮换并重建游客会话后无感重试一次
      const isGuestError = res.code === 10005 || res.code === 10006
      const reqUrl = response.config?.url || ''
      if (isGuestError && !getAccessToken() && !response.config?._guestRetry && !reqUrl.includes('/guest/merge')) {
        try {
          response.config._guestRetry = true
          const newGuestToken = await ensureFreshGuestSession()
          response.config.headers = response.config.headers || {}
          response.config.headers['X-Guest-Token'] = newGuestToken
          return request(response.config)
        } catch {
          // 重建失败则继续按原业务错误抛出
        }
      }
      const err = new Error(res.message || '请求失败')
      err.code = res.code
      err.data = res.data
      return Promise.reject(err)
    }
    return res
  },
  async (error) => {
    const originalRequest = error.config
    const status = error.response?.status

    if (status === 401 && originalRequest && !originalRequest._retry && !originalRequest.url?.includes('/auth/refresh')) {
      const refreshToken = getRefreshToken()
      if (!refreshToken) {
        clearTokens()
        return Promise.reject(new Error('登录状态已失效，请重新登录'))
      }

      if (isRefreshing) {
        return new Promise((resolve, reject) => {
          subscribeTokenRefresh((newToken, refreshErr) => {
            if (refreshErr || !newToken) {
              reject(refreshErr || new Error('登录状态已过期'))
              return
            }
            originalRequest.headers.Authorization = `Bearer ${newToken}`
            resolve(request(originalRequest))
          })
        })
      }

      originalRequest._retry = true
      isRefreshing = true

      try {
        const refreshRes = await axios.post('/api/auth/refresh', { refreshToken })
        const payload = refreshRes.data
        if (payload?.code === 0 && payload.data?.accessToken) {
          setTokens(payload.data.accessToken, payload.data.refreshToken)
          onTokenRefreshed(payload.data.accessToken)
          originalRequest.headers.Authorization = `Bearer ${payload.data.accessToken}`
          return request(originalRequest)
        }
        throw new Error(payload?.message || '刷新令牌失败')
      } catch (refreshErr) {
        clearTokens()
        onRefreshFailed(refreshErr)
        return Promise.reject(refreshErr)
      } finally {
        isRefreshing = false
      }
    }

    const msg = error.response?.data?.message || error.message || '网络异常，请稍后重试'
    const wrapped = new Error(msg)
    wrapped.code = error.response?.data?.code || status || 50000
    wrapped.status = status
    wrapped.data = error.response?.data?.data
    return Promise.reject(wrapped)
  }
)

export default request
