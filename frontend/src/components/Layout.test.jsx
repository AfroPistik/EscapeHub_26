import { test, expect, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import Layout from './Layout'
import { useAuth } from '../auth/AuthContext'

vi.mock('../auth/AuthContext', () => ({ useAuth: vi.fn() }))

function renderLayout() {
    render(<MemoryRouter><Layout><p>περιεχόμενο</p></Layout></MemoryRouter>)
}

test('χωρίς χρήστη (π.χ. /login) δείχνει footer και όχι μενού', () => {
    useAuth.mockReturnValue({ user: null, logout: vi.fn() })
    renderLayout()
    expect(screen.getByRole('contentinfo')).toBeInTheDocument()
    expect(screen.queryByRole('navigation')).not.toBeInTheDocument()
})

test('με χρήστη δείχνει μενού από το registry', () => {
    useAuth.mockReturnValue({ user: { username: 'lia' }, logout: vi.fn() })
    renderLayout()
    expect(screen.getByRole('link', { name: 'Οι ομάδες μου' })).toBeInTheDocument()
})