// E10/E15 (#247): άμυνα στην πλευρά του client.
// Το backend στέλνει μόνο ό,τι έχει αποκαλυφθεί. Εδώ το ελέγχουμε και δεύτερη φορά,
// ώστε περιεχόμενο που δεν έχει αποκαλυφθεί να μην μπαίνει ποτέ στο state του React.
// Κρατάμε μόνο τα πεδία που χρειάζεται η οθόνη (λευκή λίστα).
//
// Προσοχή 1: αυτό προστατεύει το state και το DOM, όχι το δίκτυο. Ό,τι έφτασε στον browser φαίνεται
// στα devtools. Η πραγματική προστασία είναι το backend (έλεγχοι ξεκλειδώματος, #215).
// Προσοχή 2: λευκή λίστα σημαίνει ότι ένα ΝΕΟ πεδίο στο /content (π.χ. hint) δεν θα φτάσει στην οθόνη
// αν δεν προστεθεί εδώ και στα tests. Όποιος αλλάζει το contract του endpoint πρέπει να το θυμάται.

export const emptyContent = () => ({ stages: [], evidences: [] })

const asArray = value => (Array.isArray(value) ? value : [])

// Κλειδωμένος γρίφος: μόνο id και προαπαιτούμενα, ποτέ περιγραφή.
function sanitizePuzzle(p) {
    if (p.locked) {
        return {
            puzzleId: p.puzzleId,
            puzzleType: p.puzzleType,
            solved: false,
            locked: true,
            missingPrerequisiteIds: asArray(p.missingPrerequisiteIds),
        }
    }
    return {
        puzzleId: p.puzzleId,
        puzzleType: p.puzzleType,
        description: p.description,
        solved: Boolean(p.solved),
        locked: false,
        missingPrerequisiteIds: [],
    }
}

/**
 * @param raw     η απάντηση του GET /api/sessions/{id}/content
 * @param session η τρέχουσα session (revealedEvidenceIds, unlockedStageIds)
 */
export function sanitizeContent(raw, session) {
    if (!raw || typeof raw !== 'object') return emptyContent()

    const revealed = new Set(asArray(session?.revealedEvidenceIds))
    // Αν η session δεν στείλει λίστα σταδίων, δεν φιλτράρουμε στάδια (οι γρίφοι ελέγχονται ούτως ή άλλως).
    const unlocked = Array.isArray(session?.unlockedStageIds) ? new Set(session.unlockedStageIds) : null

    const stages = asArray(raw.stages)
        .filter(st => unlocked === null || unlocked.has(st.stageId))
        .map(st => ({
            stageId: st.stageId,
            title: st.title,
            puzzles: asArray(st.puzzles).map(sanitizePuzzle),
        }))

    const evidences = asArray(raw.evidences)
        .filter(ev => revealed.has(ev.evidenceId))
        .map(ev => ({ evidenceId: ev.evidenceId, title: ev.title, content: ev.content }))

    return { stages, evidences }
}