// T3: πάνελ ημερολογίου. Δείχνει τις καταχωρήσεις με τη σειρά που τις επιστρέφει το
// GET /api/sessions/{id}/journal (κατά χρόνο προσθήκης), χωρίς δεύτερη ταξινόμηση.
const formatTime = iso =>
  new Date(iso).toLocaleString('el-GR', { dateStyle: 'short', timeStyle: 'short' })

export default function JournalPanel({ entries, usernames, loading, error, onRefresh }) {
  return (
    <section aria-labelledby="journal-title">
      <h2 id="journal-title">Ημερολόγιο ({entries.length})</h2>
      <button type="button" onClick={onRefresh} disabled={loading}>Ανανέωση</button>

      {error && <p role="alert">{error}</p>}
      {loading && <p>Φόρτωση ημερολογίου...</p>}

      {!loading && !error && entries.length === 0 && (
        <p>Το ημερολόγιο είναι κενό. Πρόσθεσε ένα στοιχείο από τη λίστα.</p>
      )}

      {entries.length > 0 && (
        <ol>
          {entries.map(e => (
            <li key={e.id}>
              <strong>{e.evidenceId}</strong> — προστέθηκε από{' '}
              {usernames[e.addedByUserId] || 'άγνωστο μέλος'}, {formatTime(e.createdAt)}
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}