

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

            const added = inJournalIds.has(evId)
            return (
              <li key={evId}>
                {evId}{' '}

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


    </section>
  )
}