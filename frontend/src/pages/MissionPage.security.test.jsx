import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import MissionPage from './MissionPage'

// Το API client είναι mock: κανένα πραγματικό δίκτυο.
vi.mock('../api/sessionsApi', () => ({
  sessionsApi: {
    getSession: vi.fn(), getRoutes: vi.fn(), getJournal: vi.fn(), addJournalEntry: vi.fn(),
    submitAnswer: vi.fn(), getContent: vi.fn(), inspectItem: vi.fn(),
  },
}))
vi.mock('../api/teamsApi', () => ({ teamsApi: { getMembers: vi.fn() } }))

const SESSION = {
  id: 7, teamId: 3, missionId: 'villa-diodati', status: 'ACTIVE', progressPercent: 0,
  revealedEvidenceIds: ['ev-portrait'], unlockedStageIds: ['stage-portrait'], solvedPuzzleIds: [],
}
const ROUTES = [{ stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου', unlocked: true, completed: false, solvedPuzzles: 0, totalPuzzles: 2 }]
const CONTENT = {
  stages: [{
    stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου',
    puzzles: [
      { puzzleId: 'portrait-identify', description: 'Ποια είναι η γυναίκα του πορτρέτου;', solved: false, locked: false, missingPrerequisiteIds: [] },
    ],
  }],
  evidences: [{ evidenceId: 'ev-portrait', title: 'Πορτρέτο', content: 'Πορτρέτο μιας νεαρής συγγραφέα.' }],
}

const forbidden = (code, message = 'x') => new ApiError(403, { code, message })

const renderPage = () => render(
  <MemoryRouter initialEntries={['/sessions/7']}>
    <Routes><Route path="/sessions/:id" element={<MissionPage />} /></Routes>
  </MemoryRouter>,
)

beforeEach(() => {
  vi.resetAllMocks()
  localStorage.clear()
  sessionStorage.clear()
  sessionsApi.getSession.mockResolvedValue(SESSION)
  sessionsApi.getRoutes.mockResolvedValue(ROUTES)
  sessionsApi.getJournal.mockResolvedValue([])
  sessionsApi.getContent.mockResolvedValue(CONTENT)
  teamsApi.getMembers.mockResolvedValue([])
})

describe('403 NOT_A_MEMBER', () => {
  it('στο άνοιγμα της σελίδας δείχνει μήνυμα πρόσβασης και καμία οθόνη αποστολής', async () => {
    sessionsApi.getSession.mockRejectedValue(forbidden('NOT_A_MEMBER'))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Δεν είσαι μέλος της ομάδας αυτής της αποστολής.')
    expect(screen.queryByRole('heading', { name: /Αποστολή:/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Πρόοδος και διαδρομές' })).not.toBeInTheDocument()
    expect(sessionsApi.getContent).not.toHaveBeenCalled()
  })

  it('μέσα στη σελίδα (σε άνοιγμα στοιχείου) αδειάζει όλα τα δεδομένα της οθόνης', async () => {
    renderPage()
    const user = userEvent.setup()
    const button = await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' })
    expect(screen.getByText(/Ποια είναι η γυναίκα του πορτρέτου/)).toBeInTheDocument()
    // ο παίκτης αφαιρέθηκε από την ομάδα: το επόμενο αίτημα επιστρέφει NOT_A_MEMBER
    sessionsApi.inspectItem.mockRejectedValue(forbidden('NOT_A_MEMBER'))
    await user.click(button)

    expect(await screen.findByRole('alert')).toHaveTextContent('Δεν είσαι μέλος της ομάδας αυτής της αποστολής.')
    expect(screen.queryByText('Πορτρέτο μιας νεαρής συγγραφέα.')).not.toBeInTheDocument()
    expect(screen.queryByText(/Ποια είναι η γυναίκα του πορτρέτου/)).not.toBeInTheDocument()
    expect(screen.queryByText('Διαδρομή Πορτρέτου')).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: /Ημερολόγιο/ })).not.toBeInTheDocument()
  })

  it('σε υποβολή απάντησης αδειάζει την οθόνη', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary')
    sessionsApi.submitAnswer.mockRejectedValue(forbidden('NOT_A_MEMBER'))
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByText('Δεν είσαι μέλος της ομάδας αυτής της αποστολής.')).toBeInTheDocument()
    expect(screen.queryByLabelText('Κωδικός γρίφου')).not.toBeInTheDocument()
    expect(screen.queryByText(/Ποια είναι η γυναίκα του πορτρέτου/)).not.toBeInTheDocument()
  })

  it('όταν αλλάζει η αποστολή δεν μένουν δεδομένα της προηγούμενης', async () => {
    sessionsApi.getSession.mockImplementation(async id =>
      id === '8' ? Promise.reject(forbidden('NOT_A_MEMBER')) : SESSION)
    render(
      <MemoryRouter initialEntries={['/sessions/7']}>
        <Link to="/sessions/8">άλλη αποστολή</Link>
        <Routes><Route path="/sessions/:id" element={<MissionPage />} /></Routes>
      </MemoryRouter>,
    )
    expect(await screen.findByText(/Ποια είναι η γυναίκα του πορτρέτου/)).toBeInTheDocument()
    await userEvent.setup().click(screen.getByRole('link', { name: 'άλλη αποστολή' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Δεν είσαι μέλος')
    expect(screen.queryByText(/Ποια είναι η γυναίκα του πορτρέτου/)).not.toBeInTheDocument()
    expect(screen.queryByText('Πορτρέτο')).not.toBeInTheDocument()
  })
})

describe('περιεχόμενο που δεν έχει αποκαλυφθεί', () => {
  it('δεν φτάνει στην οθόνη ούτε αποθηκεύεται στον browser', async () => {
    sessionsApi.getContent.mockResolvedValue({
      stages: [
        { stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου', puzzles: [
          { puzzleId: 'portrait-identify', description: 'Ποια είναι η γυναίκα του πορτρέτου;', solved: false, locked: false, missingPrerequisiteIds: [] },
          { puzzleId: 'portrait-spouse', description: 'ΚΡΥΦΗ ΠΕΡΙΓΡΑΦΗ', solved: false, locked: true, missingPrerequisiteIds: ['portrait-identify'] },
        ] },
        { stageId: 'stage-final', title: 'ΚΡΥΦΟ ΣΤΑΔΙΟ', puzzles: [] },
      ],
      evidences: [
        { evidenceId: 'ev-portrait', title: 'Πορτρέτο', content: 'Ορατό κείμενο' },
        { evidenceId: 'ev-secret', title: 'ΚΡΥΦΟ ΣΤΟΙΧΕΙΟ', content: 'ΚΡΥΦΟ ΚΕΙΜΕΝΟ' },
      ],
    })
    const { container } = renderPage()
    await screen.findByText(/portrait-spouse \(κλειδωμένος γρίφος\)/)
    expect(container.textContent).not.toContain('ΚΡΥΦΗ ΠΕΡΙΓΡΑΦΗ')
    expect(container.textContent).not.toContain('ΚΡΥΦΟ ΣΤΑΔΙΟ')
    expect(container.textContent).not.toContain('ΚΡΥΦΟ ΣΤΟΙΧΕΙΟ')
    expect(container.textContent).not.toContain('ΚΡΥΦΟ ΚΕΙΜΕΝΟ')
    expect(localStorage.length).toBe(0)
    expect(sessionStorage.length).toBe(0)
  })
})

describe('EVIDENCE_LOCKED και STAGE_LOCKED', () => {
  it('EVIDENCE_LOCKED στο άνοιγμα: μήνυμα, το περιεχόμενο δεν ανοίγει και η οθόνη ξαναφορτώνεται', async () => {
    renderPage()
    const user = userEvent.setup()
    const button = await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' })
    // ο server λέει ότι το στοιχείο είναι κλειδωμένο και η ανανέωση δεν το περιλαμβάνει πια
    sessionsApi.inspectItem.mockRejectedValue(forbidden('EVIDENCE_LOCKED'))
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, revealedEvidenceIds: [] })
    sessionsApi.getContent.mockResolvedValue({ stages: CONTENT.stages, evidences: [] })
    await user.click(button)

    expect(await screen.findByRole('alert')).toHaveTextContent('Αυτό το στοιχείο είναι ακόμα κλειδωμένο.')
    expect(screen.queryByText('Πορτρέτο μιας νεαρής συγγραφέα.')).not.toBeInTheDocument()
    expect(await screen.findByText('Δεν υπάρχει στοιχείο που να μπορείς να ανοίξεις ακόμα.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' })).not.toBeInTheDocument()
    expect(sessionsApi.getSession).toHaveBeenCalledTimes(2) // πρώτη φόρτωση + συγχρονισμός
  })

  it('EVIDENCE_LOCKED: ανοιχτό στοιχείο που δεν υπάρχει πια στο περιεχόμενο κλείνει', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    expect(await screen.findByText('Πορτρέτο μιας νεαρής συγγραφέα.')).toBeInTheDocument()

    // επόμενη ενέργεια (δεύτερο στοιχείο) απορρίπτεται και ο server πλέον δεν στέλνει το πρώτο
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, revealedEvidenceIds: [] })
    sessionsApi.getContent.mockResolvedValue({ stages: CONTENT.stages, evidences: [] })
    sessionsApi.inspectItem.mockRejectedValue(forbidden('EVIDENCE_LOCKED'))
    await user.click(screen.getByRole('button', { name: 'Κλείσιμο' }))
    await user.click(screen.getByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    expect(await screen.findByText('Αυτό το στοιχείο είναι ακόμα κλειδωμένο.')).toBeInTheDocument()
    expect(screen.queryByText('Πορτρέτο μιας νεαρής συγγραφέα.')).not.toBeInTheDocument()
  })

  it('STAGE_LOCKED στην υποβολή: η φόρμα δείχνει μήνυμα και η λίστα γρίφων ξαναφορτώνεται', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary')
    sessionsApi.submitAnswer.mockRejectedValue(forbidden('STAGE_LOCKED'))
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, unlockedStageIds: [] })
    sessionsApi.getContent.mockResolvedValue({ stages: [], evidences: CONTENT.evidences })
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))

    expect(await screen.findByText('Αυτό το στάδιο είναι ακόμα κλειδωμένο.')).toBeInTheDocument()
    expect(await screen.findByText('Δεν υπάρχουν ξεκλείδωτες διαδρομές.')).toBeInTheDocument()
    expect(screen.queryByText(/Ποια είναι η γυναίκα του πορτρέτου/)).not.toBeInTheDocument()
    expect(screen.queryByText('Σωστή απάντηση!')).not.toBeInTheDocument()
  })
})