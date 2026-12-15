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
    fetchProfile,
    login,
    register,
    smsLogin,
    logout
  }
})
