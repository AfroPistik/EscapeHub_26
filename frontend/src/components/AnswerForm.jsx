import { useEffect, useState } from 'react'

// T2: φόρμα απάντησης γρίφου. Τα σφάλματα API εμφανίζονται ως φιλικά μηνύματα (T4).
// Περιλαμβάνει και αποτροπή διπλής συνεισφοράς του ίδιου κομματιού σε συνεργατικό γρίφο.
export default function AnswerForm({
  onSubmit,
  disabled = false,
  selectedPuzzleId = '',
  collaborativeStatus = null,
}) {
  const [puzzleId, setPuzzleId] = useState(selectedPuzzleId)
  const [answer, setAnswer] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [busy, setBusy] = useState(false)

  // Όταν ο παίκτης πατά «Απάντηση» σε έναν γρίφο, ο κωδικός του μπαίνει στη φόρμα.
  useEffect(() => {
    if (selectedPuzzleId) setPuzzleId(selectedPuzzleId)
  }, [selectedPuzzleId])

  const trimmedAnswer = answer.trim()
  const contributedPartIds = Array.isArray(collaborativeStatus?.contributedPartIds)
    ? collaborativeStatus.contributedPartIds
    : []
  const isSolved = collaborativeStatus?.state === 'SOLVED'
  const isDuplicatePart =
    collaborativeStatus?.state === 'WAITING_FOR_PARTNER' &&
    Boolean(trimmedAnswer) &&
    contributedPartIds.includes(trimmedAnswer)

  const submit = async e => {
    e.preventDefault()
    setError('')
    setSuccess('')
    if (isSolved) {
      return setError('Αυτός ο γρίφος έχει ήδη λυθεί.')
    }
    if (!puzzleId.trim() || !trimmedAnswer) {
      return setError('Συμπλήρωσε τον κωδικό γρίφου και την απάντηση.')
    }
    if (isDuplicatePart) {
      return setError('Έχεις ήδη καταχωρίσει αυτό το κομμάτι. Περίμενε συνεργάτη ή δώσε άλλο κομμάτι.')
    }
    setBusy(true)
    try {
      await onSubmit(puzzleId.trim(), trimmedAnswer)
      setSuccess('Σωστή απάντηση!')
      setAnswer('')
    } catch (err) {
      setError(err?.message || 'Κάτι πήγε στραβά. Δοκίμασε ξανά.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section aria-labelledby="answer-title">
      <h2 id="answer-title">Απάντηση γρίφου</h2>
      <form onSubmit={submit} noValidate>
        <div>
          <label htmlFor="puzzle-id">Κωδικός γρίφου</label>{' '}
          <input
            id="puzzle-id"
            value={puzzleId}
            onChange={e => setPuzzleId(e.target.value)}
            disabled={busy || disabled}
          />
        </div>
        <div>
          <label htmlFor="puzzle-answer">Απάντηση</label>{' '}
          <input
            id="puzzle-answer"
            value={answer}
            onChange={e => setAnswer(e.target.value)}
            disabled={busy || disabled || isSolved}
          />
        </div>
        {error && <p role="alert">{error}</p>}
        {success && <p role="status">{success}</p>}
        <button type="submit" disabled={busy || disabled || isSolved || isDuplicatePart}>
          {busy ? 'Έλεγχος...' : 'Υποβολή'}
        </button>
      </form>
    </section>
  )
}