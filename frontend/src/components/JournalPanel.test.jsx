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

    it('εμφανίζει τις καταχωρήσεις με τίτλο από το map και το όνομα του μέλους', () => {
        const entries = [
            { id: 1, evidenceId: 'ev-1', addedByUserId: 10, createdAt: '2026-12-16T10:00:00Z' },
        ]
        render(
            <JournalPanel
                entries={entries}
                usernames={{ 10: 'member-a' }}
                evidenceTitles={{ 'ev-1': 'Στοιχείο 1' }}
                onRefresh={vi.fn()}
            />,
        )
        expect(screen.getByText('Στοιχείο 1')).toBeInTheDocument()
        expect(screen.getByText('member-a')).toBeInTheDocument()
    })

    it('καλεί την ανανέωση όταν πατηθεί το κουμπί Ανανέωση', async () => {
        const onRefresh = vi.fn()
        render(<JournalPanel entries={[]} usernames={{}} onRefresh={onRefresh} />)
        await userEvent.click(screen.getByRole('button', { name: 'Ανανέωση' }))
        expect(onRefresh).toHaveBeenCalledTimes(1)
    })

    it('μπλοκάρει την υποβολή όταν λείπει επιλογή', async () => {
        const onCombine = vi.fn()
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

        await userEvent.click(screen.getByRole('button', { name: 'Σύνδεση' }))
        expect(await screen.findByRole('alert')).toHaveTextContent('Επίλεξε δύο στοιχεία για σύνδεση.')
        expect(onCombine).not.toHaveBeenCalled()
    })

    it('απενεργοποιεί στο δεύτερο select το στοιχείο που επιλέχθηκε στο πρώτο', async () => {
        const entries = [
            { id: 1, evidenceId: 'ev-1', addedByUserId: 10, createdAt: '' },
            { id: 2, evidenceId: 'ev-2', addedByUserId: 11, createdAt: '' },
        ]
        render(
            <JournalPanel
                entries={entries}
                usernames={{}}
                onRefresh={vi.fn()}
                onCombine={vi.fn()}
            />,
        )

        await userEvent.selectOptions(screen.getByLabelText('Πρώτο στοιχείο'), 'ev-1')
        const secondOptions = screen.getAllByRole('option', { name: 'ev-1' })
        const secondSelectOption = secondOptions.find(opt => opt.closest('#journal-combine-second'))
        expect(secondSelectOption).toBeDisabled()
    })

    it('στέλνει επιλεγμένα στοιχεία στη σύνδεση και εμφανίζει μήνυμα επιτυχίας', async () => {
        const onCombine = vi.fn().mockResolvedValueOnce('Επιτυχής σύνδεση! Ξεκλείδωσε: stage-final.')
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

        expect(await screen.findByRole('status')).toHaveTextContent('Επιτυχής σύνδεση! Ξεκλείδωσε: stage-final.')
        expect(onCombine).toHaveBeenCalledWith(['ev-1', 'ev-2'])
    })

    it('καθαρίζει το status όταν αλλάξει η επιλογή και εμφανίζει σφάλμα σε αποτυχία', async () => {
        const onCombine = vi
            .fn()
            .mockResolvedValueOnce('Ο συνδυασμός ολοκληρώθηκε.')
            .mockRejectedValueOnce(new Error('Αυτός ο συνδυασμός στοιχείων δεν είναι έγκυρος.'))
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
        expect(await screen.findByRole('status')).toBeInTheDocument()

        await user.selectOptions(screen.getByLabelText('Πρώτο στοιχείο'), 'ev-2')
        expect(screen.queryByRole('status')).not.toBeInTheDocument()

        await user.selectOptions(screen.getByLabelText('Δεύτερο στοιχείο'), 'ev-1')
        await user.click(screen.getByRole('button', { name: 'Σύνδεση' }))
        expect(await screen.findByRole('alert')).toHaveTextContent('Αυτός ο συνδυασμός στοιχείων δεν είναι έγκυρος.')
    })

    it('εξηγεί τη χρήση του', () => {
        render(<JournalPanel entries={[]} usernames={{}} />)
        expect(screen.getByText(/κοινό για όλη την ομάδα/)).toBeInTheDocument()
    })
})