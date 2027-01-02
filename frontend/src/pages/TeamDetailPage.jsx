import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { teamsApi } from '../api/teamsApi'
import { useAuth } from '../auth/AuthContext'

const ERRORS = {
  NOT_A_MEMBER: 'Δεν είσαι μέλος αυτής της ομάδας.',
  FORBIDDEN: 'Δεν έχεις δικαίωμα για αυτή την ενέργεια.',
  TEAM_NOT_FOUND: 'Η ομάδα δεν βρέθηκε.',
  OWNER_CANNOT_LEAVE: 'Ο διαχειριστής δεν μπορεί να αποχωρήσει.',
  OWNER_CANNOT_REMOVE_SELF: 'Ο διαχειριστής δεν μπορεί να αφαιρέσει τον εαυτό του.',
}
const msg = err => ERRORS[err?.code] || err?.message || 'Κάτι πήγε στραβά'

export default function TeamDetailPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const navigate = useNavigate()
  const [team, setTeam] = useState(null)
  const [members, setMembers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [copied, setCopied] = useState(false)

  const load = useCallback(async () => {
    try {
      const [t, m] = await Promise.all([teamsApi.getTeamById(id), teamsApi.getMembers(id)])
      setTeam(t); setMembers(m); setError('')
    } catch (err) {
      setTeam(null); setError(msg(err))
    } finally {
      setLoading(false)
    }
  }, [id])

  useEffect(() => { setLoading(true); load() }, [load])

  const me = members.find(m => m.userId === user?.id)
  const isOwner = me?.role === 'OWNER'

  const remove = async userId => {
    try { await teamsApi.removeMember(id, userId); await load() }
    catch (err) { setError(msg(err)) }
  }
  const leave = async () => {
    try { await teamsApi.leaveTeam(id); navigate('/teams') }
    catch (err) { setError(msg(err)) }
  }
  const copy = async () => {
    try { await navigator.clipboard.writeText(team.inviteCode); setCopied(true); setTimeout(() => setCopied(false), 2000) }
    catch { setError('Αδυναμία αντιγραφής.') }
  }

  if (loading) return <p>Φόρτωση...</p>
  if (!team) return (<main><p role="alert">{error}</p><Link to="/teams">Πίσω στις ομάδες μου</Link></main>)

  return (
    <main>
      <Link to="/teams">← Πίσω στις ομάδες μου</Link>
      <h1>{team.name}</h1>
      <p>
        Κωδικός πρόσκλησης: <strong>{team.inviteCode}</strong>{' '}
        <button type="button" onClick={copy}>{copied ? 'Αντιγράφηκε!' : 'Αντιγραφή'}</button>
      </p>
      {error && <p role="alert">{error}</p>}
            <p>
              <Link to={`/missions?team=${team.id}`}>Ξεκινήστε ή συνεχίστε αποστολή →</Link>
            </p>
      <h2>Μέλη ({members.length})</h2>
      <ul>
        {members.map(m => (
          <li key={m.userId}>
            {m.username} — {m.role === 'OWNER' ? 'Διαχειριστής' : 'Μέλος'}
            {isOwner && m.userId !== user.id && (
              <button type="button" onClick={() => remove(m.userId)}>Αφαίρεση</button>
            )}
          </li>
        ))}
      </ul>
      {me?.role === 'MEMBER' && <button type="button" onClick={leave}>Αποχώρηση</button>}
    </main>
  )
}