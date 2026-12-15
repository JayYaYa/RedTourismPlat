import request from './request'

export const adminApi = {
  // 历史时期
  getChapters() {
    return request.get('/admin/chapters')
  },
  createChapter(data) {
    return request.post('/admin/chapters', data)
  },
  updateChapter(chapterId, data) {
    return request.put(`/admin/chapters/${chapterId}`, data)
  },
  deleteChapter(chapterId) {
    return request.delete(`/admin/chapters/${chapterId}`)
  },

  // 剧本与版本
  getScripts(params = {}) {
    return request.get('/admin/scripts', { params })
  },
  createScript(data) {
    return request.post('/admin/scripts', data)
  },
  getScriptDetail(scriptId) {
    return request.get(`/admin/scripts/${scriptId}`)
  },
  updateScript(scriptId, data) {
    return request.put(`/admin/scripts/${scriptId}`, data)
  },
  createNewVersion(scriptId) {
    return request.post(`/admin/scripts/${scriptId}/versions`)
  },
  validateScript(scriptId) {
    return request.post(`/admin/scripts/${scriptId}/validate`)
  },
  publishScript(scriptId) {
    return request.post(`/admin/scripts/${scriptId}/publish`)
  },
  unpublishScript(scriptId) {
    return request.post(`/admin/scripts/${scriptId}/unpublish`)
  },
  deleteScript(scriptId) {
    return request.delete(`/admin/scripts/${scriptId}`)
  },

  // 节点、选项、答案、素材
  getNodes(scriptId) {
    return request.get(`/admin/scripts/${scriptId}/nodes`)
  },
  createNode(scriptId, data) {
    return request.post(`/admin/scripts/${scriptId}/nodes`, data)
  },
  updateNode(nodeId, data) {
    return request.put(`/admin/nodes/${nodeId}`, data)
  },
  deleteNode(nodeId) {
    return request.delete(`/admin/nodes/${nodeId}`)
  },
  createOption(nodeId, data) {
    return request.post(`/admin/nodes/${nodeId}/options`, data)
  },
  updateOption(optionId, data) {
    return request.put(`/admin/options/${optionId}`, data)
  },
  deleteOption(optionId) {
    return request.delete(`/admin/options/${optionId}`)
  },
  saveAnswerConfig(nodeId, data) {
    return request.put(`/admin/nodes/${nodeId}/answer-config`, data)
  },
  bindNodeMedia(nodeId, mediaList) {
    return request.put(`/admin/nodes/${nodeId}/media`, mediaList)
  },

  // 信物与素材库
  getRelics() {
    return request.get('/admin/relics')
  },
  createRelic(data) {
    return request.post('/admin/relics', data)
  },
  updateRelic(relicId, data) {
    return request.put(`/admin/relics/${relicId}`, data)
  },
  deleteRelic(relicId) {
    return request.delete(`/admin/relics/${relicId}`)
  },
  getMedia(params = {}) {
    return request.get('/admin/media', { params })
  },
  uploadMedia(file, assetType) {
    const formData = new FormData()
    formData.append('file', file)
    if (assetType) formData.append('assetType', assetType)
    return request.post('/admin/media', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  deleteMedia(assetId) {
    return request.delete(`/admin/media/${assetId}`)
  },

  // 批量导入
  importScriptNodes(scriptId, file, overwrite = false) {
    const formData = new FormData()
    formData.append('file', file)
    return request.post(`/admin/scripts/${scriptId}/import`, formData, {
      params: { overwrite },
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },

  // 运营看板
  getDashboardOverview(params = {}) {
    return request.get('/admin/dashboard/overview', { params })
  },
  getDashboardScripts(params = {}) {
    return request.get('/admin/dashboard/scripts', { params })
  },
  getDashboardTopWrong(params = {}) {
    return request.get('/admin/dashboard/top-wrong', { params })
  },

  // 审计日志
  getAuditLogs(params = {}) {
    return request.get('/admin/audit-logs', { params })
  },

  // 星火规则配置
  getSparkConfig() {
    return request.get('/admin/config/spark')
  },
  updateSparkConfig(data) {
    return request.put('/admin/config/spark', data)
  }
}
