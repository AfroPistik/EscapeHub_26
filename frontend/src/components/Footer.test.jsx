import { test, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import Footer from './Footer'

test('το footer δείχνει έκδοση και commit', () => {
    render(<Footer />)
    expect(screen.getByRole('contentinfo')).toHaveTextContent(/έκδοση .* commit/)
})