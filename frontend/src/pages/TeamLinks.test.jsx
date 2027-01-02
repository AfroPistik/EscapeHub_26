import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import TeamDetailPage from './TeamDetailPage'

vi.mock('../api/teamsApi', () => ({
  teamsApi: {
    getTeamById: vi.fn().mockResolvedValue({ id: 3, name: 'Ομάδα', inviteCode: 'ABC' }),
    getMembers: vi.fn().mockResolvedValue([]),
  },
}))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => ({ user: { id: 1 } }) }))

describe('καθοδήγηση παίκτη', () => {
  it('η σελίδα ομάδας οδηγεί στις αποστολές', async () => {
    render(<MemoryRouter><TeamDetailPage /></MemoryRouter>)
    const link = await screen.findByRole('link', { name: /αποστολή/ })
    expect(link).toHaveAttribute('href', '/missions?team=3')
  })

})