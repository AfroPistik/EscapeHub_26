import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { sessionsApi } from '../api/sessionsApi'
import { teamsApi } from '../api/teamsApi'
import MissionPage from './MissionPage'

vi.mock('../api/sessionsApi', () => ({
  sessionsApi: {
    getSession: vi.fn(),
    getRoutes: vi.fn(),
    getContent: vi.fn(),
    getJournal: vi.fn(),
    getCollaborativeStatus: vi.fn(),
    submitAnswer: vi.fn(),
    addJournalEntry: vi.fn(),
    combineJournalEntries: vi.fn(),
    inspectItem: vi.fn(),
  },
}))

vi.mock('../api/teamsApi', () => ({
  teamsApi: {
    getMembers: vi.fn(),
  },
}))

const BASE_SESSION = {
  id: 7,
  teamId: 3,
  missionId: 'villa-diodati',
  status: 'ACTIVE',
  progressPercent: 40,
  revealedEvidenceIds: ['book'],
  unlockedStageIds: ['stage-book'],
  solvedPuzzleIds: [],
}

const BASE_CONTENT = {
  stages: [
    {
      stageId: 'stage-book',
      title: 'Στάδιο Βιβλίου',
      puzzles: [
        {
          puzzleId: 'puzzle-collab-cipher-lock',
          puzzleType: 'collaborative',
          description: 'Συνεργατικός γρίφος',
          solved: false,
          locked: false,
          missingPrerequisiteIds: [],
        },
      ],
    },
  ],
  evidences: [
    { evidenceId: 'book', title: 'Το βιβλίο', content: 'Αρχικό στοιχείο' },
  ],
}

const WAITING = {
  puzzleId: 'puzzle-collab-cipher-lock',
  state: 'WAITING_FOR_PARTNER',
  totalParts: 2,
  contributedPartIds: ['PART_A'],
  myPartId: 'PART_A',
}
const SOLVED = { ...WAITING, state: 'SOLVED', contributedPartIds: ['PART_A', 'PART_B'] }

const renderMission = () =>
  render(
    <MemoryRouter initialEntries={['/sessions/7']}>
      <Routes>
        <Route path="/sessions/:id" element={<MissionPage />} />
      </Routes>
    </MemoryRouter>,
  )

describe('MissionPage collaborative waiting flow (#268)', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    teamsApi.getMembers.mockResolvedValue([{ userId: 10, username: 'maria' }])
    sessionsApi.getSession.mockResolvedValue(BASE_SESSION)
    sessionsApi.getRoutes.mockResolvedValue([])
    sessionsApi.getJournal.mockResolvedValue([])
    sessionsApi.getContent.mockResolvedValue(BASE_CONTENT)
    sessionsApi.getCollaborativeStatus.mockResolvedValue(WAITING)
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('δείχνει αναμονή (1/2) και μπλοκάρει δεύτερη συνεισφορά του ίδιου παίκτη', async () => {
    renderMission()
    const user = userEvent.setup()

    expect(await screen.findByText(/Περιμένει συνεργάτη \(1\/2 κομμάτια\)/i)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Απάντηση στον γρίφο puzzle-collab-cipher-lock/i }))
    await user.type(screen.getByRole('textbox', { name: 'Απάντηση' }), 'PART_A:1816')

    const submitBtn = screen.getByRole('button', { name: /Υποβολή/i })
    expect(submitBtn).toBeDisabled()
    expect(sessionsApi.submitAnswer).not.toHaveBeenCalled()
  })

  it('ενημερώνει μετά τη συνεισφορά και ανανεώνει χωρίς WebSockets όταν λυθεί ο γρίφος', async () => {
    let solvedOnServer = false

    const solvedSession = {
      ...BASE_SESSION,
      revealedEvidenceIds: ['book', 'evidence-crypt'],
      solvedPuzzleIds: ['puzzle-collab-cipher-lock'],
    }
    const solvedContent = {
      ...BASE_CONTENT,
      evidences: [
        ...BASE_CONTENT.evidences,
        { evidenceId: 'evidence-crypt', title: 'Η κρύπτη', content: 'Αποκαλύφθηκε!' },
      ],
    }

    sessionsApi.getSession.mockImplementation(async () => (solvedOnServer ? solvedSession : BASE_SESSION))
    sessionsApi.getContent.mockImplementation(async () => (solvedOnServer ? solvedContent : BASE_CONTENT))
    sessionsApi.getCollaborativeStatus.mockImplementation(async () =>
      solvedOnServer ? SOLVED : { ...WAITING, myPartId: null },
    )

    sessionsApi.submitAnswer.mockImplementation(async () => {
      solvedOnServer = true
      return solvedSession
    })

    renderMission()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /Απάντηση στον γρίφο puzzle-collab-cipher-lock/i }))
    await user.type(screen.getByRole('textbox', { name: 'Απάντηση' }), 'PART_B:MS')
    await user.click(screen.getByRole('button', { name: /Υποβολή/i }))

    expect(await screen.findByText(/Σωστή απάντηση!/i)).toBeInTheDocument()

    const refreshBtn = screen.queryByRole('button', { name: /Ανανέωση κατάστασης/i })
    if (refreshBtn) await user.click(refreshBtn)

    await waitFor(() => {
      expect(screen.getByText(/Ο γρίφος συνεργασίας λύθηκε!/i)).toBeInTheDocument()
      expect(screen.getByText('Η κρύπτη')).toBeInTheDocument()
    })
  })

  it('κάνει περιοδική ανανέωση χωρίς WebSockets όσο υπάρχει γρίφος σε αναμονή', async () => {
    vi.useFakeTimers()
    renderMission()

    await act(async () => {
      await Promise.resolve()
    })
    expect(screen.getByText(/Περιμένει συνεργάτη \(1\/2 κομμάτια\)/i)).toBeInTheDocument()

    const callsBefore = sessionsApi.getContent.mock.calls.length
    await act(async () => {
      await vi.advanceTimersByTimeAsync(10000)
    })

    expect(sessionsApi.getContent.mock.calls.length).toBeGreaterThan(callsBefore)
  })

  it('ο συνεργάτης που δεν έχει δώσει κομμάτι βλέπει ότι τον περιμένουν και μπορεί να απαντήσει', async () => {
    const partnerView = { ...WAITING, myPartId: null }
    sessionsApi.getCollaborativeStatus.mockResolvedValue(partnerView)
    renderMission()
    const user = userEvent.setup()

    expect(await screen.findByText(/Περιμένει τη δική σου συνεισφορά/i)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Απάντηση στον γρίφο puzzle-collab-cipher-lock/i }))
    await user.type(screen.getByRole('textbox', { name: 'Απάντηση' }), 'PART_B:MS')

    expect(screen.getByRole('button', { name: /Υποβολή/i })).toBeEnabled()
    expect(sessionsApi.getCollaborativeStatus).toHaveBeenCalledWith('7', 'puzzle-collab-cipher-lock')
  })
})