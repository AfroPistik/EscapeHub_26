// T1: διαδρομές, πρόοδος και στοιχεία της αποστολής.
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
          {routes.map(r => (
            <li key={r.stageId}>
              {r.title} — {r.solvedPuzzles}/{r.totalPuzzles} γρίφοι
              {r.completed ? ' ✓ ολοκληρώθηκε' : !r.unlocked ? ' (κλειδωμένη)' : ''}
            </li>
          ))}
        </ul>
      )}

      <h3>Στοιχεία ({session.revealedEvidenceIds.length})</h3>
      {session.revealedEvidenceIds.length === 0 ? (
        <p>Δεν έχει αποκαλυφθεί κανένα στοιχείο ακόμα.</p>
      ) : (
        <ul>
          {session.revealedEvidenceIds.map(evId => {
            const added = inJournalIds.has(evId)
            const busyAdd = addingId === evId
            const busyInspect = inspectingId === evId
            return (
              <li key={evId}>
                {evId}{' '}
                {onInspectItem && (
                  <>
                    <button
                      type="button"
                      onClick={() => onInspectItem(evId)}
                      disabled={readOnly || busyInspect || busyAdd}
                    >
                      {busyInspect ? 'Έλεγχος...' : 'Έλεγχος'}
                    </button>{' '}
                  </>
                )}
                <button
                  type="button"
                  onClick={() => onAddToJournal(evId)}
                  disabled={added || readOnly || busyAdd || busyInspect}
                >
                  {added ? 'Στο ημερολόγιο' : busyAdd ? 'Προσθήκη...' : 'Προσθήκη στο ημερολόγιο'}
                </button>
              </li>
            )
          })}
        </ul>
      )}

      <h3>Γρίφοι που λύθηκαν ({session.solvedPuzzleIds.length})</h3>
      {session.solvedPuzzleIds.length === 0 ? (
        <p>Δεν έχει λυθεί κανένας γρίφος ακόμα.</p>
      ) : (
        <ul>
          {session.solvedPuzzleIds.map(pid => <li key={pid}>{pid} ✓</li>)}
        </ul>
      )}
    </section>
  )
}