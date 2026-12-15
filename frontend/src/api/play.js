import request from './request'

export const playApi = {
  getSandbox() {
    return request.get('/play/sandbox')
  },
  getBriefing(scriptId) {
    return request.get(`/play/scripts/${scriptId}/briefing`)
  },
  startOrResume(scriptId) {
    return request.post(`/play/scripts/${scriptId}/start`)
  },
  getCheckpoint(scriptId) {
    return request.get(`/play/scripts/${scriptId}/checkpoint`)
  },
  advanceNode(scriptId, nodeId, payload = {}) {
    return request.post(`/play/scripts/${scriptId}/nodes/${nodeId}/advance`, payload)
  },
  answerNode(scriptId, nodeId, answer) {
    return request.post(`/play/scripts/${scriptId}/nodes/${nodeId}/answer`, { answer })
  },
  resetMorale(scriptId) {
    return request.post(`/play/scripts/${scriptId}/reset`)
  }
}
