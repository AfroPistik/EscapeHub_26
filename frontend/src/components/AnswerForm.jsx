import { useEffect, useState } from 'react'

// Το 200 του /answers σημαίνει και «σωστό ενδιάμεσο βήμα», όχι μόνο λυμένο γρίφο.
function successMessage(result) {
  if (result?.totalSteps) return `Σωστό βήμα ${result.completedSteps}/${result.totalSteps}.`
  if (result?.state === 'WAITING_FOR_PARTNER') return 'Το κομμάτι καταχωρήθηκε. Περιμένουμε συνεργάτη.'
  return 'Σωστή απάντηση!'
}

// T2: φόρμα απάντησης γρίφου. Τα σφάλματα API εμφανίζονται ως φιλικά μηνύματα (T4).
// Περιλαμβάνει και αποτροπή διπλής συνεισφοράς του ίδιου παίκτη σε συνεργατικό γρίφο.
export default function AnswerForm({
  onSubmit,
  disabled = false,
  selectedPuzzleId = '',
  collaborativeStatuses = {},
  options = null,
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

  // Με λίστα, ισχύει μόνο γρίφος που υπάρχει ακόμα σε αυτήν.
  const currentId = !options || options.some(o => o.id === puzzleId) ? puzzleId.trim() : ''
  const noOpenPuzzle = options?.length === 0

  const collaborativeStatus = collaborativeStatuses[currentId]
  const isSolved = collaborativeStatus?.state === 'SOLVED'
  const alreadyContributed = !isSolved && Boolean(collaborativeStatus?.myPartId)

  const submit = async e => {
    e.preventDefault()
    setError('')
    setSuccess('')
    if (isSolved) {
      return setError('Αυτός ο γρίφος έχει ήδη λυθεί.')
    }
    if (!currentId || !answer.trim()) {
      return setError('Συμπλήρωσε τον γρίφο και την απάντηση.')
    }
    if (alreadyContributed) {
      return setError('Έχεις ήδη δώσει το κομμάτι σου. Περίμενε συνεργάτη.')
    }
    setBusy(true)
    try {
      const result = await onSubmit(currentId, answer.trim())
      setSuccess(successMessage(result))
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
          {!options ? (
            <>
              <label htmlFor="puzzle-id">Κωδικός γρίφου</label>{' '}
              <input
                id="puzzle-id"
                value={puzzleId}
                onChange={e => setPuzzleId(e.target.value)}
                disabled={busy || disabled}
              />
            </>
          ) : noOpenPuzzle ? (
            <p>Δεν υπάρχει ανοιχτός γρίφος.</p>
          ) : (
            <>
              <label htmlFor="puzzle-id">Γρίφος</label>{' '}
              <select
                id="puzzle-id"
                value={currentId}
                onChange={e => setPuzzleId(e.target.value)}
                disabled={busy || disabled}
              >
                <option value="">-- Επίλεξε γρίφο --</option>
                {options.map(o => (
                  <option key={o.id} value={o.id}>{o.label}</option>
                ))}
              </select>
            </>
          )}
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
        <button type="submit" disabled={busy || disabled || isSolved || alreadyContributed || noOpenPuzzle}>
          {busy ? 'Έλεγχος...' : 'Υποβολή'}
        </button>
      </form>
    </section>
  )
}