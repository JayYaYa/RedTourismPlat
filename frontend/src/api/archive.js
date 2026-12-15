import request from './request'

export const archiveApi = {
  getRelics(params = {}) {
    return request.get('/archive/relics', { params })
  },
  getRelicDetail(relicId) {
    return request.get(`/archive/relics/${relicId}`)
  },
  getWrongBook(params = {}) {
    return request.get('/archive/wrong-book', { params })
  },
  getWrongBookDetail(wrongId) {
    return request.get(`/archive/wrong-book/${wrongId}`)
  },
  replayWrongQuestion(wrongId, answer) {
    return request.post(`/archive/wrong-book/${wrongId}/replay`, { answer })
  },
  setWrongMastered(wrongId, mastered) {
    return request.patch(`/archive/wrong-book/${wrongId}/mastered`, { mastered })
  },
  getRecords(params = {}) {
    return request.get('/archive/records', { params })
  },
  getLeaderboard(params = { period: 'week', limit: 50 }) {
    return request.get('/leaderboard', { params })
  }
}
