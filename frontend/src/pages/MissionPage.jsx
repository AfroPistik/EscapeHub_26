import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import EvidencePanel from '../components/EvidencePanel'
import JournalPanel from '../components/JournalPanel'
import PuzzlesPanel from '../components/PuzzlesPanel'
import RoutesPanel from '../components/RoutesPanel'
import { emptyContent, sanitizeContent } from '../security/lockedContent'

// Κωδικοί 403 που σημαίνουν «αυτό είναι ακόμα κλειδωμένο»: η οθόνη συγχρονίζεται με τον server.
const LOCKED_CODES = ['EVIDENCE_LOCKED', 'STAGE_LOCKED', 'PREREQUISITE_NOT_SOLVED']
// Στο ημερολόγιο, το EVIDENCE_NOT_REVEALED σημαίνει ότι η οθόνη έδειχνε στοιχείο που ο server δεν θεωρεί αποκαλυμμένο.
const JOURNAL_SYNC_CODES = [...LOCKED_CODES, 'EVIDENCE_NOT_REVEALED']

// Το key κάνει κάθε αποστολή ξεχωριστό στιγμιότυπο: όταν αλλάζει το id δεν μένει
// κανένα state (ούτε περιεχόμενο) της προηγούμενης οθόνης.
export default function MissionPage() {
  const { id } = useParams()
  return <MissionScreen key={id} id={id} />
}

function MissionScreen({ id }) {
  // alive: η σελίδα είναι ακόμα στην οθόνη. locked: έγινε 403 NOT_A_MEMBER και η οθόνη άδειασε.
  // Μια απάντηση που έρχεται αργά, σε οποιαδήποτε από τις δύο περιπτώσεις, αγνοείται.
  // Το locked δεν μηδενίζεται μέσα στο ίδιο στιγμιότυπο: μετά από NOT_A_MEMBER χρειάζεται
  // νέα φόρτωση σελίδας ή άλλο id αποστολής (νέο στιγμιότυπο λόγω του key).
  const alive = useRef(true)
  const locked = useRef(false)
  useEffect(() => {
    alive.current = true
    return () => { alive.current = false }
  }, [])
  const live = useCallback(() => alive.current && !locked.current, [])

  const [session, setSession] = useState(null)
  // Η τελευταία session από τον server. Το loadContent τη χρειάζεται για να ελέγξει τι έχει αποκαλυφθεί.
  const sessionRef = useRef(null)
  const [routes, setRoutes] = useState([])
  const [routesError, setRoutesError] = useState('')
  const [content, setContent] = useState(emptyContent)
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

  // 403 NOT_A_MEMBER: αδειάζουμε ΟΛΟ το state και δείχνουμε μόνο το μήνυμα πρόσβασης.
  const lockScreen = useCallback(message => {
    locked.current = true
    sessionRef.current = null
    setSession(null)
    setRoutes([])
    setRoutesError('')
    setContent(emptyContent())
    setContentError('')
    setOpenEvidenceIds(new Set())
    setSelectedPuzzleId('')
    setEntries([])
    setUsernames({})
    setJournalError('')
    setActionError('')
    setPageError(message)
    setLoading(false) // να μη μείνει «Φόρτωση» αν άλλα αιτήματα είναι ακόμα σε εξέλιξη
  }, [])

  // true όταν το σφάλμα ήταν NOT_A_MEMBER (και χειρίστηκε ήδη): ο καλών δεν κάνει τίποτα άλλο.
  const denyIfNotMember = useCallback(err => {
    if (err?.code !== 'NOT_A_MEMBER') return false
    if (alive.current) lockScreen(err.message)
    return true
  }, [lockScreen])

  const loadSession = useCallback(async () => {
    const s = await sessionsApi.getSession(id)
    if (!live()) return null
    sessionRef.current = s
    setSession(s)
    return s
  }, [id, live])

  // Οι διαδρομές είναι δευτερεύουσες: αν αποτύχουν, δείχνουμε μήνυμα μόνο στο πάνελ τους.
  const loadRoutes = useCallback(async () => {
    try {
      const data = await sessionsApi.getRoutes(id)
      if (!live()) return
      setRoutes(data)
      setRoutesError('')
    } catch (err) {
      if (denyIfNotMember(err)) return
      if (live()) setRoutesError(err.message)
    }
  }, [id, live, denyIfNotMember])

  // Γρίφοι ανά διαδρομή και περιεχόμενο των αποκαλυμμένων στοιχείων.
  // Το s είναι η ΤΕΛΕΥΤΑΙΑ session από τον server: ό,τι δεν έχει αποκαλυφθεί σε αυτήν δεν μπαίνει στο state.
  // Αν δεν δοθεί, χρησιμοποιείται η τελευταία γνωστή. Για φρέσκο αποτέλεσμα μετά από ενέργεια
  // να καλείται το refresh() και όχι το loadContent() παράλληλα με το loadSession().
  const loadContent = useCallback(async (s = sessionRef.current) => {
    try {
      const data = await sessionsApi.getContent(id)
      if (!live()) return
      const safe = sanitizeContent(data, s)
      setContent(safe)
      // Ανοιχτό στοιχείο που δεν υπάρχει πια στο περιεχόμενο κλείνει (όχι ασυνεπής οθόνη).
      const ids = new Set(safe.evidences.map(e => e.evidenceId))
      setOpenEvidenceIds(prev => new Set([...prev].filter(x => ids.has(x))))
      setContentError('')
    } catch (err) {
      if (denyIfNotMember(err)) return
      if (live()) setContentError(err.message)
    }
  }, [id, live, denyIfNotMember])

  const loadJournal = useCallback(async () => {
    setJournalLoading(true)
    try {
      const data = await sessionsApi.getJournal(id)
      if (!live()) return
      setEntries(data)
      setJournalError('')
    } catch (err) {
      if (denyIfNotMember(err)) return
      if (live()) setJournalError(err.message)
    } finally {
      if (live()) setJournalLoading(false)
    }
  }, [id, live, denyIfNotMember])

  // Πρώτα η session, μετά οι διαδρομές και το περιεχόμενο (που ελέγχεται με τη φρέσκια session).
  const refresh = useCallback(async () => {
    const s = await loadSession()
    if (!s) return
    await Promise.all([loadRoutes(), loadContent(s)])
  }, [loadSession, loadRoutes, loadContent])

  // Συγχρονισμός μετά από κλείδωμα: το NOT_A_MEMBER αδειάζει την οθόνη, κάθε άλλο σφάλμα δείχνεται.
  const resync = useCallback(async () => {
    try {
      await refresh()
    } catch (err) {
      if (!denyIfNotMember(err)) setActionError(`Η οθόνη δεν ανανεώθηκε. ${err.message}`)
    }
  }, [refresh, denyIfNotMember])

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
          .then(members => active && live() && setUsernames(Object.fromEntries(members.map(m => [m.userId, m.username]))))
          .catch(() => {})
        await Promise.all([loadRoutes(), loadContent(s), loadJournal()])
      } catch (err) {
        if (!active) return
        if (denyIfNotMember(err)) return
        if (live()) setPageError(err.message)
      } finally {
        if (active && alive.current) setLoading(false)
      }
    })()
    return () => { active = false }
  }, [loadSession, loadRoutes, loadContent, loadJournal, denyIfNotMember, live])

  const completed = session?.status === 'COMPLETED'

  const addToJournal = async evidenceId => {
    setActionError('')
    setAddingId(evidenceId)
    try {
      await sessionsApi.addJournalEntry(id, evidenceId)
      await loadJournal()
    } catch (err) {
      if (denyIfNotMember(err)) return
      setActionError(err.message)
      if (err.code === 'EVIDENCE_ALREADY_IN_JOURNAL') await loadJournal() // κάποιος άλλος πρόλαβε
      if (JOURNAL_SYNC_CODES.includes(err.code)) await resync()
    } finally {
      if (live()) setAddingId(null)
    }
  }

  const combineJournalEntries = async evidenceIds => {
    setActionError('')
    setCombining(true)
    try {
      const prevUnlocked = new Set(session?.unlockedStageIds ?? [])
      let updatedSession
      try {
        updatedSession = await sessionsApi.combineJournalEntries(id, { evidenceIds })
      } catch (err) {
        if (!denyIfNotMember(err) && JOURNAL_SYNC_CODES.includes(err.code)) await resync()
        throw err
      }
      const nextUnlocked = updatedSession?.unlockedStageIds ?? []
      const newlyUnlocked = nextUnlocked.filter(stageId => !prevUnlocked.has(stageId))

      try {
        await Promise.all([loadJournal(), refresh()])
      } catch (err) {
        if (!denyIfNotMember(err)) {
          setActionError(`Ο συνδυασμός καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
        }
      }

      if (newlyUnlocked.length > 0) {
        return `Επιτυχής σύνδεση! Ξεκλείδωσε: ${newlyUnlocked.join(', ')}.`
      }
      return 'Ο συνδυασμός ολοκληρώθηκε.'
    } finally {
      if (live()) setCombining(false)
    }
  }

  const submitAnswer = async (puzzleId, answer) => {
    let result
    try {
      result = await sessionsApi.submitAnswer(id, puzzleId, answer)
    } catch (err) {
      // Το σφάλμα το δείχνει η φόρμα. Αν όμως ήταν κλείδωμα, φέρνουμε την οθόνη στην κατάσταση του server.
      if (!denyIfNotMember(err) && LOCKED_CODES.includes(err.code)) await resync()
      throw err
    }
    // Από εδώ και κάτω η απάντηση έχει γίνει δεκτή. Αν αποτύχει μόνο η ανανέωση,
    // δεν είναι σφάλμα της φόρμας (αλλιώς μια νέα υποβολή θα έδινε PUZZLE_ALREADY_SOLVED).
    setActionError('')
    try {
      await refresh()
    } catch (err) {
      if (!denyIfNotMember(err)) {
        setActionError(`Η απάντηση καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
      }
    }
    return result
  }

  const closeEvidence = evidenceId => {
    setOpenEvidenceIds(prev => {
      const next = new Set(prev)
      next.delete(evidenceId)
      return next
    })
  }

  // Άνοιγμα στοιχείου: καλεί το POST /inspect. Το 409 ALREADY_REVEALED σημαίνει ότι το στοιχείο
  // είναι ήδη αποκαλυμμένο, άρα απλώς το ανοίγουμε. Σε 403 EVIDENCE_LOCKED (ή STAGE_LOCKED) το στοιχείο
  // ΔΕΝ ανοίγει, δείχνουμε μήνυμα και η οθόνη ξαναφορτώνεται από τον server. Σε NOT_A_MEMBER
  // αδειάζει όλη η οθόνη. Σε ολοκληρωμένη αποστολή δεν καλούμε το API (η μηχανή το απορρίπτει).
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
          await refresh()
        } catch (err) {
          if (!denyIfNotMember(err)) {
            setActionError(`Το στοιχείο άνοιξε, αλλά η οθόνη δεν ανανεώθηκε. ${err.message}`)
          }
        }
      }
    } catch (err) {
      if (denyIfNotMember(err)) return
      setActionError(err.message)
      if (LOCKED_CODES.includes(err.code)) {
        closeEvidence(evidenceId)
        await resync()
      }
    } finally {
      if (live()) setInspectingId(null)
    }
  }

  if (loading) return <p>Φόρτωση αποστολής...</p>
  if (pageError || !session) {
    return (
      <main>
        <p role="alert">{pageError}</p>
        <Link to="/teams">Πίσω στις ομάδες μου</Link>
      </main>
    )
  }

  const inJournalIds = new Set(entries.map(e => e.evidenceId))
  const evidenceTitles = Object.fromEntries(
    content.evidences.map(ev => [ev.evidenceId, ev.title]),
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