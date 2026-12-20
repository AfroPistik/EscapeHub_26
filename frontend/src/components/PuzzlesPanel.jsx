// E15-S3: γρίφοι ανά ξεκλείδωτη διαδρομή. Ένας γρίφος με προαπαιτούμενο που δεν έχει λυθεί
// εμφανίζεται ως κλειδωμένος (χωρίς περιγραφή και χωρίς κουμπί απάντησης).
export default function PuzzlesPanel({ stages, error, onSelectPuzzle, readOnly = false }) {
  return (
    <section aria-labelledby="puzzles-title">
      <h2 id="puzzles-title">Γρίφοι ανά διαδρομή</h2>

      {error ? (
        <p role="alert">{error}</p>
      ) : stages.length === 0 ? (
        <p>Δεν υπάρχουν ξεκλείδωτες διαδρομές.</p>
      ) : (
        stages.map(stage => (
          <div key={stage.stageId}>
            <h3>{stage.title}</h3>
            <ul>
              {stage.puzzles.map(p => (
                <li key={p.puzzleId}>
                  {p.solved ? (
                    <span>{p.puzzleId} ✓ λύθηκε</span>
                  ) : p.locked ? (
                    <span>
                      {p.puzzleId} (κλειδωμένος γρίφος) — λύσε πρώτα: {p.missingPrerequisiteIds.join(', ')}
                    </span>
                  ) : (
                    <>
                      <span>{p.puzzleId} — {p.description}</span>{' '}
                      <button
                        type="button"
                        onClick={() => onSelectPuzzle(p.puzzleId)}
                        disabled={readOnly}
                        aria-label={`Απάντηση στον γρίφο ${p.puzzleId}`}
                      >
                        Απάντηση
                      </button>
                    </>
                  )}
                </li>
              ))}
            </ul>
          </div>
        ))
      )}
    </section>
  )
}