import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { teamsApi } from '../api/teamsApi'

const MESSAGES = {
  INVALID_INVITE_CODE: 'Ο κωδικός πρόσκλησης είναι άκυρος.',
  ALREADY_MEMBER: 'Είσαι ήδη μέλος αυτής της ομάδας.',
}

export default function JoinTeamPage() {
  const [code, setCode] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  const onSubmit = async e => {
    e.preventDefault()
    setError('')
    if (!code.trim()) return setError('Γράψε έναν κωδικό πρόσκλησης.')
    setLoading(true)
    try {
      const team = await teamsApi.joinTeam(code.trim())
      navigate(`/teams/${team.id}`)
    } catch (err) {
      setError(MESSAGES[err.code] || err.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <main>
      <h1>Ένταξη με κωδικό</h1>
      <form onSubmit={onSubmit} noValidate>
        <label htmlFor="invite-code">Κωδικός πρόσκλησης</label>
        <input id="invite-code" value={code} onChange={e => setCode(e.target.value)} disabled={loading} />
        {error && <p role="alert">{error}</p>}
        <button type="submit" disabled={loading}>{loading ? 'Ένταξη...' : 'Ένταξη'}</button>
      </form>
    </main>
  )
}