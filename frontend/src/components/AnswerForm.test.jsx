import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import AnswerForm from './AnswerForm'

const FIRST = { id: 'a', label: 'Γρίφος Α' }
const SECOND = { id: 'b', label: 'Γρίφος Β' }

describe('AnswerForm: λίστα γρίφων', () => {
  it('δεν υποβάλλει γρίφο που έφυγε από τη λίστα', async () => {
    const onSubmit = vi.fn()
    const user = userEvent.setup()
    const { rerender } = render(<AnswerForm onSubmit={onSubmit} options={[FIRST, SECOND]} />)
    await user.selectOptions(screen.getByLabelText('Γρίφος'), 'a')
    rerender(<AnswerForm onSubmit={onSubmit} options={[SECOND]} />)
    await user.type(screen.getByLabelText('Απάντηση'), 'x')
    await user.click(screen.getByRole('button', { name: 'Υποβολή' }))
    expect(onSubmit).not.toHaveBeenCalled()
    expect(screen.getByRole('alert')).toHaveTextContent('Συμπλήρωσε τον γρίφο')
  })

  it('χωρίς ανοιχτό γρίφο δείχνει μήνυμα και όχι κωδικό', () => {
    render(<AnswerForm onSubmit={vi.fn()} options={[]} />)
    expect(screen.getByText('Δεν υπάρχει ανοιχτός γρίφος.')).toBeInTheDocument()
    expect(screen.queryByLabelText('Κωδικός γρίφου')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Υποβολή' })).toBeDisabled()
  })
})