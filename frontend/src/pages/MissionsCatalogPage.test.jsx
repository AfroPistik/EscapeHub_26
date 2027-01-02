import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { missionsApi } from '../api/missionsApi'
import { teamsApi } from '../api/teamsApi'
import MissionsCatalogPage from './MissionsCatalogPage'

const navigateMock = vi.fn()

vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual('react-router-dom')
  return {
    ...actual,
    useNavigate: () => navigateMock,
  }
})

vi.mock('../api/missionsApi', () => ({
  missionsApi: {
    getMissions: vi.fn(),
    startMission: vi.fn(),
    getActiveTeamSession: vi.fn(),
  },
}))

vi.mock('../api/teamsApi', () => ({
  teamsApi: {
    getMyTeams: vi.fn(),
  },
}))

const TEAMS = [
  { id: 3, name: 'Squad 3', role: 'OWNER' },
  { id: 8, name: 'Night Owls', role: 'MEMBER' },
]

const MISSIONS = [
  {
    id: 'villa-diodati',
    title: 'Βίλα Ντιοντάτι',
    description: 'Μυστήριο με βιβλίο και πορτρέτο.',
    difficulty: 'MEDIUM',
    estimatedMinutes: 45,
  },
]

const renderPage = (url = '/missions') =>
  render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/missions" element={<MissionsCatalogPage />} />
        <Route path="/sessions/:id" element={<div>Οθόνη αποστολής</div>} />
      </Routes>
    </MemoryRouter>,
  )

describe('MissionsCatalogPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    navigateMock.mockReset()
    teamsApi.getMyTeams.mockResolvedValue(TEAMS)
    missionsApi.getMissions.mockResolvedValue(MISSIONS)
    missionsApi.getActiveTeamSession.mockResolvedValue(null)
  })

  it('προεπιλέγει την ομάδα από το ?team=', async () => {
    renderPage('/missions?team=8')
    expect(await screen.findByRole('combobox')).toHaveValue('8')
  })

  it('εμφανίζει μήνυμα όταν η λίστα αποστολών είναι κενή', async () => {
    missionsApi.getMissions.mockResolvedValue([])
    renderPage()
    expect(await screen.findByText(/δεν υπάρχουν διαθέσιμες αποστολές/i)).toBeInTheDocument()
  })

  it('εμφανίζει αποστολές και ξεκινά νέα session με «Έναρξη»', async () => {
    missionsApi.startMission.mockResolvedValue({ id: 42, missionId: 'villa-diodati', teamId: 3, status: 'ACTIVE' })
    renderPage()
    const user = userEvent.setup()

    expect(await screen.findByText('Βίλα Ντιοντάτι')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /έναρξη/i }))

    await waitFor(() => {
      expect(missionsApi.startMission).toHaveBeenCalledWith('villa-diodati', 3)
      expect(navigateMock).toHaveBeenCalledWith('/sessions/42')
    })
  })

  it('δείχνει «Συνέχεια» και οδηγεί στην υπάρχουσα session αν υπάρχει ενεργή', async () => {
    missionsApi.getActiveTeamSession.mockResolvedValue({
      id: 7,
      teamId: 3,
      missionId: 'villa-diodati',
      status: 'ACTIVE',
    })
    renderPage()
    const user = userEvent.setup()

    const continueBtn = await screen.findByRole('button', { name: /συνέχεια/i })
    await user.click(continueBtn)

    expect(missionsApi.startMission).not.toHaveBeenCalled()
    expect(navigateMock).toHaveBeenCalledWith('/sessions/7')
  })

  it.each([
    [401, 'UNAUTHORIZED'],
    [403, 'NOT_A_MEMBER'],
    [404, 'NOT_FOUND'],
    [409, 'SESSION_NOT_ACTIVE'],
    [500, 'INTERNAL_ERROR'],
  ])('εμφανίζει φιλικό μήνυμα σφάλματος για %i (%s)', async (status, code) => {
    missionsApi.startMission.mockRejectedValue(new ApiError(status, { code, message: 'raw error' }))
    renderPage()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /έναρξη/i }))
    const alert = await screen.findByRole('alert')
    expect(alert).toBeInTheDocument()
    expect(alert).not.toHaveTextContent('raw error')
  })
})