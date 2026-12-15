import request from './request'

export const authApi = {
  initGuestSession() {
    return request.post('/guest/session')
  },
  register(data) {
    return request.post('/auth/register', data)
  },
  login(data) {
    return request.post('/auth/login', data)
  },
  getCaptchaConfig() {
    return request.get('/auth/captcha/config')
  },
  sendSmsCode(payload) {
    const body = typeof payload === 'string' ? { phone: payload } : payload
    return request.post('/auth/sms/send', body)
  },
  smsLogin(data) {
    return request.post('/auth/sms/login', data)
  },
  resetPassword(data) {
    return request.post('/auth/password/reset', data)
  },
  logout() {
    return request.post('/auth/logout')
  },
  mergeGuestAssets() {
    return request.post('/guest/merge')
  },
  getProfile() {
    return request.get('/users/me')
  },
  updateProfile(data) {
    return request.put('/users/me', data)
  },
  sendPasswordSmsCode(data = {}) {
    return request.post('/users/me/password/sms-send', data)
  },
  updatePassword(data) {
    return request.put('/users/me/password', data)
  },
  bindPhone(data) {
    return request.put('/users/me/phone', data)
  },
  uploadAvatar(file) {
    const formData = new FormData()
    formData.append('file', file)
    return request.post('/users/me/avatar', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}
