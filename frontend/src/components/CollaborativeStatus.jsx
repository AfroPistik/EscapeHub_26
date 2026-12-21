// E6-S4: ένδειξη κατάστασης γρίφου συνεργασίας. Παίρνει το αντικείμενο του
// GET /api/sessions/{id}/collaborative/{puzzleId} (ή της απάντησης του POST /answers).
export default function CollaborativeStatus({ status }) {
    if (!status || status.state === 'NOT_STARTED') return null
    if (status.state === 'SOLVED') return <p role="status">Ο γρίφος συνεργασίας λύθηκε!</p>

    const progress = `${status.contributedPartIds.length}/${status.totalParts} κομμάτια`
    return status.myPartId ? (
        <p role="status">Το κομμάτι σου ({status.myPartId}) καταχωρίστηκε. Περιμένει συνεργάτη ({progress}).</p>
    ) : (
        <p role="status">Ένας συνεργάτης σου έδωσε κομμάτι ({progress}). Περιμένει τη δική σου συνεισφορά.</p>
    )
}
