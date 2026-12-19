// E15 / E2-S4 (#246): μπάρα προόδου αποστολής.
// percent: αριθμός 0–100 από το progressPercent του GET /api/sessions/{id}, ή null/undefined
// όταν δεν υπάρχει ακόμα ορισμός αποστολής (ουδέτερη κατάσταση, όχι «0%» ούτε σφάλμα).
export default function ProgressBar({ percent }) {
  // Κάθε τιμή που δεν είναι πεπερασμένος αριθμός (null, undefined, NaN, string) θεωρείται «άγνωστη».
  if (typeof percent !== 'number' || !Number.isFinite(percent)) {
    return (
      <p>
        Πρόοδος: <span>Δεν είναι διαθέσιμη ακόμα</span>
      </p>
    )
  }

  // Ακέραιο ποσοστό, φραγμένο στο 0–100, ώστε το aria-valuenow να μένει πάντα μέσα στα όρια.
  const value = Math.min(100, Math.max(0, Math.round(percent)))
  const done = value === 100

  return (
    <div>
      <p>
        Πρόοδος: <strong>{`${value}%`}</strong>
      </p>
      <div
        role="progressbar"
        aria-label="Πρόοδος αποστολής"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={value}
        aria-valuetext={`${value}%`}
        style={{ width: '100%', maxWidth: 400, height: 14, background: '#e5e5e5', borderRadius: 7, overflow: 'hidden' }}
      >
        <div
          data-testid="progress-fill"
          style={{
            width: `${value}%`,
            height: '100%',
            background: done ? '#2e7d32' : '#1976d2',
            transition: 'width 0.3s ease',
          }}
        />
      </div>
      {done && <p data-testid="progress-complete">✓ Η πρόοδος έφτασε στο 100%: η αποστολή ολοκληρώθηκε!</p>}
    </div>
  )
}