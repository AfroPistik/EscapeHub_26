import { api } from './client'

export const sessionsApi = {
  getSession: id => api.get(`/sessions/${id}`),
  getRoutes: id => api.get(`/sessions/${id}/routes`),
  getJournal: id => api.get(`/sessions/${id}/journal`),
  addJournalEntry: (id, evidenceId) => api.post(`/sessions/${id}/journal`, { evidenceId }),
  combineJournalEntries: (id, payload) => api.post(`/sessions/${id}/combine`, payload),
  submitAnswer: (id, puzzleId, answer) => api.post(`/sessions/${id}/answers`, { puzzleId, answer }),
  getContent: id => api.get(`/sessions/${id}/content`),
  getCollaborativeStatus: (id, puzzleId) =>
    api.get(`/sessions/${id}/collaborative/${encodeURIComponent(puzzleId)}`),
  inspectItem: (id, itemId) => api.post(`/sessions/${id}/inspect`, { itemId }),
}