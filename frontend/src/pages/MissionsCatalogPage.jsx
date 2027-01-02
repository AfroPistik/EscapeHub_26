import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { missionsApi } from '../api/missionsApi'
import { teamsApi } from '../api/teamsApi'

const DIFFICULTY_LABELS = {
  EASY: 'Εύκολη',
  MEDIUM: 'Μέτρια',
  HARD: 'Δύσκολη',
}

export default function MissionsCatalogPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const requestedTeamId = searchParams.get('team')
  const [teams, setTeams] = useState([])
  const [selectedTeamId, setSelectedTeamId] = useState('')
  const [missions, setMissions] = useState([])
  const [activeSession, setActiveSession] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [busyMissionId, setBusyMissionId] = useState(null)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')

    Promise.all([teamsApi.getMyTeams(), missionsApi.getMissions()])
      .then(([teamsData, missionsData]) => {
        if (!active) return
        const teamList = Array.isArray(teamsData) ? teamsData : []
        const missionList = Array.isArray(missionsData) ? missionsData : []
        setTeams(teamList)
        setMissions(missionList)
        if (teamList.length > 0) {
          const requested = teamList.find(t => String(t.id) === requestedTeamId)
          setSelectedTeamId(String((requested ?? teamList[0]).id))
        }
      })
      .catch(err => {
        if (!active) return
        setError(err instanceof ApiError ? err.message : 'Σφάλμα φόρτωσης αποστολών.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
   }, [requestedTeamId])

  useEffect(() => {
    if (!selectedTeamId) {
      setActiveSession(null)
      return
    }
    let active = true
    missionsApi
      .getActiveTeamSession(selectedTeamId)
      .then(session => {
        if (!active) return
        setActiveSession(session && session.status === 'ACTIVE' ? session : null)
      })
      .catch(() => {
        if (active) setActiveSession(null)
      })

    return () => {
      active = false
    }
  }, [selectedTeamId])

  async function handleStart(missionId) {
    setError('')
    setBusyMissionId(missionId)
    try {
      const created = await missionsApi.startMission(missionId, Number(selectedTeamId))
      const targetId = created?.id ?? created?.sessionId
      if (targetId != null) {
        navigate(`/sessions/${targetId}`)
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Κάτι πήγε στραβά.')
    } finally {
      setBusyMissionId(null)
    }
  }

  return (
    <main>
      <h1>Διαθέσιμες αποστολές</h1>

      {loading && <p>Φόρτωση αποστολών...</p>}
      {error && <p role="alert">{error}</p>}

      {!loading && teams.length > 0 && (
        <label>
          Ομάδα
          <select
            value={selectedTeamId}
            onChange={e => setSelectedTeamId(e.target.value)}
          >
            {teams.map(team => (
              <option key={team.id} value={String(team.id)}>
                {team.name}
              </option>
            ))}
          </select>
        </label>
      )}

      {!loading && missions.length === 0 && (
        <p>Δεν υπάρχουν διαθέσιμες αποστολές.</p>
      )}

      {!loading && missions.length > 0 && (
        <ul>
          {missions.map(mission => {
            const hasActive =
              activeSession &&
              activeSession.missionId === mission.id &&
              activeSession.status === 'ACTIVE'
            const isBusy = busyMissionId === mission.id

            return (
              <li key={mission.id}>
                <h2>{mission.title}</h2>
                {mission.description && <p>{mission.description}</p>}
                <p>
                  Δυσκολία: {DIFFICULTY_LABELS[mission.difficulty] ?? mission.difficulty}
                  {mission.estimatedMinutes != null && ` — Εκτιμώμενη διάρκεια: ${mission.estimatedMinutes} λεπτά`}
                </p>
                {hasActive ? (
                  <button
                    type="button"
                    onClick={() => navigate(`/sessions/${activeSession.id}`)}
                  >
                    Συνέχεια
                  </button>
                ) : (
                  <button
                    type="button"
                    disabled={!selectedTeamId || isBusy}
                    onClick={() => handleStart(mission.id)}
                  >
                    {isBusy ? 'Έναρξη...' : 'Έναρξη'}
                  </button>
                )}
              </li>
            )
          })}
        </ul>
      )}
    </main>
  )
}