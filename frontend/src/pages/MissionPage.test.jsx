import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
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

  it('κενά πεδία δεν στέλνονται', async () => {
    renderPage()
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Υποβολή' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Συμπλήρωσε')
    expect(sessionsApi.submitAnswer).not.toHaveBeenCalled()
  })
})