// E15-S3: άνοιγμα στοιχείων. Το περιεχόμενο φτάνει από το backend μόνο για αποκαλυμμένα στοιχεία,
// και εδώ φαίνεται αφού ο παίκτης πατήσει «Άνοιγμα» (που καλεί το POST /api/sessions/{id}/inspect).
export default function EvidencePanel({ evidences, openIds, inspectingId, onOpen, onClose }) {
  return (
    <section aria-labelledby="evidence-title">
      <h2 id="evidence-title">Στοιχεία προς εξέταση</h2>

      {evidences.length === 0 ? (
        <p>Δεν υπάρχει στοιχείο που να μπορείς να ανοίξεις ακόμα.</p>
      ) : (
        <ul>
          {evidences.map(ev => {
            const open = openIds.has(ev.evidenceId)
            return (
              <li key={ev.evidenceId}>
                <strong>{ev.title}</strong>{' '}
                {open ? (
                  <button type="button" onClick={() => onClose(ev.evidenceId)}>Κλείσιμο</button>
                ) : (
                  <button
                    type="button"
                    onClick={() => onOpen(ev.evidenceId)}
                    disabled={inspectingId === ev.evidenceId}
                    aria-label={`Άνοιγμα στοιχείου ${ev.title}`}
                  >
                    {inspectingId === ev.evidenceId ? 'Άνοιγμα...' : 'Άνοιγμα'}
                  </button>
                )}
                {open && <p>{ev.content || 'Δεν υπάρχει κείμενο για αυτό το στοιχείο.'}</p>}
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}