import { api } from './client'
export { ApiError } from './client'

export const teamsApi = {
  getMyTeams: () => api.get('/teams/mine'),
  createTeam: name => api.post('/teams', { name }),
  getTeamById: id => api.get(`/teams/${id}`),
  joinTeam: inviteCode => api.post('/teams/join', { inviteCode }),
  getMembers: id => api.get(`/teams/${id}/members`),
  leaveTeam: id => api.delete(`/teams/${id}/members/me`),
  removeMember: (id, userId) => api.delete(`/teams/${id}/members/${userId}`),
}