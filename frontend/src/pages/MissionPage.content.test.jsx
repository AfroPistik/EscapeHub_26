import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { missionsApi } from '../api/missionsApi'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import MissionPage from './MissionPage'

vi.mock('../api/sessionsApi', () => ({
  sessionsApi: {
    getSession: vi.fn(),
    getRoutes: vi.fn(),
    getJournal: vi.fn(),
    addJournalEntry: vi.fn(),
    submitAnswer: vi.fn(),
    getContent: vi.fn(),
    inspectItem: vi.fn(),
  },
}))
vi.mock('../api/missionsApi', () => ({ missionsApi: { getMissions: vi.fn() } }))
vi.mock('../api/teamsApi', () => ({ teamsApi: { getMembers: vi.fn() } }))

const SESSION = {
  id: 7, teamId: 3, missionId: 'villa-diodati', status: 'ACTIVE', progressPercent: 0,
  revealedEvidenceIds: ['ev-portrait'], unlockedStageIds: ['stage-portrait'], solvedPuzzleIds: [],
}
const ROUTES = [
  { stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου', unlocked: true, completed: false, solvedPuzzles: 0, totalPuzzles: 2 },
]
// Το portrait-spouse έχει προαπαιτούμενο το portrait-identify, που δεν έχει λυθεί ακόμα.
const CONTENT = {
  stages: [{
    stageId: 'stage-portrait',
    title: 'Διαδρομή Πορτρέτου',
    puzzles: [
      { puzzleId: 'portrait-identify', description: 'Ποια είναι η γυναίκα του πορτρέτου;', solved: false, locked: false, missingPrerequisiteIds: [] },
      { puzzleId: 'portrait-spouse', description: null, solved: false, locked: true, missingPrerequisiteIds: ['portrait-identify'] },
    ],
  }],
  evidences: [{ evidenceId: 'ev-portrait', title: 'Πορτρέτο', content: 'Πορτρέτο μιας νεαρής συγγραφέα.' }],
}
// Μετά τη σωστή απάντηση: ο πρώτος γρίφος λύθηκε και ο δεύτερος ξεκλείδωσε.
const CONTENT_AFTER = {
  stages: [{
    stageId: 'stage-portrait',
    title: 'Διαδρομή Πορτρέτου',
    puzzles: [
      { puzzleId: 'portrait-identify', description: 'Ποια είναι η γυναίκα του πορτρέτου;', solved: true, locked: false, missingPrerequisiteIds: [] },
      { puzzleId: 'portrait-spouse', description: 'Ποιος ήταν ο σύζυγός της;', solved: false, locked: false, missingPrerequisiteIds: [] },
    ],
  }],
  evidences: CONTENT.evidences,
}

const renderPage = () => render(
  <MemoryRouter initialEntries={['/sessions/7']}>
    <Routes><Route path="/sessions/:id" element={<MissionPage />} /></Routes>
  </MemoryRouter>,
)

describe('MissionPage: γρίφοι ανά διαδρομή και άνοιγμα στοιχείων', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    sessionsApi.getSession.mockResolvedValue(SESSION)
    sessionsApi.getRoutes.mockResolvedValue(ROUTES)
    sessionsApi.getJournal.mockResolvedValue([])
    sessionsApi.getContent.mockResolvedValue(CONTENT)
    teamsApi.getMembers.mockResolvedValue([])
    missionsApi.getMissions.mockResolvedValue([{ id: 'villa-diodati', title: 'Villa Diodati' }])
  })

  it('δείχνει ονόματα για την αποστολή και τα στοιχεία', async () => {
    renderPage()
    expect(await screen.findByRole('heading', { name: 'Αποστολή: Villa Diodati' })).toBeInTheDocument()
    expect(screen.getAllByText('Πορτρέτο').length).toBeGreaterThan(0)
    expect(screen.queryByText('ev-portrait')).not.toBeInTheDocument()
  })

  it('δείχνει τους γρίφους κάθε ξεκλείδωτης διαδρομής', async () => {
    renderPage()
    const panel = (await screen.findByRole('heading', { name: 'Γρίφοι ανά διαδρομή' })).closest('section')
    expect(within(panel).getByRole('heading', { name: 'Διαδρομή Πορτρέτου' })).toBeInTheDocument()
    expect(within(panel).getByText(/Ποια είναι η γυναίκα του πορτρέτου;/)).toBeInTheDocument()
  })

  it('γρίφος με προαπαιτούμενο που δεν έχει λυθεί εμφανίζεται κλειδωμένος, χωρίς κουμπί απάντησης', async () => {
    renderPage()
    const panel = (await screen.findByRole('heading', { name: 'Γρίφοι ανά διαδρομή' })).closest('section')
    expect(within(panel).getByText(/Γρίφος 2 \(κλειδωμένος\) — λύσε πρώτα: Διαδρομή Πορτρέτου – Γρίφος 1/)).toBeInTheDocument()
    expect(within(panel).queryByRole('button', { name: 'Απάντηση: Διαδρομή Πορτρέτου – Γρίφος 2' })).not.toBeInTheDocument()
    expect(within(panel).getByRole('button', { name: 'Απάντηση: Διαδρομή Πορτρέτου – Γρίφος 1' })).toBeInTheDocument()
  })

  it('το κουμπί «Απάντηση» βάζει τον κωδικό του γρίφου στη φόρμα', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Απάντηση: Διαδρομή Πορτρέτου – Γρίφος 1' }))
    expect(screen.getByLabelText('Γρίφος')).toHaveValue('portrait-identify')
  })

  it('κλειδωμένο στάδιο (403 STAGE_LOCKED) στην υποβολή δείχνει το μήνυμα κλειδώματος', async () => {
    sessionsApi.submitAnswer.mockRejectedValue(
      new ApiError(403, { code: 'STAGE_LOCKED', message: 'Puzzle stage is locked' }))
    renderPage()
    const user = userEvent.setup()
    await user.selectOptions(await screen.findByLabelText('Γρίφος'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'x')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Αυτό το στάδιο είναι ακόμα κλειδωμένο.'))
  })

  it('μετά από σωστή απάντηση ανανεώνονται οι γρίφοι και ξεκλειδώνει ο επόμενος', async () => {
    sessionsApi.submitAnswer.mockResolvedValue({})
    sessionsApi.getContent.mockResolvedValueOnce(CONTENT).mockResolvedValue(CONTENT_AFTER)
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Απάντηση: Διαδρομή Πορτρέτου – Γρίφος 1' }))
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary Shelley')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByText(/Ποιος ήταν ο σύζυγός της;/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Απάντηση: Διαδρομή Πορτρέτου – Γρίφος 2' })).toBeInTheDocument()
    expect(screen.queryByText(/\(κλειδωμένος\)/)).not.toBeInTheDocument()
  })

  it('το περιεχόμενο του στοιχείου δεν φαίνεται πριν το ανοίξεις', async () => {
    renderPage()
    await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' })
    expect(screen.queryByText('Πορτρέτο μιας νεαρής συγγραφέα.')).not.toBeInTheDocument()
  })

  it('το άνοιγμα στοιχείου καλεί το inspect και δείχνει το περιεχόμενο', async () => {
    sessionsApi.inspectItem.mockResolvedValue({})
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    expect(await screen.findByText('Πορτρέτο μιας νεαρής συγγραφέα.')).toBeInTheDocument()
    expect(sessionsApi.inspectItem).toHaveBeenCalledWith('7', 'ev-portrait')
  })

  it('στοιχείο που είναι ήδη αποκαλυμμένο (409 ALREADY_REVEALED) ανοίγει κανονικά', async () => {
    sessionsApi.inspectItem.mockRejectedValue(
      new ApiError(409, { code: 'ALREADY_REVEALED', message: 'Evidence is already revealed' }))
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    expect(await screen.findByText('Πορτρέτο μιας νεαρής συγγραφέα.')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('κλειδωμένο στοιχείο (403 EVIDENCE_LOCKED) δείχνει μήνυμα και δεν ανοίγει', async () => {
    sessionsApi.inspectItem.mockRejectedValue(
      new ApiError(403, { code: 'EVIDENCE_LOCKED', message: 'Evidence is locked' }))
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Αυτό το στοιχείο είναι ακόμα κλειδωμένο.'))
    expect(screen.queryByText('Πορτρέτο μιας νεαρής συγγραφέα.')).not.toBeInTheDocument()
  })

  it('σε ολοκληρωμένη αποστολή το στοιχείο ανοίγει χωρίς κλήση inspect', async () => {
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, status: 'COMPLETED' })
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))
    expect(await screen.findByText('Πορτρέτο μιας νεαρής συγγραφέα.')).toBeInTheDocument()
    expect(sessionsApi.inspectItem).not.toHaveBeenCalled()
  })

  it('αν αποτύχει μόνο το περιεχόμενο, μένουν τα υπόλοιπα πάνελ και το μήνυμα φαίνεται στο πάνελ των γρίφων', async () => {
    sessionsApi.getContent.mockRejectedValue(new ApiError(503, null))
    renderPage()
    const panel = (await screen.findByRole('heading', { name: 'Γρίφοι ανά διαδρομή' })).closest('section')
    await waitFor(() => expect(within(panel).getByRole('alert')).toBeInTheDocument())
    expect(screen.getByRole('heading', { name: 'Πρόοδος και διαδρομές' })).toBeInTheDocument()
  })
})