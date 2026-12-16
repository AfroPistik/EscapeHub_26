import { api } from './client'

export const sessionsApi = {
  getSession: id => api.get(`/sessions/${id}`),
  getRoutes: id => api.get(`/sessions/${id}/routes`),
  getJournal: id => api.get(`/sessions/${id}/journal`),
  addJournalEntry: (id, evidenceId) => api.post(`/sessions/${id}/journal`, { evidenceId }),
  inspectItem: (id, itemId) => api.post(`/sessions/${id}/inspect`, { itemId }),
  submitAnswer: (id, puzzleId, answer) => api.post(`/sessions/${id}/answers`, { puzzleId, answer }),
}