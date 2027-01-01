import express from 'express'

const app = express()
app.use(express.json())

const PORT = Number(process.env.MOCK_PORT || 3001)

const sessions = new Map([
    [
        7,
        {
            id: 7,
            teamId: 3,
            missionId: 'villa-diodati',
            status: 'ACTIVE',
            progressPercent: 40,
            revealedEvidenceIds: ['book', 'person'],
            unlockedStageIds: ['stage-book'],
            solvedPuzzleIds: ['book-prometheus'],
        },
    ],
])

const journals = new Map([
    [
        7,
        [
            { id: 1, sessionId: 7, evidenceId: 'book', addedByUserId: 10, createdAt: '2026-01-01T10:00:00Z' },
            { id: 2, sessionId: 7, evidenceId: 'person', addedByUserId: 11, createdAt: '2026-01-01T11:00:00Z' },
        ],
    ],
])

function requireAuth(req, res, next) {
    const auth = req.header('authorization')
    if (!auth) {
        return fail(res, 401, 'UNAUTHORIZED', 'Unauthorized')
    }
    return next()
}

function fail(res, status, code, message) {
    return res.status(status).json({ code, message })
}

app.get('/api/sessions/:id', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    return res.json(session)
})

app.get('/api/sessions/:id/journal', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    if (!sessions.has(id)) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    return res.json(journals.get(id) ?? [])
})

app.post('/api/sessions/:id/journal', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    if (session.status === 'COMPLETED') {
        return fail(res, 409, 'SESSION_NOT_ACTIVE', 'Session is completed')
    }
    const evidenceId = req.body?.evidenceId
    const list = journals.get(id) ?? []
    if (list.some(entry => entry.evidenceId === evidenceId)) {
        return fail(res, 409, 'EVIDENCE_ALREADY_IN_JOURNAL', 'Evidence already in journal')
    }
    const entry = {
        id: list.length + 1,
        sessionId: id,
        evidenceId,
        addedByUserId: 10,
        createdAt: new Date().toISOString(),
    }
    journals.set(id, [...list, entry])
    return res.status(201).json(entry)
})

app.post('/api/sessions/:id/journal/links', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    if (!sessions.has(id)) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    const { firstEvidenceId, secondEvidenceId } = req.body ?? {}
    const presentIds = new Set((journals.get(id) ?? []).map(entry => entry.evidenceId))
    if (!presentIds.has(firstEvidenceId) || !presentIds.has(secondEvidenceId) || firstEvidenceId === secondEvidenceId) {
        return fail(res, 422, 'INVALID_COMBINATION', 'Selected evidence cannot be linked')
    }
    return res.status(201).json({ newlyUnlockedStageIds: [] })
})

// Συνεργατικός γρίφος, με το σχήμα του πραγματικού API.
// Μετά τη δική σου συνεισφορά, ο «συνεργάτης» δίνει το άλλο κομμάτι σε 15 δευτερόλεπτα.
const COLLAB_ID = 'puzzle-collab-cipher-lock'
const PARTS = { 'PART_A:1816': 'PART_A', 'PART_B:MS': 'PART_B' }
const PARTNER_DELAY_MS = 15000
let collab = {
    puzzleId: COLLAB_ID,
    state: 'NOT_STARTED',
    totalParts: 2,
    contributedPartIds: [],
    myPartId: null,
}

function completeByPartner(sessionId) {
    const session = sessions.get(sessionId)
    collab = { ...collab, state: 'SOLVED', contributedPartIds: ['PART_A', 'PART_B'] }
    sessions.set(sessionId, {
        ...session,
        revealedEvidenceIds: [...session.revealedEvidenceIds, 'evidence-crypt'],
        solvedPuzzleIds: [...session.solvedPuzzleIds, COLLAB_ID],
    })
}

app.get('/api/sessions/:id/content', requireAuth, (req, res) => {
    const session = sessions.get(Number(req.params.id))
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    return res.json({
        stages: [{
            stageId: 'stage-book',
            title: 'Διαδρομή Βιβλίου',
            puzzles: [{
                puzzleId: COLLAB_ID,
                puzzleType: 'collaborative',
                description: 'Στείλτε PART_A:1816 ή PART_B:MS',
                solved: collab.state === 'SOLVED',
                locked: false,
                missingPrerequisiteIds: [],
            }],
        }],
        evidences: session.revealedEvidenceIds.map(evidenceId => ({ evidenceId, title: evidenceId, content: '' })),
    })
})

app.get('/api/sessions/:id/collaborative/:puzzleId', requireAuth, (req, res) => {
    if (!sessions.has(Number(req.params.id)) || req.params.puzzleId !== COLLAB_ID) {
        return fail(res, 404, 'NOT_FOUND', 'Collaborative puzzle not found')
    }
    return res.json(collab)
})

app.post('/api/sessions/:id/answers', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    const { puzzleId, answer } = req.body ?? {}
    if (!session || puzzleId !== COLLAB_ID) {
        return fail(res, 404, 'PUZZLE_NOT_FOUND', 'Puzzle not found')
    }
    if (collab.state === 'SOLVED') {
        return fail(res, 409, 'PUZZLE_ALREADY_SOLVED', 'Puzzle already solved')
    }
    const partId = PARTS[String(answer).trim()]
    if (!partId) {
        return fail(res, 422, 'INCORRECT_ANSWER', 'Incorrect answer')
    }
    if (collab.myPartId) {
        if (collab.myPartId !== partId) {
            return fail(res, 409, 'ALREADY_CONTRIBUTED', 'Already contributed')
        }
        return res.json(collab)
    }
    collab = { ...collab, state: 'WAITING_FOR_PARTNER', contributedPartIds: [partId], myPartId: partId }
    setTimeout(() => completeByPartner(id), PARTNER_DELAY_MS)
    return res.json(collab)
})

app.listen(PORT, () => {
    console.log(`Mock server listening on http://localhost:${PORT}`)
})