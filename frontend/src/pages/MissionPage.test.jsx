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
    submitAnswer: vi.fn(),
    getContent: vi.fn(),
    inspectItem: vi.fn(),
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
const CONTENT = { stages: [], evidences: [] }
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
    sessionsApi.getContent.mockResolvedValue(CONTENT)
    teamsApi.getMembers.mockResolvedValue([{ userId: 10, username: 'maria' }, { userId: 11, username: 'nikos' }])
  })

describe('MissionPage: διορθώσεις review', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    sessionsApi.getSession.mockResolvedValue(SESSION)
    sessionsApi.getRoutes.mockResolvedValue(ROUTES)
    sessionsApi.getJournal.mockResolvedValue(JOURNAL)
    sessionsApi.getContent.mockResolvedValue(CONTENT)
    teamsApi.getMembers.mockResolvedValue([{ userId: 10, username: 'maria' }, { userId: 11, username: 'nikos' }])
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

  it('το ημερολόγιο δείχνει τις καταχωρήσεις όπως τις επέστρεψε το API, χωρίς δεύτερη ταξινόμηση', async () => {
    // Σειρά που δεν συμπίπτει ούτε με το id ούτε με το createdAt
    sessionsApi.getJournal.mockResolvedValue([
      { id: 5, sessionId: 7, evidenceId: 'person', addedByUserId: 11, createdAt: '2026-01-01T12:00:00Z' },
      { id: 2, sessionId: 7, evidenceId: 'book', addedByUserId: 10, createdAt: '2026-01-01T09:00:00Z' },
      { id: 9, sessionId: 7, evidenceId: 'ev-portrait', addedByUserId: 10, createdAt: '2026-01-01T10:00:00Z' },
    ])
    renderPage()
    const journal = (await screen.findByRole('heading', { name: /Ημερολόγιο \(3\)/ })).closest('section')
    const items = within(journal).getAllByRole('listitem')
    expect(items.map(li => li.querySelector('strong').textContent)).toEqual(['person', 'book', 'ev-portrait'])
  })

  it('στοιχείο που είναι ήδη στο ημερολόγιο έχει απενεργοποιημένο κουμπί «Στο ημερολόγιο»', async () => {
    renderPage() // τα book και person είναι και αποκαλυμμένα και στο ημερολόγιο
    const buttons = await screen.findAllByRole('button', { name: 'Στο ημερολόγιο' })
    expect(buttons).toHaveLength(2)
    buttons.forEach(b => expect(b).toBeDisabled())
    expect(screen.queryByRole('button', { name: 'Προσθήκη στο ημερολόγιο' })).not.toBeInTheDocument()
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

  it('άγνωστη κατάσταση δεν εμφανίζει «ολοκληρώθηκε»', async () => {
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, status: 'SOMETHING_NEW' })
    renderPage()
    await screen.findByRole('heading', { name: /Αποστολή:/ })
    expect(screen.queryByText('Η αποστολή ολοκληρώθηκε.')).not.toBeInTheDocument()
  })

  it('EVIDENCE_NOT_REVEALED (422) στην προσθήκη δείχνει φιλικό μήνυμα', async () => {
    sessionsApi.getJournal.mockResolvedValueOnce([])
    sessionsApi.addJournalEntry.mockRejectedValue(
      new ApiError(422, { code: 'EVIDENCE_NOT_REVEALED', message: "Το στοιχείο 'book' δεν έχει αποκαλυφθεί" }))
    renderPage()
    const user = userEvent.setup()
    await user.click((await screen.findAllByRole('button', { name: 'Προσθήκη στο ημερολόγιο' }))[0])
    expect(await screen.findByText('Αυτό το στοιχείο δεν έχει αποκαλυφθεί ακόμα.')).toBeInTheDocument()
  })

  it('αν αποτύχουν οι διαδρομές, μένουν τα υπόλοιπα πάνελ', async () => {
    sessionsApi.getRoutes.mockRejectedValue(new ApiError(500, { message: 'boom' }))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Προέκυψε πρόβλημα στον διακομιστή')
    expect(screen.getByRole('heading', { name: /Ημερολόγιο \(2\)/ })).toBeInTheDocument()
    expect(screen.getByText('40%')).toBeInTheDocument()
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

  it('κενό ημερολόγιο δείχνει μήνυμα', async () => {
    sessionsApi.getJournal.mockResolvedValue([])
    renderPage()
    expect(await screen.findByText(/Το ημερολόγιο είναι κενό/)).toBeInTheDocument()
  })

  it('μη μέλος (403) βλέπει φιλικό μήνυμα και όχι την οθόνη', async () => {
    sessionsApi.getSession.mockRejectedValue(
      new ApiError(403, { code: 'NOT_A_MEMBER', message: 'User is not a member of this team' }))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Δεν είσαι μέλος της ομάδας αυτής της αποστολής.')
    expect(screen.queryByText(/Ημερολόγιο/)).not.toBeInTheDocument()
  })

  it('σφάλμα του journal endpoint δεν χαλάει τα υπόλοιπα πάνελ', async () => {
    sessionsApi.getJournal.mockRejectedValue(new ApiError(500, { message: 'NullPointerException' }))
    renderPage()
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Προέκυψε πρόβλημα στον διακομιστή')
    expect(alert).not.toHaveTextContent('NullPointerException')
    expect(screen.getByText(/Διαδρομή Βιβλίου/)).toBeInTheDocument()
  })

  it('η προσθήκη στοιχείου καλεί το API και ανανεώνει το ημερολόγιο', async () => {
    sessionsApi.getJournal.mockResolvedValueOnce([])
    sessionsApi.addJournalEntry.mockResolvedValue(JOURNAL[0])
    renderPage()
    const user = userEvent.setup()
    const addButtons = await screen.findAllByRole('button', { name: 'Προσθήκη στο ημερολόγιο' })
    sessionsApi.getJournal.mockResolvedValue(JOURNAL)
    sessionsApi.getContent.mockResolvedValue(CONTENT)
    await user.click(addButtons[0])
    expect(sessionsApi.addJournalEntry).toHaveBeenCalledWith('7', 'book')
    expect(await screen.findByRole('heading', { name: /Ημερολόγιο \(2\)/ })).toBeInTheDocument()
  })

  it('διπλή προσθήκη (409) δείχνει φιλικό μήνυμα', async () => {
    sessionsApi.getJournal.mockResolvedValueOnce([])
    sessionsApi.addJournalEntry.mockRejectedValue(
      new ApiError(409, { code: 'EVIDENCE_ALREADY_IN_JOURNAL', message: "Το στοιχείο 'book' υπάρχει ήδη στο ημερολόγιο" }))
    renderPage()
    const user = userEvent.setup()
    await user.click((await screen.findAllByRole('button', { name: 'Προσθήκη στο ημερολόγιο' }))[0])
    expect(await screen.findByText('Το στοιχείο υπάρχει ήδη στο ημερολόγιο.')).toBeInTheDocument()
  })

  it('η σωστή απάντηση στέλνεται και η πρόοδος ανανεώνεται', async () => {
    sessionsApi.submitAnswer.mockResolvedValue({})
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary Shelley')
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, progressPercent: 60 })
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(sessionsApi.submitAnswer).toHaveBeenCalledWith('7', 'portrait-identify', 'Mary Shelley')
    expect(await screen.findByText('60%')).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('Σωστή απάντηση!')
  })

  it('η μπάρα προόδου ενημερώνεται μετά από σωστή απάντηση χωρίς ανανέωση σελίδας', async () => {
    sessionsApi.submitAnswer.mockResolvedValue({})
    renderPage()
    const user = userEvent.setup()
    expect(await screen.findByRole('progressbar')).toHaveAttribute('aria-valuenow', '40')
    await user.type(screen.getByLabelText('Κωδικός γρίφου'), 'portrait-identify')
    await user.type(screen.getByLabelText('Απάντηση'), 'Mary Shelley')
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, progressPercent: 60 })
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    await waitFor(() => expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '60'))
  })

  it('progressPercent null: ουδέτερη κατάσταση στην οθόνη, όχι «0%» ούτε σφάλμα', async () => {
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, progressPercent: null })
    renderPage()
    expect(await screen.findByText('Δεν είναι διαθέσιμη ακόμα')).toBeInTheDocument()
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    expect(screen.queryByText('0%')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('progressPercent 100: δείχνει ένδειξη ολοκλήρωσης στη μπάρα', async () => {
    sessionsApi.getSession.mockResolvedValue({ ...SESSION, status: 'COMPLETED', progressPercent: 100 })
    renderPage()
    expect(await screen.findByTestId('progress-complete')).toBeInTheDocument()
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '100')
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

  it('γρίφος με προαπαιτούμενο που δεν έχει λυθεί δείχνει το αντίστοιχο μήνυμα', async () => {
    sessionsApi.submitAnswer.mockRejectedValue(
      new ApiError(400, { code: 'PREREQUISITE_NOT_SOLVED', message: 'Prerequisite not solved' }))
    renderPage()
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Κωδικός γρίφου'), 'portrait-spouse')
    await user.type(screen.getByLabelText('Απάντηση'), 'Percy')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Πρώτα πρέπει να λυθεί ένας προηγούμενος γρίφος.'))
  })

  it('κενά πεδία δεν στέλνονται', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Συμπλήρωσε')
    expect(sessionsApi.submitAnswer).not.toHaveBeenCalled()
  })
})