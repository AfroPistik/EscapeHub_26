import { useEffect, useState } from 'react'

// Το 200 του /answers σημαίνει και «σωστό ενδιάμεσο βήμα», όχι μόνο λυμένο γρίφο.
function successMessage(result) {
  if (result?.totalSteps) return `Σωστό βήμα ${result.completedSteps}/${result.totalSteps}.`
  if (result?.state === 'WAITING_FOR_PARTNER') return 'Το κομμάτι καταχωρήθηκε. Περιμένουμε συνεργάτη.'
  return 'Σωστή απάντηση!'
}

// T2: φόρμα απάντησης γρίφου. Τα σφάλματα API εμφανίζονται ως φιλικά μηνύματα (T4).
export default function AnswerForm({ onSubmit, disabled = false, selectedPuzzleId = '' }) {
  const [puzzleId, setPuzzleId] = useState(selectedPuzzleId)
  const [answer, setAnswer] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [busy, setBusy] = useState(false)

  // Όταν ο παίκτης πατά «Απάντηση» σε έναν γρίφο, ο κωδικός του μπαίνει στη φόρμα.
  useEffect(() => {
    if (selectedPuzzleId) setPuzzleId(selectedPuzzleId)
  }, [selectedPuzzleId])

  const submit = async e => {
    e.preventDefault()
    setError('')
    setSuccess('')
    if (!puzzleId.trim() || !answer.trim()) {
      return setError('Συμπλήρωσε τον κωδικό γρίφου και την απάντηση.')
    }
    setBusy(true)
    try {
      const result = await onSubmit(puzzleId.trim(), answer.trim())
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
          <label htmlFor="puzzle-id">Κωδικός γρίφου</label>{' '}
          <input id="puzzle-id" value={puzzleId} onChange={e => setPuzzleId(e.target.value)} disabled={busy || disabled} />
        </div>
        <div>
          <label htmlFor="puzzle-answer">Απάντηση</label>{' '}
          <input id="puzzle-answer" value={answer} onChange={e => setAnswer(e.target.value)} disabled={busy || disabled} />
        </div>
        {error && <p role="alert">{error}</p>}
        {success && <p role="status">{success}</p>}
        <button type="submit" disabled={busy || disabled}>{busy ? 'Έλεγχος...' : 'Υποβολή'}</button>
      </form>
    </section>
  )
}