import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import AnswerForm from '../components/AnswerForm'
import CollaborativeStatus from '../components/CollaborativeStatus'
import EvidencePanel from '../components/EvidencePanel'
import JournalPanel from '../components/JournalPanel'
import PuzzlesPanel from '../components/PuzzlesPanel'
import RoutesPanel from '../components/RoutesPanel'
import { emptyContent, sanitizeContent } from '../security/lockedContent'
import { missionsApi } from '../api/missionsApi'
import { buildPuzzleLabels } from '../puzzleLabels'

// Κωδικοί 403 που σημαίνουν «αυτό είναι ακόμα κλειδωμένο»: η οθόνη συγχρονίζεται με τον server.
const LOCKED_CODES = ['EVIDENCE_LOCKED', 'STAGE_LOCKED', 'PREREQUISITE_NOT_SOLVED']
// Στο ημερολόγιο, το EVIDENCE_NOT_REVEALED σημαίνει ότι η οθόνη έδειχνε στοιχείο που ο server δεν θεωρεί αποκαλυμμένο.
const JOURNAL_SYNC_CODES = [...LOCKED_CODES, 'EVIDENCE_NOT_REVEALED']
const COLLAB_POLL_INTERVAL_MS = 10000

// Το key κάνει κάθε αποστολή ξεχωριστό στιγμιότυπο: όταν αλλάζει το id δεν μένει
// κανένα state (ούτε περιεχόμενο) της προηγούμενης οθόνης.
export default function MissionPage() {
  const { id } = useParams()
  return <MissionScreen key={id} id={id} />
}

function MissionScreen({ id }) {
  const alive = useRef(true)
  const locked = useRef(false)
  useEffect(() => {
    alive.current = true
    return () => { alive.current = false }
  }, [])
  const live = useCallback(() => alive.current && !locked.current, [])

  const [session, setSession] = useState(null)
  const sessionRef = useRef(null)
  const [routes, setRoutes] = useState([])
  const [routesError, setRoutesError] = useState('')
  const [content, setContent] = useState(emptyContent)
  const [contentError, setContentError] = useState('')
  const [collabStatuses, setCollabStatuses] = useState({})
  const [collabError, setCollabError] = useState('')
  const [syncError, setSyncError] = useState('') // αποτυχημένη ανανέωση: σβήνει με την επόμενη επιτυχημένη
  const [refreshing, setRefreshing] = useState(false)
  const [openEvidenceIds, setOpenEvidenceIds] = useState(() => new Set())
  const [inspectingId, setInspectingId] = useState(null)
  const [selectedPuzzleId, setSelectedPuzzleId] = useState('')
  const [entries, setEntries] = useState([])
  const [usernames, setUsernames] = useState({})
  const [loading, setLoading] = useState(true)
  const [pageError, setPageError] = useState('')
  const [journalLoading, setJournalLoading] = useState(false)
  const [journalError, setJournalError] = useState('')
  const [actionError, setActionError] = useState('')
  const [addingId, setAddingId] = useState(null)
  const [combining, setCombining] = useState(false)

  const lockScreen = useCallback(message => {
    locked.current = true
    sessionRef.current = null
    setSession(null)
    setRoutes([])
    setRoutesError('')
    setContent(emptyContent())
    setContentError('')
    setCollabStatuses({})
    setCollabError('')
    setSyncError('')
    setOpenEvidenceIds(new Set())
    setSelectedPuzzleId('')
    setEntries([])
    setUsernames({})
    setJournalError('')
    setActionError('')
    setPageError(message)
    setLoading(false)
  }, [])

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
    setSyncError('')
    return s
  }, [id, live])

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

  // Το /content λέει ποιοι γρίφοι είναι συνεργατικοί. Η κατάστασή τους έρχεται από το status endpoint.
  const loadCollaborative = useCallback(async stages => {
    const ids = stages.flatMap(st => st.puzzles)
      .filter(p => p.puzzleType === 'collaborative' && !p.locked)
      .map(p => p.puzzleId)
    const results = await Promise.allSettled(ids.map(pid => sessionsApi.getCollaborativeStatus(id, pid)))
    if (!live()) return
    const failed = results.find(r => r.status === 'rejected')
    if (failed && denyIfNotMember(failed.reason)) return
    setCollabError(failed ? 'Η κατάσταση συνεργασίας δεν φορτώθηκε.' : '')
    setCollabStatuses(prev => {
      const next = { ...prev }
      results.forEach((r, i) => { if (r.status === 'fulfilled' && r.value) next[ids[i]] = r.value })
      return next
    })
  }, [id, live, denyIfNotMember])

  const loadContent = useCallback(async (s = sessionRef.current) => {
    try {
      const data = await sessionsApi.getContent(id)
      if (!live()) return
      const safe = sanitizeContent(data, s)
      setContent(safe)
      const ids = new Set(safe.evidences.map(e => e.evidenceId))
      setOpenEvidenceIds(prev => new Set([...prev].filter(x => ids.has(x))))
      setContentError('')
      await loadCollaborative(safe.stages)
    } catch (err) {
      if (denyIfNotMember(err)) return
      if (live()) setContentError(err.message)
    }
  }, [id, live, denyIfNotMember, loadCollaborative])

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

  const refresh = useCallback(async () => {
    const s = await loadSession()
    if (!s) return
    await Promise.all([loadRoutes(), loadContent(s)])
  }, [loadSession, loadRoutes, loadContent])

  const resync = useCallback(async () => {
    try {
      await refresh()
    } catch (err) {
      if (!denyIfNotMember(err)) setSyncError(`Η οθόνη δεν ανανεώθηκε. ${err.message}`)
    }
  }, [refresh, denyIfNotMember])

  // Χειροκίνητη ανανέωση: το κουμπί μένει ανενεργό όσο τρέχει.
  const refreshManually = async () => {
    setRefreshing(true)
    await resync()
    if (live()) setRefreshing(false)
  }

  useEffect(() => {
    let active = true
    setLoading(true)
    setPageError('')
    ;(async () => {
      try {
        const s = await loadSession()
        if (!active || !s) return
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
    const [missionTitle, setMissionTitle] = useState('')
    const missionId = session?.missionId
    useEffect(() => {
      if (!missionId) return
      let active = true
      Promise.resolve()
        .then(() => missionsApi.getMissions())
        .then(list => {
          const found = Array.isArray(list) && list.find(m => m.id === missionId)
          if (active && found) setMissionTitle(found.title)
        })
        .catch(() => {})
      return () => { active = false }
    }, [missionId])

  // Περιοδική ανανέωση χωρίς WebSockets όσο υπάρχει ανοιχτός συνεργατικός γρίφος.
  // Και πριν δώσει κανείς κομμάτι, ώστε ο συνεργάτης να βλέπει ότι τον περιμένουν.
  // Βασίζεται στο /content, ώστε να συνεχίζει και όταν αποτύχει το status endpoint.
  const hasOpenCollab = content.stages.some(st =>
    st.puzzles.some(p => p.puzzleType === 'collaborative' && !p.locked && !p.solved))
  useEffect(() => {
    if (completed || !hasOpenCollab) return
    const timer = setInterval(resync, COLLAB_POLL_INTERVAL_MS)
    return () => clearInterval(timer)
  }, [completed, hasOpenCollab, resync])

  const addToJournal = async evidenceId => {
    setActionError('')
    setAddingId(evidenceId)
    try {
      await sessionsApi.addJournalEntry(id, evidenceId)
      await loadJournal()
    } catch (err) {
      if (denyIfNotMember(err)) return
      setActionError(err.message)
      if (err.code === 'EVIDENCE_ALREADY_IN_JOURNAL') await loadJournal()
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
        const titles = newlyUnlocked.map(
          stageId => routes.find(r => r.stageId === stageId)?.title ?? stageId,
        )
        return `Επιτυχής σύνδεση! Ξεκλείδωσε: ${titles.join(', ')}.`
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
      if (!denyIfNotMember(err) && LOCKED_CODES.includes(err.code)) await resync()
      throw err
    }

    if (result?.state === 'WAITING_FOR_PARTNER') {
      setCollabStatuses(prev => ({ ...prev, [puzzleId]: result }))
    }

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
  const collabEntries = Object.entries(collabStatuses)
    const puzzleLabels = buildPuzzleLabels(content.stages)
    const answerOptions = content.stages
      .flatMap(st => st.puzzles)
      .filter(p => !p.solved && !p.locked)
      .map(p => ({ id: p.puzzleId, label: puzzleLabels[p.puzzleId] }))

  return (
    <main>
      <Link to={`/teams/${session.teamId}`}>← Πίσω στην ομάδα</Link>
      <h1>Αποστολή: {missionTitle || session.missionId}</h1>
      {completed && <p role="status">Η αποστολή ολοκληρώθηκε.</p>}
      {(syncError || actionError) && <p role="alert">{syncError || actionError}</p>}

      <RoutesPanel
        routes={routes}
        routesError={routesError}
        session={session}
        inJournalIds={inJournalIds}
        onAddToJournal={addToJournal}
        addingId={addingId}
        readOnly={completed}
        evidenceTitles={evidenceTitles}
        puzzleLabels={puzzleLabels}
      />
      <PuzzlesPanel
        stages={content.stages}
        error={contentError}
        onSelectPuzzle={setSelectedPuzzleId}
        readOnly={completed}
      />
      {collabError && (
        <div role="alert">
          <p>{collabError}</p>
          <button type="button" onClick={refreshManually} disabled={refreshing}>
            {refreshing ? 'Ανανέωση...' : 'Δοκίμασε ξανά'}
          </button>
        </div>
      )}
      {collabEntries.map(([puzzleId, status]) => (
        <CollaborativeStatus
          key={puzzleId}
          status={status}
          onRefresh={completed ? undefined : refreshManually}
          refreshing={refreshing}
        />
      ))}
      <EvidencePanel
        evidences={content.evidences}
        openIds={openEvidenceIds}
        inspectingId={inspectingId}
        onOpen={openEvidence}
        onClose={closeEvidence}
      />
      <AnswerForm
        onSubmit={submitAnswer}
        disabled={completed}
        selectedPuzzleId={selectedPuzzleId}
        collaborativeStatuses={collabStatuses}
        options={content.stages.length > 0 ? answerOptions : null}
      />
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