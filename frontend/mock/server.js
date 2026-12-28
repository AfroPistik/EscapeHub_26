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

app.post('/api/sessions/:id/combine', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    if (session.status === 'COMPLETED') {
        return fail(res, 409, 'SESSION_NOT_ACTIVE', 'Session is completed')
    }

    const evidenceIds = Array.isArray(req.body?.evidenceIds) ? req.body.evidenceIds : []
    if (evidenceIds.length < 2 || !evidenceIds[0] || !evidenceIds[1] || evidenceIds[0] === evidenceIds[1]) {
        return fail(res, 422, 'INVALID_COMBINATION', 'Selected evidence cannot be combined')
    }

    const list = journals.get(id) ?? []
    const presentIds = new Set(list.map(entry => entry.evidenceId))
    if (!evidenceIds.every(evId => presentIds.has(evId))) {
        return fail(res, 403, 'INSUFFICIENT_EVIDENCE', 'Missing required evidence')
    }

    const nextUnlocked = Array.from(new Set([...session.unlockedStageIds, 'stage-final']))
    const updated = {
        ...session,
        unlockedStageIds: nextUnlocked,
    }
    sessions.set(id, updated)
    return res.json(updated)
})

app.listen(PORT, () => {
    console.log(`Mock server listening on http://localhost:${PORT}`)
})