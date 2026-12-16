export default function RoutesPanel({
  routes,
  routesError,
  session,
  inJournalIds,
  onAddToJournal,
  onInspectItem,
  addingId,
  inspectingId,
  readOnly,
}) {
  const revealed = session.revealedEvidenceIds || []
  const solved = session.solvedPuzzleIds || []

  return (
    <section aria-labelledby="routes-title">
      <h2 id="routes-title">Πρόοδος και διαδρομές</h2>
      <p>
        Πρόοδος: <strong>{session.progressPercent}%</strong>{' '}
        <progress aria-label="Πρόοδος αποστολής" value={session.progressPercent} max={100} />
      </p>

      <h3>Διαδρομές</h3>
      {routesError && <p role="alert">{routesError}</p>}
      <ul>
        {routes.map(r => (
          <li key={r.stageId}>
            {r.title} — {r.solvedPuzzles}/{r.totalPuzzles} γρίφοι{' '}
            {r.completed
              ? '✓ ολοκληρώθηκε'
              : r.unlocked
                ? '(ξεκλείδωτη)'
                : '(κλειδωμένη)'}
          </li>
        ))}
      </ul>

      <h3>Στοιχεία ({revealed.length})</h3>
      {revealed.length === 0 ? (
        <p>Δεν έχουν αποκαλυφθεί στοιχεία ακόμα.</p>
      ) : (
        <ul>
          {revealed.map(evId => {
            const added = inJournalIds.has(evId)
            const busyAdd = addingId === evId
            const busyInspect = inspectingId === evId
            return (
              <li key={evId}>
                {evId}{' '}
                <button
                  type="button"
                  onClick={() => onInspectItem(evId)}
                  disabled={readOnly || busyInspect || busyAdd}
                >
                  {busyInspect ? 'Έλεγχος...' : 'Έλεγχος'}
                </button>{' '}
                <button
                  type="button"
                  onClick={() => onAddToJournal(evId)}
                  disabled={readOnly || added || busyAdd || busyInspect}
                >
                  {added ? 'Στο ημερολόγιο' : busyAdd ? 'Προσθήκη...' : 'Προσθήκη στο ημερολόγιο'}
                </button>
              </li>
            )
          })}
        </ul>
      )}

      <h3>Γρίφοι που λύθηκαν ({solved.length})</h3>
      {solved.length === 0 ? (
        <p>Δεν έχει λυθεί κάποιος γρίφος ακόμα.</p>
      ) : (
        <ul>
          {solved.map(pId => <li key={pId}>{pId} ✓</li>)}
        </ul>
      )}
    </section>
  )
}
