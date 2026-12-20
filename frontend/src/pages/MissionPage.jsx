import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import EvidencePanel from '../components/EvidencePanel'
import JournalPanel from '../components/JournalPanel'
import PuzzlesPanel from '../components/PuzzlesPanel'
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
  const [content, setContent] = useState({ stages: [], evidences: [] })
  const [contentError, setContentError] = useState('')
  const [openEvidenceIds, setOpenEvidenceIds] = useState(() => new Set())
  const [inspectingId, setInspectingId] = useState(null)
  const [selectedPuzzleId, setSelectedPuzzleId] = useState('')
  const [entries, setEntries] = useState([])
  const [usernames, setUsernames] = useState({})
  const [loading, setLoading] = useState(true)
  const [pageError, setPageError] = useState('') // 403/404 κ.λπ.: δεν δείχνουμε την οθόνη
  const [journalLoading, setJournalLoading] = useState(false)
  const [journalError, setJournalError] = useState('')
  const [actionError, setActionError] = useState('')
  const [addingId, setAddingId] = useState(null)
  const [combining, setCombining] = useState(false)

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

  // Γρίφοι ανά διαδρομή και περιεχόμενο των αποκαλυμμένων στοιχείων.
  // Δευτερεύον κι αυτό: αν αποτύχει, το μήνυμα φαίνεται μόνο στο πάνελ των γρίφων.
  const loadContent = useCallback(async () => {
    try {
      const data = await sessionsApi.getContent(id)
      if (currentId.current !== id) return
      setContent(data)
      setContentError('')
    } catch (err) {
      if (currentId.current === id) setContentError(err.message)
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
        await Promise.all([loadRoutes(), loadContent(), loadJournal()])
      } catch (err) {
        if (active) setPageError(err.message)
      } finally {
        if (active) setLoading(false)
      }
    })()
    return () => { active = false }
  }, [loadSession, loadRoutes, loadContent, loadJournal])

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

  const combineJournalEntries = async evidenceIds => {
    setActionError('')
    setCombining(true)
    try {
      const prevUnlocked = new Set(session?.unlockedStageIds ?? [])
      const updatedSession = await sessionsApi.combineJournalEntries(id, { evidenceIds })
      const nextUnlocked = updatedSession?.unlockedStageIds ?? []
      const newlyUnlocked = nextUnlocked.filter(stageId => !prevUnlocked.has(stageId))

      try {
        await Promise.all([loadJournal(), loadSession(), loadRoutes(), loadContent()])
      } catch (err) {
        setActionError(`Ο συνδυασμός καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
      }

      if (newlyUnlocked.length > 0) {
        return `Επιτυχής σύνδεση! Ξεκλείδωσε: ${newlyUnlocked.join(', ')}.`
      }
      return 'Ο συνδυασμός ολοκληρώθηκε.'
    } finally {
      if (currentId.current === id) setCombining(false)
    }
  }

  const submitAnswer = async (puzzleId, answer) => {
    await sessionsApi.submitAnswer(id, puzzleId, answer) // σφάλμα εδώ: το δείχνει η φόρμα
    // Από εδώ και κάτω η απάντηση έχει γίνει δεκτή. Αν αποτύχει μόνο η ανανέωση,
    // δεν είναι σφάλμα της φόρμας (αλλιώς μια νέα υποβολή θα έδινε PUZZLE_ALREADY_SOLVED).
    setActionError('')
    try {
      await Promise.all([loadSession(), loadRoutes(), loadContent()])
    } catch (err) {
      setActionError(`Η απάντηση καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
    }
  }

  const completed = session?.status === 'COMPLETED'

  // Άνοιγμα στοιχείου: καλεί το POST /inspect. Το 409 ALREADY_REVEALED σημαίνει ότι το στοιχείο
  // είναι ήδη αποκαλυμμένο, άρα απλώς το ανοίγουμε. Κάθε άλλο σφάλμα (π.χ. 403 EVIDENCE_LOCKED)
  // δείχνει μήνυμα και το περιεχόμενο δεν ανοίγει. Σε ολοκληρωμένη αποστολή δεν καλούμε το API
  // (η μηχανή το απορρίπτει) και το στοιχείο ανοίγει μόνο για ανάγνωση.
  const openEvidence = async evidenceId => {
    setActionError('')
    setInspectingId(evidenceId)
    try {
      if (!completed) {
        try {
          await sessionsApi.inspectItem(id, evidenceId)
        } catch (err) {
          if (err.code !== 'ALREADY_REVEALED') throw err
        }
      }
      setOpenEvidenceIds(prev => new Set(prev).add(evidenceId))
      if (!completed) {
        try {
          await Promise.all([loadSession(), loadRoutes(), loadContent()])
        } catch (err) {
          setActionError(`Το στοιχείο άνοιξε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
        }
      }
    } catch (err) {
      setActionError(err.message)
    } finally {
      setInspectingId(null)
    }
  }

  const closeEvidence = evidenceId => {
    setOpenEvidenceIds(prev => {
      const next = new Set(prev)
      next.delete(evidenceId)
      return next
    })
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
  const evidenceTitles = Object.fromEntries(
      (content.evidences ?? []).map(ev => [ev.evidenceId, ev.title]),
  )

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
            addingId={addingId}
            readOnly={completed}
        />
        <PuzzlesPanel
            stages={content.stages}
            error={contentError}
            onSelectPuzzle={setSelectedPuzzleId}
            readOnly={completed}
        />
        <EvidencePanel
            evidences={content.evidences}
            openIds={openEvidenceIds}
            inspectingId={inspectingId}
            onOpen={openEvidence}
            onClose={closeEvidence}
        />
        <AnswerForm onSubmit={submitAnswer} disabled={completed} selectedPuzzleId={selectedPuzzleId} />
        <JournalPanel
            entries={entries}
            usernames={usernames}
            evidenceTitles={evidenceTitles}
            loading={journalLoading}
            error={journalError}
            onRefresh={loadJournal}
            onCombine={completed ? undefined : combineJournalEntries}
            combining={combining}
        />
      </main>
  )
}