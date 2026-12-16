// Διαδρομές, στάδια, στοιχεία, έλεγχος αντικειμένων και πρόοδος της αποστολής.
export default function RoutesPanel({
  routes,
  routesError,
  session,
  inJournalIds,
  onAddToJournal,
  onInspectItem,
  addingId,
  inspectingId,
  readOnly = false,
}) {
  const percent = session.progressPercent
  const unlockedStages = new Set(session.unlockedStageIds || [])
  const revealedEvidence = session.revealedEvidenceIds || []
  const solvedPuzzles = session.solvedPuzzleIds || []
  const lockedPuzzles = session.lockedPuzzleIds || []

  return (
    <section aria-labelledby="routes-title">
      <h2 id="routes-title">Πρόοδος και διαδρομές</h2>

      <p>
        Πρόοδος: <strong>{percent == null ? '—' : `${percent}%`}</strong>{' '}
        {percent != null && <progress value={percent} max="100" aria-label="Πρόοδος αποστολής" />}
      </p>

      <h3>Διαδρομές</h3>
      {routesError ? (
        <p role="alert">{routesError}</p>
      ) : routes.length === 0 ? (
        <p>Δεν υπάρχουν διαδρομές.</p>
      ) : (
        <ul>
          {routes.map(r => {
            const isUnlocked = r.unlocked ?? unlockedStages.has(r.stageId)
            return (
              <li key={r.stageId}>
                {r.title} — {r.solvedPuzzles}/{r.totalPuzzles} γρίφοι
                {r.completed ? ' ✓ ολοκληρώθηκε' : !isUnlocked ? ' (κλειδωμένη)' : ' (ξεκλείδωτη)'}
              </li>
            )
          })}
        </ul>
      )}

      <h3>Στοιχεία ({revealedEvidence.length})</h3>
      {revealedEvidence.length === 0 ? (
        <p>Δεν έχει αποκαλυφθεί κανένα στοιχείο ακόμα.</p>
      ) : (
        <ul>
          {revealedEvidence.map(evId => {
            const added = inJournalIds.has(evId)
            return (
              <li key={evId}>
                {evId}{' '}
                {onInspectItem && (
                  <button
                    type="button"
                    onClick={() => onInspectItem(evId)}
                    disabled={readOnly || inspectingId === evId}
                  >
                    {inspectingId === evId ? 'Έλεγχος...' : 'Έλεγχος'}
                  </button>
                )}{' '}
                <button
                  type="button"
                  onClick={() => onAddToJournal(evId)}
                  disabled={added || readOnly || addingId === evId}
                >
                  {added ? 'Στο ημερολόγιο' : addingId === evId ? 'Προσθήκη...' : 'Προσθήκη στο ημερολόγιο'}
                </button>
              </li>
            )
          })}
        </ul>
      )}

      <h3>Γρίφοι που λύθηκαν ({solvedPuzzles.length})</h3>
      {solvedPuzzles.length === 0 ? (
        <p>Δεν έχει λυθεί κανένας γρίφος ακόμα.</p>
      ) : (
        <ul>
          {solvedPuzzles.map(pid => <li key={pid}>{pid} ✓</li>)}
        </ul>
      )}

      {lockedPuzzles.length > 0 && (
        <>
          <h3>Κλειδωμένοι γρίφοι (απαιτούν προαπαιτούμενα)</h3>
          <ul>
            {lockedPuzzles.map(pid => (
              <li key={pid}>
                {pid} — κλειδωμένος (απαιτούνται προαπαιτούμενα)
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}