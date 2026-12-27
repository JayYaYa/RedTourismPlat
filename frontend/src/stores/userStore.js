import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/api/auth'
import { clearTokens, getAccessToken, getOrCreateGuestToken, rotateGuestToken, setTokens } from '@/api/request'

export const useUserStore = defineStore('user', () => {
  const profile = ref(null)
  const guestSession = ref(null)
  const initialized = ref(false)
  const mergeReport = ref(null)
  const hasToken = ref(Boolean(getAccessToken()))
  const captchaConfig = ref(null)
  let initPromise = null
  let captchaPromise = null

  const isAuthenticated = computed(() => Boolean(hasToken.value && profile.value))
  const isAdmin = computed(() => profile.value?.role === 'ROLE_ADMIN')
  const isGuest = computed(() => !isAuthenticated.value)

  function syncTokens(accessToken, refreshToken) {
    setTokens(accessToken, refreshToken)
    hasToken.value = Boolean(getAccessToken())
  }

  function resetAuthTokens() {
    clearTokens()
    hasToken.value = false
  }

  async function initIdentity() {
    if (initialized.value) return
    if (initPromise) return initPromise
    initPromise = (async () => {
      getOrCreateGuestToken()
      const token = getAccessToken()
      if (token) {
        try {
          profile.value = await authApi.getProfile()
          initialized.value = true
          return
        } catch {
          resetAuthTokens()
          profile.value = null
        }
      }
      try {
        guestSession.value = await authApi.initGuestSession()
      } catch {
        // 游客会话初始化失败时保留本地 UUID 容错
      }
      initialized.value = true
    })()
    try {
      await initPromise
    } finally {
      initPromise = null
    }
  }

  async function getCaptchaConfig() {
    if (captchaConfig.value) return captchaConfig.value
    if (captchaPromise) return captchaPromise
    captchaPromise = authApi.getCaptchaConfig().then((cfg) => {
      if (cfg) captchaConfig.value = cfg
      return cfg
    }).finally(() => {
      captchaPromise = null
    })
    return captchaPromise
  }

  async function fetchProfile() {
    if (!getAccessToken()) return null
    profile.value = await authApi.getProfile()
    return profile.value
  }

  async function tryMergeGuest() {
    const hasGuest = Boolean(localStorage.getItem('rs_guest_token'))
    if (!hasGuest) return null
    try {
      const report = await authApi.mergeGuestAssets()
      mergeReport.value = report
      // 合并后旧游客凭证已在服务端归档，主动轮换避免后续退出或过期时残留失效凭证
      rotateGuestToken()
      return report
    } catch {
      return null
    }
  }

  async function login(credentials) {
    const res = await authApi.login(credentials)
    const tokens = res.tokens || res
    syncTokens(tokens.accessToken, tokens.refreshToken)
    profile.value = res.user || res.profile || (await authApi.getProfile())
    if (profile.value?.role !== 'ROLE_ADMIN') {
      await tryMergeGuest()
      await fetchProfile()
    }
    return profile.value
  }

  async function register(payload) {
    const res = await authApi.register(payload)
    const tokens = res.tokens || res
    syncTokens(tokens.accessToken, tokens.refreshToken)
    profile.value = res.user || res.profile || (await authApi.getProfile())
    await tryMergeGuest()
    await fetchProfile()
    return profile.value
  }

  async function smsLogin(payload) {
    const res = await authApi.smsLogin(payload)
    const tokens = res.tokens || res
    syncTokens(tokens.accessToken, tokens.refreshToken)
    profile.value = res.user || res.profile || (await authApi.getProfile())
    await tryMergeGuest()
    await fetchProfile()
    return profile.value
  }

  async function logout() {
    try {
      if (getAccessToken()) {
        await authApi.logout()
      }
    } finally {
      resetAuthTokens()
      profile.value = null
      mergeReport.value = null
      rotateGuestToken()
      guestSession.value = await authApi.initGuestSession().catch(() => null)
    }
  }

  return {
    profile,
    guestSession,
    initialized,
    mergeReport,
    isAuthenticated,
    isAdmin,
    isGuest,
    initIdentity,
    getCaptchaConfig,
    fetchProfile,
    login,
    register,
    smsLogin,
    logout
  }
})
