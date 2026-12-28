import { api } from './client'

export const missionsApi = {
  getMissions: () => api.get('/missions'),
  startMission: (missionId, teamId) => api.post(`/missions/${missionId}/start`, { teamId }),
  getActiveTeamSession: teamId => api.get(`/teams/${teamId}/sessions/active`),
}