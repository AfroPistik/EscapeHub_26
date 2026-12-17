import express from 'express'

const app = express()
app.use(express.json())

const users = []
let current = null // ένας "συνδεδεμένος" χρήστης αρκεί για το mock

const fail = (res, status, code, message, fieldErrors = {}) =>
    res.status(status).json({
        code,
        message,
        timestamp: new Date().toISOString(),
        fieldErrors,
    })

// Εγγραφή
app.post('/api/auth/register', (req, res) => {
    const { email = '', username = '', password = '' } = req.body

    const fieldErrors = {}
    if (!/^\S+@\S+\.\S+$/.test(email)) {
        fieldErrors.email = 'Μη έγκυρο email'
    }
    if (username.length < 3 || username.length > 30) {
        fieldErrors.username = 'Το username πρέπει να έχει 3–30 χαρακτήρες'
    }
    if (password.length < 8) {
        fieldErrors.password = 'Ο κωδικός πρέπει να έχει τουλάχιστον 8 χαρακτήρες'
    }
    if (Object.keys(fieldErrors).length) {
        return fail(res, 400, 'VALIDATION_ERROR', 'Μη έγκυρα δεδομένα', fieldErrors)
    }

    if (users.some(u => u.email.toLowerCase() === email.toLowerCase())) {
        return fail(res, 409, 'EMAIL_TAKEN', 'Το email χρησιμοποιείται ήδη')
    }
    if (users.some(u => u.username === username)) {
        return fail(res, 409, 'USERNAME_TAKEN', 'Το username χρησιμοποιείται ήδη')
    }

    const user = { id: users.length + 1, email, username, password }
    users.push(user)
    res.status(201).json({ id: user.id, email, username })
})

// Είσοδος
app.post('/api/auth/login', (req, res) => {
    const { email = '', password = '' } = req.body
    const user = users.find(
        u => u.email.toLowerCase() === email.toLowerCase() && u.password === password
    )
    if (!user) {
        return fail(res, 401, 'INVALID_CREDENTIALS', 'Λάθος email ή κωδικός')
    }
    current = user
    res.json({ id: user.id, email: user.email, username: user.username })
})

// Τρέχων χρήστης
app.get('/api/users/me', (req, res) => {
    if (!current) {
        return fail(res, 401, 'UNAUTHORIZED', 'Απαιτείται σύνδεση')
    }
    res.json({ id: current.id, email: current.email, username: current.username })
})

// Έξοδος
app.post('/api/auth/logout', (req, res) => {
    current = null
    res.status(204).end()
})

const teams = []
let nextTeamId = 1

const INVITE_CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'

function generateInviteCode(length = 8) {
  let code = ''
  for (let i = 0; i < length; i++) {
    const idx = Math.floor(Math.random() * INVITE_CODE_CHARS.length)
    code += INVITE_CODE_CHARS[idx]
  }
  return code
}

function requireAuth(req, res, next) {
  if (!current) {
    return fail(res, 401, 'UNAUTHORIZED', 'Απαιτείται σύνδεση')
  }
  next()
}

// Λίστα ομάδων του συνδεδεμένου χρήστη με ρόλο
app.get('/api/teams/mine', requireAuth, (req, res) => {
  const myTeams = teams
    .filter(t => t.members.some(m => m.userId === current.id))
    .map(t => {
      const membership = t.members.find(m => m.userId === current.id)
      return {
        id: t.id,
        name: t.name,
        role: membership.role,
      }
    })
  res.json(myTeams)
})

// Δημιουργία νέας ομάδας (3-50 χαρακτήρες)
app.post('/api/teams', requireAuth, (req, res) => {
  const rawName = typeof req.body?.name === 'string' ? req.body.name : ''
  const trimmedName = rawName.trim()

  const fieldErrors = {}
  if (trimmedName.length < 3 || trimmedName.length > 50) {
    fieldErrors.name = 'Το όνομα ομάδας πρέπει να είναι από 3 έως 50 χαρακτήρες'
    return fail(res, 400, 'VALIDATION_ERROR', 'Μη έγκυρα δεδομένα ομάδας', fieldErrors)
  }

  const inviteCode = generateInviteCode(8)
  const team = {
    id: nextTeamId++,
    name: trimmedName,
    inviteCode,
    createdAt: new Date().toISOString(),
    members: [
      {
        userId: current.id,
        username: current.username,
        role: 'OWNER',
        joinedAt: new Date().toISOString(),
      },
    ],
  }
  teams.push(team)

  res.status(201).json({
    id: team.id,
    name: team.name,
    inviteCode: team.inviteCode,
    createdAt: team.createdAt,
  })
})

// Λεπτομέρειες ομάδας
app.get('/api/teams/:id', requireAuth, (req, res) => {
  const teamId = Number(req.params.id)
  const team = teams.find(t => t.id === teamId)
  if (!team) {
    return fail(res, 404, 'TEAM_NOT_FOUND', 'Η ομάδα δεν βρέθηκε')
  }
  const membership = team.members.find(m => m.userId === current.id)
  if (!membership) {
    return fail(res, 403, 'NOT_A_MEMBER', 'Δεν είστε μέλος αυτής της ομάδας')
  }
  res.json({
    id: team.id,
    name: team.name,
    inviteCode: team.inviteCode,
    createdAt: team.createdAt,
  })
})
// ---- Αποστολή και ημερολόγιο (Ε15-S2) ----
// Η session 1 ανήκει στην ομάδα 1 (η πρώτη ομάδα που θα δημιουργήσεις).
// Όποιος δεν είναι μέλος της παίρνει 403, όπως στο πραγματικό backend.
const sessions = {
  1: {
    id: 1, teamId: 1, missionId: 'villa-diodati', status: 'ACTIVE',
    startedAt: new Date().toISOString(), completedAt: null, durationSeconds: null,
    revealedEvidenceIds: ['book', 'evidence-letter-1816', 'ev-portrait'],
    unlockedStageIds: ['stage-book', 'stage-letter', 'stage-portrait'],
    solvedPuzzleIds: ['book-prometheus'],
  },
}
const journals = { 1: [] }
let nextEntryId = 1
const PUZZLES = {
  'book-prometheus': 'frankenstein',
  'villa-diodati-lookup-1816': 'geneva',
  'portrait-identify': 'mary shelley',
  'portrait-spouse': 'percy bysshe shelley',
}

const percent = s => Math.round((s.solvedPuzzleIds.length / Object.keys(PUZZLES).length) * 100)
const details = s => ({ ...s, progressPercent: percent(s) })

function requireSession(req, res, next) {
  const s = sessions[Number(req.params.id)]
  if (!s) return fail(res, 404, 'NOT_FOUND', 'Session not found')
  const team = teams.find(t => t.id === s.teamId)
  if (!team || !team.members.some(m => m.userId === current.id)) {
    return fail(res, 403, 'NOT_A_MEMBER', 'User is not a member of this team')
  }
  req.session = s
  next()
}

app.get('/api/sessions/:id', requireAuth, requireSession, (req, res) => res.json(details(req.session)))

app.get('/api/sessions/:id/routes', requireAuth, requireSession, (req, res) => {
  const s = req.session
  const route = (stageId, title, ids) => {
    const solved = ids.filter(id => s.solvedPuzzleIds.includes(id)).length
    return { stageId, title, unlocked: s.unlockedStageIds.includes(stageId),
      completed: solved === ids.length, solvedPuzzles: solved, totalPuzzles: ids.length }
  }
  res.json([
    route('stage-book', 'Διαδρομή Βιβλίου', ['book-prometheus']),
    route('stage-letter', 'Διαδρομή Επιστολής', ['villa-diodati-lookup-1816']),
    route('stage-portrait', 'Διαδρομή Πορτρέτου', ['portrait-identify', 'portrait-spouse']),
  ])
})

app.get('/api/sessions/:id/journal', requireAuth, requireSession, (req, res) =>
  res.json(journals[req.session.id]))

app.post('/api/sessions/:id/journal', requireAuth, requireSession, (req, res) => {
  const s = req.session
    if (s.status !== 'ACTIVE') {
      return fail(res, 409, 'SESSION_NOT_ACTIVE', 'Η αποστολή δεν είναι ενεργή')
    }
  const evidenceId = (req.body?.evidenceId || '').trim()
  if (!s.revealedEvidenceIds.includes(evidenceId)) {
    return fail(res, 422, 'EVIDENCE_NOT_REVEALED', `Το στοιχείο '${evidenceId}' δεν έχει αποκαλυφθεί`)
  }
  if (journals[s.id].some(e => e.evidenceId === evidenceId)) {
    return fail(res, 409, 'EVIDENCE_ALREADY_IN_JOURNAL', `Το στοιχείο '${evidenceId}' υπάρχει ήδη`)
  }
  const entry = { id: nextEntryId++, sessionId: s.id, evidenceId, addedByUserId: current.id,
    createdAt: new Date().toISOString() }
  journals[s.id].push(entry)
  res.status(201).json(entry)
})

app.post('/api/sessions/:id/inspect', requireAuth, requireSession, (req, res) => {
  const s = req.session
  if (s.status !== 'ACTIVE') {
    return fail(res, 409, 'SESSION_NOT_ACTIVE', 'Η αποστολή δεν είναι ενεργή')
  }
  const itemId = (req.body?.itemId || '').trim()
  if (!itemId) {
    return fail(res, 400, 'VALIDATION_ERROR', 'Απαιτείται το itemId')
  }
  if (s.revealedEvidenceIds.includes(itemId)) {
    return fail(res, 409, 'ALREADY_REVEALED', `Το στοιχείο '${itemId}' έχει ήδη αποκαλυφθεί`)
  }
  s.revealedEvidenceIds.push(itemId)
  res.json(details(s))
})
app.post('/api/sessions/:id/answers', requireAuth, requireSession, (req, res) => {
  const s = req.session
  const { puzzleId = '', answer = '' } = req.body || {}
  if (s.status !== 'ACTIVE') return fail(res, 409, 'MISSION_NOT_ACTIVE', 'Mission not active')
  if (!(puzzleId in PUZZLES)) return fail(res, 404, 'PUZZLE_NOT_FOUND', 'Puzzle not found')
  if (s.solvedPuzzleIds.includes(puzzleId)) return fail(res, 409, 'PUZZLE_ALREADY_SOLVED', 'Already solved')
  if (answer.trim().toLowerCase() !== PUZZLES[puzzleId]) {
    return fail(res, 422, 'INCORRECT_ANSWER', 'Incorrect answer')
  }
s.solvedPuzzleIds.push(puzzleId)
if (s.solvedPuzzleIds.length === Object.keys(PUZZLES).length) {
  s.status = 'COMPLETED' // όλοι οι γρίφοι λυμένοι: η αποστολή ολοκληρώνεται
  s.completedAt = new Date().toISOString()
}
res.json(details(s))
})
// Μέλη ομάδας (το χρησιμοποιεί το πάνελ ημερολογίου για τα ονόματα)
app.get('/api/teams/:id/members', requireAuth, (req, res) => {
  const team = teams.find(t => t.id === Number(req.params.id))
  if (!team) return fail(res, 404, 'TEAM_NOT_FOUND', 'Η ομάδα δεν βρέθηκε')
  if (!team.members.some(m => m.userId === current.id)) {
    return fail(res, 403, 'NOT_A_MEMBER', 'Δεν είστε μέλος αυτής της ομάδας')
  }
  res.json(team.members)
})
app.listen(4010, () => console.log('Mock API στο http://localhost:4010'))
