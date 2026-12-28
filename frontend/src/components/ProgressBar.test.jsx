import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import ProgressBar from './ProgressBar'

describe('ProgressBar', () => {
  it('0%: δείχνει κενή μπάρα με σωστά aria και χωρίς ένδειξη ολοκλήρωσης', () => {
    render(<ProgressBar percent={0} />)
    const bar = screen.getByRole('progressbar', { name: 'Πρόοδος αποστολής' })
    expect(bar).toHaveAttribute('aria-valuenow', '0')
    expect(bar).toHaveAttribute('aria-valuemin', '0')
    expect(bar).toHaveAttribute('aria-valuemax', '100')
    expect(screen.getByText('0%')).toBeInTheDocument()
    expect(screen.getByTestId('progress-fill')).toHaveStyle({ width: '0%' })
    expect(screen.queryByTestId('progress-complete')).not.toBeInTheDocument()
  })

  it('ενδιάμεση τιμή (40%): ενημερώνει κείμενο, aria και πλάτος', () => {
    render(<ProgressBar percent={40} />)
    const bar = screen.getByRole('progressbar')
    expect(bar).toHaveAttribute('aria-valuenow', '40')
    expect(bar).toHaveAttribute('aria-valuetext', '40%')
    expect(screen.getByText('40%')).toBeInTheDocument()
    expect(screen.getByTestId('progress-fill')).toHaveStyle({ width: '40%' })
    expect(screen.queryByTestId('progress-complete')).not.toBeInTheDocument()
  })

  it('100%: δείχνει ένδειξη ολοκλήρωσης', () => {
    render(<ProgressBar percent={100} />)
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '100')
    expect(screen.getByText('100%')).toBeInTheDocument()
    expect(screen.getByTestId('progress-complete')).toHaveTextContent('η αποστολή ολοκληρώθηκε')
  })

  it('null: ουδέτερη κατάσταση, χωρίς «0%», χωρίς progressbar και χωρίς σφάλμα', () => {
    render(<ProgressBar percent={null} />)
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    expect(screen.queryByText(/0%/)).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByText('Δεν είναι διαθέσιμη ακόμα')).toBeInTheDocument()
  })

  it('undefined ή μη αριθμός: επίσης ουδέτερη κατάσταση', () => {
    const { rerender } = render(<ProgressBar />)
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    rerender(<ProgressBar percent={Number.NaN} />)
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
  })

  it('τιμές εκτός ορίων φράσσονται στο 0–100', () => {
    const { rerender } = render(<ProgressBar percent={150} />)
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '100')
    rerender(<ProgressBar percent={-5} />)
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '0')
  })

  it('η τιμή ενημερώνεται όταν αλλάζει το percent, χωρίς ανανέωση', () => {
    const { rerender } = render(<ProgressBar percent={40} />)
    rerender(<ProgressBar percent={60} />)
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '60')
    expect(screen.getByText('60%')).toBeInTheDocument()
  })
})