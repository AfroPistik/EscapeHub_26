import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import JournalPanel from '../components/JournalPanel'
import RoutesPanel from '../components/RoutesPanel'

export default function MissionPage() {
  const { id } = useParams()


  const currentId = useRef(id)
  useEffect(() => {
    currentId.current = id
    return () => { currentId.current = null }
  }, [id])

  const [session, setSession] = useState(null)
  const [routes, setRoutes] = useState([])
  const [routesError, setRoutesError] = useState('')
  const [entries, setEntries] = useState([])
  const [usernames, setUsernames] = useState({})
  const [loading, setLoading] = useState(true)


  const loadSession = useCallback(async () => {
    const s = await sessionsApi.getSession(id)
    if (currentId.current !== id) return null
    setSession(s)
    return s
  }, [id])


  const loadRoutes = useCallback(async () => {
    try {
      const data = await sessionsApi.getRoutes(id)
      if (currentId.current !== id) return
      setRoutes(data)
      setRoutesError('')
    } catch (err) {
      if (currentId.current === id) setRoutesError(err.message)
    }
  }, [id])

  const loadJournal = useCallback(async () => {
    setJournalLoading(true)
    try {
      const data = await sessionsApi.getJournal(id)
      if (currentId.current !== id) return
      setEntries(data)
      setJournalError('')
    } catch (err) {
      if (currentId.current === id) setJournalError(err.message)
    } finally {
      if (currentId.current === id) setJournalLoading(false)
    }
  }, [id])

  useEffect(() => {
    let active = true
    setLoading(true)
    setPageError('')
    ;(async () => {
      try {
        const s = await loadSession()
        if (!active || !s) return

        teamsApi.getMembers(s.teamId)
          .then(members => active && setUsernames(Object.fromEntries(members.map(m => [m.userId, m.username]))))
          .catch(() => {})
        await Promise.all([loadRoutes(), loadJournal()])
      } catch (err) {
        if (active) setPageError(err.message)
      } finally {
        if (active) setLoading(false)
      }
    })()
    return () => { active = false }
  }, [loadSession, loadRoutes, loadJournal])

  const addToJournal = async evidenceId => {
    setActionError('')

    setAddingId(evidenceId)
    try {
      await sessionsApi.addJournalEntry(id, evidenceId)
      await loadJournal()
    } catch (err) {
      setActionError(err.message)

    } finally {
      setAddingId(null)
    }
  }


    setActionError('')
    try {
      await Promise.all([loadSession(), loadRoutes()])
    } catch (err) {
      setActionError(`Η απάντηση καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
    }
  }

  if (loading) return <p>Φόρτωση αποστολής...</p>
  if (pageError) {
    return (
      <main>
        <p role="alert">{pageError}</p>
        <Link to="/teams">Πίσω στις ομάδες μου</Link>
      </main>
    )
  }

  const inJournalIds = new Set(entries.map(e => e.evidenceId))
  const completed = session.status === 'COMPLETED'

  return (
    <main>
      <Link to={`/teams/${session.teamId}`}>← Πίσω στην ομάδα</Link>
      <h1>Αποστολή: {session.missionId}</h1>
      {completed && <p role="status">Η αποστολή ολοκληρώθηκε.</p>}

      {actionError && <p role="alert">{actionError}</p>}

      <RoutesPanel
        routes={routes}
        routesError={routesError}
        session={session}
        inJournalIds={inJournalIds}
        onAddToJournal={addToJournal}

        readOnly={completed}
      />
      <AnswerForm onSubmit={submitAnswer} disabled={completed} />
      <JournalPanel
        entries={entries}
        usernames={usernames}
        loading={journalLoading}
        error={journalError}
        onRefresh={loadJournal}
      />
    </main>
  )
}