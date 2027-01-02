// E15-S3: γρίφοι ανά ξεκλείδωτη διαδρομή. Ένας γρίφος με προαπαιτούμενο που δεν έχει λυθεί
// εμφανίζεται ως κλειδωμένος (χωρίς περιγραφή και χωρίς κουμπί απάντησης).
import { buildPuzzleLabels } from '../puzzleLabels'
export default function PuzzlesPanel({ stages, error, onSelectPuzzle, readOnly = false }) {
      const labels = buildPuzzleLabels(stages)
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
                            {stage.puzzles.map((p, i) => (
                              <li key={p.puzzleId}>
                                {p.solved ? (
                                  <span>Γρίφος {i + 1} ✓ λύθηκε</span>
                                ) : p.locked ? (
                                  <span>
                                    Γρίφος {i + 1} (κλειδωμένος) — λύσε πρώτα:{' '}
                                    {p.missingPrerequisiteIds.map(x => labels[x] ?? x).join(', ')}
                                  </span>
                                ) : (
                                  <>
                                    <span>Γρίφος {i + 1} — {p.description}</span>{' '}
                                    <button
                                      type="button"
                                      onClick={() => onSelectPuzzle(p.puzzleId)}
                                      disabled={readOnly}
                                      aria-label={`Απάντηση: ${labels[p.puzzleId]}`}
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