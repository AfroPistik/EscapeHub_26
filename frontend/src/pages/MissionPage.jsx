import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import JournalPanel from '../components/JournalPanel'
import RoutesPanel from '../components/RoutesPanel'

export default function MissionPage() {
  const { id } = useParams()
  const [session, setSession] = useState(null)
  const [routes, setRoutes] = useState([])
  const [entries, setEntries] = useState([])
  const [usernames, setUsernames] = useState({})
  const [loading, setLoading] = useState(true)
  const [pageError, setPageError] = useState('') // 403/404 κ.λπ.: δεν δείχνουμε την οθόνη
  const [journalLoading, setJournalLoading] = useState(false)
  const [journalError, setJournalError] = useState('')
  const [actionError, setActionError] = useState('')
  const [addingId, setAddingId] = useState(null)

  const loadJournal = useCallback(async () => {
    setJournalLoading(true)
    try {
      setEntries(await sessionsApi.getJournal(id))
      setJournalError('')
    } catch (err) {
      setJournalError(err.message)
    } finally {
      setJournalLoading(false)
    }
  }, [id])

  const loadSession = useCallback(async () => {
    const s = await sessionsApi.getSession(id)
    setSession(s)
    setRoutes(await sessionsApi.getRoutes(id))
    return s
  }, [id])

  useEffect(() => {
    let active = true
    setLoading(true)
    setPageError('')
    ;(async () => {
      try {
        const s = await loadSession()
        if (!active) return
        // τα ονόματα των μελών είναι δευτερεύοντα: αν αποτύχουν, δείχνουμε «άγνωστο μέλος»
        teamsApi.getMembers(s.teamId)
          .then(members => active && setUsernames(Object.fromEntries(members.map(m => [m.userId, m.username]))))
          .catch(() => {})
        await loadJournal()
      } catch (err) {
        if (active) setPageError(err.message)
      } finally {
        if (active) setLoading(false)
      }
    })()
    return () => { active = false }
  }, [loadSession, loadJournal])

  const addToJournal = async evidenceId => {
    setActionError('')
    setAddingId(evidenceId)
    try {
      await sessionsApi.addJournalEntry(id, evidenceId)
      await loadJournal()
    } catch (err) {
      setActionError(err.message)
      if (err.code === 'EVIDENCE_ALREADY_IN_JOURNAL') await loadJournal() // κάποιος άλλος πρόλαβε
    } finally {
      setAddingId(null)
    }
  }

  const submitAnswer = async (puzzleId, answer) => {
    await sessionsApi.submitAnswer(id, puzzleId, answer) // τα σφάλματα τα δείχνει η φόρμα
    await loadSession()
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
  const active = session.status === 'ACTIVE'

  return (
    <main>
      <Link to={`/teams/${session.teamId}`}>← Πίσω στην ομάδα</Link>
      <h1>Αποστολή: {session.missionId}</h1>
      {!active && <p role="status">Η αποστολή ολοκληρώθηκε.</p>}
      {actionError && <p role="alert">{actionError}</p>}

      <RoutesPanel
        routes={routes}
        session={session}
        inJournalIds={inJournalIds}
        onAddToJournal={addToJournal}
        addingId={addingId}
      />
      <AnswerForm onSubmit={submitAnswer} disabled={!active} />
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