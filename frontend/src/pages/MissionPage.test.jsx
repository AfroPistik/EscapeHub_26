import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import MissionPage from './MissionPage'

vi.mock('../api/sessionsApi', () => ({
  sessionsApi: {
    getSession: vi.fn(),
    getRoutes: vi.fn(),
    getJournal: vi.fn(),
    addJournalEntry: vi.fn(),
    inspectItem: vi.fn(),
    submitAnswer: vi.fn(),
  },
}))
vi.mock('../api/teamsApi', () => ({ teamsApi: { getMembers: vi.fn() } }))

const SESSION = {
  id: 7, teamId: 3, missionId: 'villa-diodati', status: 'ACTIVE', progressPercent: 40,
  revealedEvidenceIds: ['book', 'person'], unlockedStageIds: ['stage-book'], solvedPuzzleIds: ['book-prometheus'],
}
const ROUTES = [
  { stageId: 'stage-book', title: 'Διαδρομή Βιβλίου', unlocked: true, completed: true, solvedPuzzles: 1, totalPuzzles: 1 },
  { stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου', unlocked: true, completed: false, solvedPuzzles: 0, totalPuzzles: 2 },
]
const JOURNAL = [
  { id: 1, sessionId: 7, evidenceId: 'book', addedByUserId: 10, createdAt: '2026-01-01T10:00:00Z' },
  { id: 2, sessionId: 7, evidenceId: 'person', addedByUserId: 11, createdAt: '2026-01-01T11:00:00Z' },
]

const renderPage = () => render(
  <MemoryRouter initialEntries={['/sessions/7']}>
    <Routes><Route path="/sessions/:id" element={<MissionPage />} /></Routes>
  </MemoryRouter>,
)

describe('MissionPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    sessionsApi.getSession.mockResolvedValue(SESSION)
    sessionsApi.getRoutes.mockResolvedValue(ROUTES)
    sessionsApi.getJournal.mockResolvedValue(JOURNAL)
    teamsApi.getMembers.mockResolvedValue([{ userId: 10, username: 'maria' }, { userId: 11, username: 'nikos' }])
  })

  it('καλεί το inspectItem και ανανεώνει την οθόνη όταν ελέγχεται ένα στοιχείο', async () => {
    sessionsApi.inspectItem.mockResolvedValue({})
    renderPage()
    const user = userEvent.setup()
    const inspectButtons = await screen.findAllByRole('button', { name: 'Έλεγχος' })
    sessionsApi.getSession.mockResolvedValue({
      ...SESSION,
      revealedEvidenceIds: ['book', 'person', 'new-clue'],
    })
    await user.click(inspectButtons[0])
    expect(sessionsApi.inspectItem).toHaveBeenCalledWith('7', 'book')
    expect(await screen.findByText('new-clue')).toBeInTheDocument()
  })

  it('εμφανίζει φιλικό μήνυμα σφάλματος όταν η υποβολή απορρίπτεται με 403 ή 409', async () => {
    sessionsApi.submitAnswer.mockRejectedValueOnce(
      new ApiError(403, { code: 'STAGE_LOCKED', message: 'Stage locked' }),
    )
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'locked-puzzle')
    await user.type(screen.getByLabelText('Απάντηση'), 'test')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Αυτό το στάδιο είναι ακόμα κλειδωμένο.')

    sessionsApi.submitAnswer.mockRejectedValueOnce(
      new ApiError(409, { code: 'PUZZLE_ALREADY_SOLVED', message: 'Already solved' }),
    )
    await user.clear(screen.getByLabelText('Κωδικός γρίφου'))
    await user.type(screen.getByLabelText('Κωδικός γρίφου'), 'book-prometheus')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Αυτός ο γρίφος έχει ήδη λυθεί.')
  })

  it('το 404 της session δείχνει ελληνικό μήνυμα και όχι το αγγλικό του backend', async () => {
    sessionsApi.getSession.mockRejectedValue(
      new ApiError(404, { code: 'NOT_FOUND', message: 'Session not found' }))
    renderPage()
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Δεν βρέθηκε αυτό που ζήτησες.')
    expect(alert).not.toHaveTextContent('Session not found')
  })

  it('αν αποτύχει μόνο η ανανέωση μετά από σωστή απάντηση, η φόρμα δείχνει επιτυχία', async () => {
    sessionsApi.submitAnswer.mockResolvedValue({})
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary Shelley')
    sessionsApi.getSession.mockRejectedValue(new ApiError(500, { message: 'boom' }))
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByRole('status')).toHaveTextContent('Σωστή απάντηση!')
    expect(screen.getByRole('alert')).toHaveTextContent('Η απάντηση καταχωρήθηκε, αλλά η οθόνη δεν ανανεώθηκε.')
  })

  it('κλειδωμένη διαδρομή εμφανίζεται ως κλειδωμένη', async () => {
    sessionsApi.getRoutes.mockResolvedValue([
      { stageId: 'stage-final', title: 'Τελική Διαδρομή', unlocked: false, completed: false, solvedPuzzles: 0, totalPuzzles: 1 },
    ])
    renderPage()
    expect(await screen.findByText(/Τελική Διαδρομή — 0\/1 γρίφοι \(κλειδωμένη\)/)).toBeInTheDocument()
  })

  it('ολοκληρωμένη αποστολή: φόρμα και κουμπιά προσθήκης είναι απενεργοποιημένα', async () => {
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, status: 'COMPLETED', progressPercent: 100 })
    sessionsApi.getJournal.mockResolvedValue([])
    renderPage()
    expect(await screen.findByRole('status')).toHaveTextContent('Η αποστολή ολοκληρώθηκε.')
    expect(screen.getByLabelText('Κωδικός γρίφου')).toBeDisabled()
    expect(screen.getByLabelText('Απάντηση')).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Υποβολή' })).toBeDisabled()
    screen.getAllByRole('button', { name: 'Προσθήκη στο ημερολόγιο' }).forEach(b => expect(b).toBeDisabled())
  })

  it('εμφανίζει διαδρομές, στοιχεία, γρίφους και πρόοδο', async () => {
    renderPage()
    expect(await screen.findByText(/Διαδρομή Βιβλίου — 1\/1/)).toBeInTheDocument()
    expect(screen.getByText(/Διαδρομή Πορτρέτου — 0\/2/)).toBeInTheDocument()
    expect(screen.getByText('40%')).toBeInTheDocument()
    expect(screen.getByText(/book-prometheus/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Υποβολή' })).toBeInTheDocument()
  })

  it('το ημερολόγιο δείχνει τις καταχωρήσεις με τη σειρά του API και ποιος τις πρόσθεσε', async () => {
    renderPage()
    const journal = (await screen.findByRole('heading', { name: /Ημερολόγιο \(2\)/ })).closest('section')
    const items = within(journal).getAllByRole('listitem')
    expect(items[0]).toHaveTextContent('book')
    expect(items[0]).toHaveTextContent('maria')
    expect(items[1]).toHaveTextContent('person')
    expect(items[1]).toHaveTextContent('nikos')
  })

  it('η προσθήκη στοιχείου καλεί το API και ανανεώνει το ημερολόγιο', async () => {
    sessionsApi.getJournal.mockResolvedValueOnce([])
    sessionsApi.addJournalEntry.mockResolvedValue(JOURNAL[0])
    renderPage()
    const user = userEvent.setup()
    const addButtons = await screen.findAllByRole('button', { name: 'Προσθήκη στο ημερολόγιο' })
    sessionsApi.getJournal.mockResolvedValue(JOURNAL)
    await user.click(addButtons[0])
    expect(sessionsApi.addJournalEntry).toHaveBeenCalledWith('7', 'book')
    expect(await screen.findByRole('heading', { name: /Ημερολόγιο \(2\)/ })).toBeInTheDocument()
  })

  it('λάθος απάντηση (422) δείχνει φιλικό μήνυμα', async () => {
    sessionsApi.submitAnswer.mockRejectedValue(
      new ApiError(422, { code: 'INCORRECT_ANSWER', message: 'Incorrect answer' }))
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'x')
    await user.type(screen.getByLabelText('Απάντηση'), 'y')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Λάθος απάντηση. Δοκίμασε ξανά.'))
  })

  it('παλιά απάντηση για άλλη session δεν γράφει στην οθόνη μετά την αλλαγή id', async () => {
    let resolveOld
    sessionsApi.getSession.mockImplementation(id =>
      id === '7'
        ? new Promise(resolve => { resolveOld = () => resolve({ ...SESSION, missionId: 'old-mission' }) })
        : Promise.resolve({ ...SESSION, id: 8, missionId: 'new-mission' }))
    render(
      <MemoryRouter initialEntries={['/sessions/7']}>
        <Routes>
          <Route
            path="/sessions/:id"
            element={<><Link to="/sessions/8">άλλη</Link><MissionPage /></>}
          />
        </Routes>
      </MemoryRouter>,
    )
    const user = userEvent.setup()
    await user.click(screen.getByRole('link', { name: 'άλλη' }))
    expect(await screen.findByRole('heading', { name: 'Αποστολή: new-mission' })).toBeInTheDocument()
    resolveOld()
    await new Promise(resolve => setTimeout(resolve, 20))
    expect(screen.getByRole('heading', { name: 'Αποστολή: new-mission' })).toBeInTheDocument()
    expect(screen.queryByText(/old-mission/)).not.toBeInTheDocument()
  })
})
