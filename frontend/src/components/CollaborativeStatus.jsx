// E6-S4 / E15: ένδειξη κατάστασης γρίφου συνεργασίας και ανανέωση χωρίς WebSockets.
export default function CollaborativeStatus({ status, onRefresh, refreshing = false }) {
  if (!status || status.state === 'NOT_STARTED' || status.state === 'SOLVED') return null

  const total = status.totalParts ?? 2
  const parts = Array.isArray(status.contributedPartIds) ? status.contributedPartIds : []
  const progress = `${parts.length}/${total} κομμάτια`

  return (
    <div role="status">
      <p>
        {status.myPartId
          ? `Το κομμάτι σου (${status.myPartId}) καταχωρίστηκε. Περιμένει συνεργάτη (${progress}).`
          : `Ένας συνεργάτης σου έδωσε κομμάτι (${progress}). Περιμένει τη δική σου συνεισφορά.`}
      </p>
      {onRefresh && (
        <button type="button" onClick={onRefresh} disabled={refreshing}>
          {refreshing ? 'Ανανέωση...' : 'Ανανέωση κατάστασης'}
        </button>
      )}
    </div>
  )
}