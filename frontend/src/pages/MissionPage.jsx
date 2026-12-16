import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import JournalPanel from '../components/JournalPanel'
import RoutesPanel from '../components/RoutesPanel'

export default function MissionPage() {
  const { id } = useParams()

  // Το id της session που δείχνει η σελίδα αυτή τη στιγμή (null μετά το unmount).
  // Μια απάντηση που έρχεται αργά για άλλο id αγνοείται, ώστε να μη γράφει σε λάθος state.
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
  const [pageError, setPageError] = useState('') // 403/404 κ.λπ.: δεν δείχνουμε την οθόνη
  const [journalLoading, setJournalLoading] = useState(false)
  const [journalError, setJournalError] = useState('')
  const [actionError, setActionError] = useState('')
  const [actionStatus, setActionStatus] = useState('')
  const [addingId, setAddingId] = useState(null)
  const [inspectingId, setInspectingId] = useState(null)

  const loadSession = useCallback(async () => {
    const s = await sessionsApi.getSession(id)
    if (currentId.current !== id) return null
    setSession(s)
    return s
  }, [id])

  // Οι διαδρομές είναι δευτερεύουσες: αν αποτύχουν, δείχνουμε μήνυμα μόνο στο πάνελ τους.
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
        // τα ονόματα των μελών είναι δευτερεύοντα: αν αποτύχουν, δείχνουμε «άγνωστο μέλος»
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
    setActionStatus('')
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

  const inspectItem = async itemId => {
    setActionError('')
    setActionStatus('')
    setInspectingId(itemId)
    try {
      await sessionsApi.inspectItem(id, itemId)
      await Promise.all([loadSession(), loadRoutes()])
      setActionStatus(`Ο έλεγχος του στοιχείου «${itemId}» ολοκληρώθηκε.`)
    } catch (err) {
      setActionError(err.message)
    } finally {
      setInspectingId(null)
    }
  }

  const submitAnswer = async (puzzleId, answer) => {
    setActionStatus('')
    await sessionsApi.submitAnswer(id, puzzleId, answer) // σφάλμα εδώ: το δείχνει η φόρμα
    // Από εδώ και κάτω η απάντηση έχει γίνει δεκτή. Αν αποτύχει μόνο η ανανέωση,
    // δεν είναι σφάλμα της φόρμας (αλλιώς μια νέα υποβολή θα έδινε PUZZLE_ALREADY_SOLVED).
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
      {actionStatus && <p role="status">{actionStatus}</p>}
      {actionError && <p role="alert">{actionError}</p>}

      <RoutesPanel
        routes={routes}
        routesError={routesError}
        session={session}
        inJournalIds={inJournalIds}
        onAddToJournal={addToJournal}
        onInspectItem={inspectItem}
        addingId={addingId}
        inspectingId={inspectingId}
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