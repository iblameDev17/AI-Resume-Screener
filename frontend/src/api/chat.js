import api from './axios'

export function getChatIndexStatus(jobId) {
  return api.get(`/api/jobs/${jobId}/chat/index`)
}

export function prepareChatIndex(jobId) {
  return api.post(`/api/jobs/${jobId}/chat/index`)
}

export function listChatSessions(jobId) {
  return api.get(`/api/jobs/${jobId}/chat/sessions`)
}

export function createChatSession(jobId, payload = {}) {
  return api.post(`/api/jobs/${jobId}/chat/sessions`, payload)
}

export function getChatSession(jobId, sessionId) {
  return api.get(`/api/jobs/${jobId}/chat/sessions/${sessionId}`)
}

export function deleteChatSession(jobId, sessionId) {
  return api.delete(`/api/jobs/${jobId}/chat/sessions/${sessionId}`)
}

export function askChatQuestion(jobId, payload) {
  return api.post(`/api/jobs/${jobId}/chat/messages`, payload)
}

