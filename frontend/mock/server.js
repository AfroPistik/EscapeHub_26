const collaborativeStates = new Map([
    [
        '7:collab-diodati',
        {
            puzzleId: 'collab-diodati',
            state: 'WAITING_FOR_PARTNER',
            totalParts: 2,
            contributedPartIds: ['part-a'],
            myPartId: 'part-a',
            rewardEvidenceId: 'diary-fragment',
        },
    ],
])

function collabKey(sessionId, puzzleId) {
    return `${sessionId}:${puzzleId}`
}

app.get('/api/sessions/:id/collaborative/:puzzleId', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    if (!sessions.has(id)) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    const key = collabKey(id, req.params.puzzleId)
    const status = collaborativeStates.get(key)
    if (!status) {
        return fail(res, 404, 'NOT_FOUND', 'Collaborative puzzle not found')
    }
    return res.json(status)
})

app.get('/api/sessions/:id/content', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    const collab = Array.from(collaborativeStates.entries())
        .filter(([k]) => k.startsWith(`${id}:`))
        .map(([, v]) => v)

    return res.json({
        sessionId: id,
        revealedEvidenceIds: session.revealedEvidenceIds,
        solvedPuzzleIds: session.solvedPuzzleIds,
        collaborativePuzzles: collab,
    })
})

app.post('/api/sessions/:id/answers', requireAuth, (req, res) => {
    const id = Number(req.params.id)
    const session = sessions.get(id)
    if (!session) {
        return fail(res, 404, 'NOT_FOUND', 'Session not found')
    }
    if (session.status === 'COMPLETED') {
        return fail(res, 409, 'SESSION_NOT_ACTIVE', 'Session is completed')
    }

    const { puzzleId, answer } = req.body ?? {}
    const key = collabKey(id, puzzleId)
    const current = collaborativeStates.get(key)

    if (!current) {
        return res.json({ accepted: true, puzzleId, collaborativeStatus: null })
    }

    if (current.state === 'SOLVED') {
        return fail(res, 409, 'PUZZLE_ALREADY_SOLVED', 'Puzzle already solved')
    }

    const partId = String(answer || '').trim()
    if (!partId) {
        return fail(res, 422, 'VALIDATION_ERROR', 'Missing part id')
    }

    if (current.contributedPartIds.includes(partId)) {
        return fail(res, 409, 'DUPLICATE_CONTRIBUTION', 'Part already contributed')
    }

    const nextParts = [...current.contributedPartIds, partId]
    const solved = nextParts.length >= current.totalParts
    const nextStatus = {
        ...current,
        contributedPartIds: nextParts,
        myPartId: partId,
        state: solved ? 'SOLVED' : 'WAITING_FOR_PARTNER',
    }
    collaborativeStates.set(key, nextStatus)

    if (solved) {
        const nextRevealed = Array.from(
            new Set([...session.revealedEvidenceIds, current.rewardEvidenceId].filter(Boolean)),
        )
        const nextSolved = Array.from(new Set([...session.solvedPuzzleIds, puzzleId]))
        sessions.set(id, {
            ...session,
            revealedEvidenceIds: nextRevealed,
            solvedPuzzleIds: nextSolved,
        })
    }

    return res.json({
        accepted: true,
        puzzleId,
        solved,
        collaborativeStatus: nextStatus,
    })
})