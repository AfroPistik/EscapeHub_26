import { act, render, screen } from '@testing-library/react'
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

  const solvedSession = {
    ...BASE_SESSION,
    revealedEvidenceIds: ['book', 'evidence-crypt'],
    solvedPuzzleIds: ['puzzle-collab-cipher-lock'],
  }
  const solvedContent = {
    stages: [
      {
        ...BASE_CONTENT.stages[0],
        puzzles: [{ ...BASE_CONTENT.stages[0].puzzles[0], solved: true }],
      },
    ],
    evidences: [
      ...BASE_CONTENT.evidences,
      { evidenceId: 'evidence-crypt', title: 'Η κρύπτη', content: 'Αποκαλύφθηκε!' },
    ],
  }

  // Ο «server» της δοκιμής: όσο server.solved είναι false, ο γρίφος περιμένει.
  const fakeServer = (status = WAITING) => {
    const server = { solved: false }
    sessionsApi.getSession.mockImplementation(async () => (server.solved ? solvedSession : BASE_SESSION))
    sessionsApi.getContent.mockImplementation(async () => (server.solved ? solvedContent : BASE_CONTENT))
    sessionsApi.getCollaborativeStatus.mockImplementation(async () => (server.solved ? SOLVED : status))
    return server
  }

  const tick = (ms = 0) => act(async () => { await vi.advanceTimersByTimeAsync(ms) })

  it('μετά τη συνεισφορά του συνεργάτη η ένδειξη εξαφανίζεται και φαίνεται το στοιχείο', async () => {
    const server = fakeServer({ ...WAITING, myPartId: null })
    sessionsApi.submitAnswer.mockImplementation(async () => {
      server.solved = true
      return solvedSession
    })
    renderMission()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /Απάντηση στον γρίφο puzzle-collab-cipher-lock/i }))
    expect(screen.getByText(/Περιμένει τη δική σου συνεισφορά/i)).toBeInTheDocument()
    await user.type(screen.getByRole('textbox', { name: 'Απάντηση' }), 'PART_B:MS')
    await user.click(screen.getByRole('button', { name: /Υποβολή/i }))

    expect(await screen.findByText('Η κρύπτη')).toBeInTheDocument()
    expect(screen.queryByText(/Περιμένει/i)).not.toBeInTheDocument()
  })

  it('με το polling η ένδειξη αναμονής εξαφανίζεται όταν λυθεί ο γρίφος', async () => {
    vi.useFakeTimers()
    const server = fakeServer()
    renderMission()
    await tick()
    expect(screen.getByText(/Περιμένει συνεργάτη \(1\/2 κομμάτια\)/i)).toBeInTheDocument()

    server.solved = true
    await tick(10000)

    expect(screen.queryByText(/Περιμένει συνεργάτη/i)).not.toBeInTheDocument()
    expect(screen.getByText('Η κρύπτη')).toBeInTheDocument()
  })

  it('το μήνυμα αποτυχημένης ανανέωσης σβήνει με την επόμενη επιτυχημένη', async () => {
    vi.useFakeTimers()
    fakeServer()
    renderMission()
    await tick()

    sessionsApi.getSession.mockRejectedValueOnce(new Error('Δεν υπάρχει σύνδεση.'))
    await tick(10000)
    expect(screen.getByText(/Η οθόνη δεν ανανεώθηκε/i)).toBeInTheDocument()

    await tick(10000)
    expect(screen.queryByText(/Η οθόνη δεν ανανεώθηκε/i)).not.toBeInTheDocument()
  })

  it('αν αποτύχει το status endpoint, δείχνει μήνυμα με κουμπί και συνεχίζει το polling', async () => {
    vi.useFakeTimers()
    sessionsApi.getCollaborativeStatus.mockRejectedValueOnce(new Error('Δεν υπάρχει σύνδεση.'))
    renderMission()
    await tick()
    expect(screen.getByText(/Η κατάσταση συνεργασίας δεν φορτώθηκε/i)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Δοκίμασε ξανά/i })).toBeEnabled()

    await tick(10000)

    expect(screen.queryByText(/Η κατάσταση συνεργασίας δεν φορτώθηκε/i)).not.toBeInTheDocument()
    expect(screen.getByText(/Περιμένει συνεργάτη/i)).toBeInTheDocument()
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