import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import JournalPanel from './JournalPanel'

describe('JournalPanel', () => {
    it('εμφανίζει μήνυμα όταν το ημερολόγιο είναι κενό', () => {
        render(<JournalPanel entries={[]} usernames={{}} onRefresh={vi.fn()} />)
        expect(screen.getByRole('heading', { name: 'Ημερολόγιο (0)' })).toBeInTheDocument()
        expect(screen.getByText('Το ημερολόγιο είναι κενό.')).toBeInTheDocument()
    })

    it('εμφανίζει τις καταχωρήσεις και το όνομα του μέλους που τις πρόσθεσε', () => {
        const entries = [
            { id: 1, evidenceId: 'ev-1', addedByUserId: 10, createdAt: '2026-12-16T10:00:00Z' },
        ]
        render(<JournalPanel entries={entries} usernames={{ 10: 'member-a' }} onRefresh={vi.fn()} />)
        expect(screen.getByText('ev-1')).toBeInTheDocument()
        expect(screen.getByText('member-a')).toBeInTheDocument()
    })

    it('καλεί την ανανέωση όταν πατηθεί το κουμπί Ανανέωση', async () => {
        const onRefresh = vi.fn()
        render(<JournalPanel entries={[]} usernames={{}} onRefresh={onRefresh} />)
        await userEvent.click(screen.getByRole('button', { name: 'Ανανέωση' }))
        expect(onRefresh).toHaveBeenCalledTimes(1)
    })

    it('στέλνει επιλεγμένα στοιχεία στη σύνδεση και εμφανίζει μήνυμα επιτυχίας', async () => {
        const onCombine = vi.fn().mockResolvedValueOnce({ message: 'Επιτυχής σύνδεση.' })
        const entries = [
            { id: 1, evidenceId: 'ev-1', addedByUserId: 10, createdAt: '' },
            { id: 2, evidenceId: 'ev-2', addedByUserId: 11, createdAt: '' },
        ]

        render(
            <JournalPanel
                entries={entries}
                usernames={{}}
                onRefresh={vi.fn()}
                onCombine={onCombine}
            />,
        )

        const user = userEvent.setup()
        await user.selectOptions(screen.getByLabelText('Πρώτο στοιχείο'), 'ev-1')
        await user.selectOptions(screen.getByLabelText('Δεύτερο στοιχείο'), 'ev-2')
        await user.click(screen.getByRole('button', { name: 'Σύνδεση' }))

        expect(await screen.findByRole('status')).toHaveTextContent('Επιτυχής σύνδεση.')
        expect(onCombine).toHaveBeenCalledWith(['ev-1', 'ev-2'])
    })

    it('εμφανίζει μήνυμα σφάλματος σε μη έγκυρο συνδυασμό', async () => {
        const onCombine = vi.fn().mockRejectedValueOnce(new Error('Μη έγκυρος συνδυασμός.'))
        const entries = [
            { id: 1, evidenceId: 'ev-1', addedByUserId: 10, createdAt: '' },
            { id: 2, evidenceId: 'ev-2', addedByUserId: 11, createdAt: '' },
        ]

        render(
            <JournalPanel
                entries={entries}
                usernames={{}}
                onRefresh={vi.fn()}
                onCombine={onCombine}
            />,
        )

        const user = userEvent.setup()
        await user.selectOptions(screen.getByLabelText('Πρώτο στοιχείο'), 'ev-1')
        await user.selectOptions(screen.getByLabelText('Δεύτερο στοιχείο'), 'ev-2')
        await user.click(screen.getByRole('button', { name: 'Σύνδεση' }))

        expect(await screen.findByRole('alert')).toHaveTextContent('Μη έγκυρος συνδυασμός.')
    })
})