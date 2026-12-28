import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App'
import { api, ApiError, fireUnauthorized } from '../api/client'
import { AuthProvider } from './AuthContext'

// Mock του API client: το πραγματικό wrapper (client.test.js) ελέγχεται ξεχωριστά.
// Εδώ το mock καλεί τον handler του 401 όπως θα έκανε το πραγματικό request().
vi.mock('../api/client', async importOriginal => {
  const actual = await importOriginal()
  const state = { handler: () => {} }
  return {
    ...actual,
    api: { get: vi.fn(), post: vi.fn(), delete: vi.fn() },
    setUnauthorizedHandler: fn => { state.handler = fn },
    fireUnauthorized: () => state.handler(),
  }
})

const USER = { id: 1, username: 'maria', email: 'maria@example.com' }
const SESSION = {
  id: 7, teamId: 3, missionId: 'villa-diodati', status: 'ACTIVE', progressPercent: 0,
  revealedEvidenceIds: ['ev-portrait'], unlockedStageIds: ['stage-portrait'], solvedPuzzleIds: [],
}
const CONTENT = {
  stages: [{ stageId: 'stage-portrait', title: 'Διαδρομή Πορτρέτου', puzzles: [
    { puzzleId: 'portrait-identify', description: 'Ποια είναι η γυναίκα του πορτρέτου;', solved: false, locked: false, missingPrerequisiteIds: [] },
  ] }],
  evidences: [{ evidenceId: 'ev-portrait', title: 'Πορτρέτο', content: 'Ορατό κείμενο' }],
}

function Where() {
  const l = useLocation()
  return <output data-testid="where">{l.pathname + l.search + l.hash}</output>
}

let sessionExpires

function mockBackend() {
  api.get.mockImplementation(async path => {
    if (path === '/users/me') return USER
    if (path === '/sessions/7') return SESSION
    if (path === '/sessions/7/routes') return []
    if (path === '/sessions/7/journal') return []
    if (path === '/teams/3/members') return []
    if (path === '/sessions/7/content') {
      if (sessionExpires) {
        sessionExpires = false // μετά το login η σύνδεση είναι ξανά έγκυρη
        fireUnauthorized()
        throw new ApiError(401, { code: 'UNAUTHORIZED', message: 'Απαιτείται σύνδεση' })
      }
      return CONTENT
    }
    throw new ApiError(404, { code: 'NOT_FOUND' })
  })
  api.post.mockImplementation(async path => {
    if (path === '/auth/login') return USER
    throw new ApiError(404, { code: 'NOT_FOUND' })
  })
}

const renderApp = entry => render(
  <MemoryRouter initialEntries={[entry]}>
    <AuthProvider><Where /><App /></AuthProvider>
  </MemoryRouter>,
)

describe('401 από API call', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    sessionExpires = false
    mockBackend()
  })

  it('οδηγεί στη σελίδα εισόδου, αδειάζει την οθόνη και μετά το login επιστρέφει στην αρχική διαδρομή', async () => {
    renderApp('/sessions/7?tab=journal#notes')
    await screen.findByRole('heading', { name: 'Αποστολή: villa-diodati' })

    // η σύνδεση λήγει: το επόμενο API call (εδώ η ανανέωση περιεχομένου μετά το άνοιγμα στοιχείου) δίνει 401
    api.post.mockImplementation(async path => {
      if (path === '/sessions/7/inspect') return {}
      if (path === '/auth/login') return USER
      throw new ApiError(404, {})
    })
    sessionExpires = true
    await userEvent.setup().click(await screen.findByRole('button', { name: 'Άνοιγμα στοιχείου Πορτρέτο' }))

    expect(await screen.findByRole('heading', { name: 'Είσοδος' })).toBeInTheDocument()
    expect(screen.getByTestId('where')).toHaveTextContent(/^\/login$/)
    expect(screen.getByRole('alert')).toHaveTextContent('Η σύνδεσή σου έληξε.')
    // τίποτα από την οθόνη αποστολής δεν μένει
    expect(screen.queryByText('Διαδρομή Πορτρέτου')).not.toBeInTheDocument()
    expect(screen.queryByText('Ορατό κείμενο')).not.toBeInTheDocument()

    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Email'), 'maria@example.com')
    await user.type(screen.getByLabelText('Κωδικός'), 'whatever-12345')
    await user.click(screen.getByRole('button', { name: 'Είσοδος' }))

    await waitFor(() => expect(screen.getByTestId('where')).toHaveTextContent('/sessions/7?tab=journal#notes'))
    expect(await screen.findByRole('heading', { name: 'Αποστολή: villa-diodati' })).toBeInTheDocument()
  })

  it('χωρίς σύνδεση από την αρχή: /login και μετά επιστροφή στη διαδρομή που ζητήθηκε', async () => {
    api.get.mockImplementation(async path => {
      if (path === '/users/me') throw new ApiError(401, { code: 'UNAUTHORIZED' })
      return mockBackend() // δεν χρησιμοποιείται πριν το login
    })
    renderApp('/sessions/7')
    expect(await screen.findByRole('heading', { name: 'Είσοδος' })).toBeInTheDocument()
    expect(screen.getByTestId('where')).toHaveTextContent(/^\/login$/)

    mockBackend()
    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Email'), 'maria@example.com')
    await user.type(screen.getByLabelText('Κωδικός'), 'whatever-12345')
    await user.click(screen.getByRole('button', { name: 'Είσοδος' }))
    await waitFor(() => expect(screen.getByTestId('where')).toHaveTextContent('/sessions/7'))
  })
})