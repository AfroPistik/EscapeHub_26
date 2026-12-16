import { test, expect } from 'vitest'
import { friendlyMessage } from './errors'

test('γνωστός κωδικός δίνει ελληνικό μήνυμα', () => {
    expect(friendlyMessage(401, { code: 'INVALID_CREDENTIALS', message: 'Bad credentials' }))
        .toBe('Λάθος email ή κωδικός.')
})

test('σφάλμα δικτύου (status 0)', () => {
    expect(friendlyMessage(0, null)).toContain('διακομιστή')
})

test('429, 502 και 503 δίνουν φιλικό μήνυμα και όχι σφάλμα server', () => {
    for (const status of [429, 502, 503]) {
        expect(friendlyMessage(status, { code: 'ANY', message: 'Internal error' })).not.toBe('Internal error')
    }
})

test('μήνυμα της εφαρμογής διατηρείται όταν ο κωδικός δεν είναι γνωστός', () => {
       expect(friendlyMessage(400, { code: 'SOME_UNMAPPED_CODE', message: 'Ο κωδικός πρόσκλησης είναι άκυρος.' }))
            .toBe('Ο κωδικός πρόσκλησης είναι άκυρος.')
})

test('κάθε άλλο σφάλμα server δίνει γενικό μήνυμα', () => {
    expect(friendlyMessage(500, { message: 'NullPointerException' })).toContain('διακομιστή')
})

test('χωρίς μήνυμα δίνει προεπιλογή', () => {
    expect(friendlyMessage(404, null)).toBe('Δεν βρέθηκε αυτό που ζήτησες.')
})
test('403 NOT_A_MEMBER δίνει φιλικό ελληνικό μήνυμα και όχι το αγγλικό του backend', () => {
    expect(friendlyMessage(403, { code: 'NOT_A_MEMBER', message: 'User is not a member of this team' }))
        .toBe('Δεν είσαι μέλος της ομάδας αυτής της αποστολής.')
})

test('κωδικοί ημερολογίου και απορρίψεων γρίφων έχουν φιλικό μήνυμα', () => {
    expect(friendlyMessage(409, { code: 'EVIDENCE_ALREADY_IN_JOURNAL', message: 'x' })).toContain('ημερολόγιο')
    expect(friendlyMessage(422, { code: 'INCORRECT_ANSWER', message: 'x' })).toContain('Λάθος απάντηση')
})
test('NOT_FOUND και FORBIDDEN δίνουν ελληνικό μήνυμα και όχι το αγγλικό του backend', () => {
    expect(friendlyMessage(404, { code: 'NOT_FOUND', message: 'Session not found' }))
        .toBe('Δεν βρέθηκε αυτό που ζήτησες.')
    expect(friendlyMessage(403, { code: 'FORBIDDEN', message: 'Access denied' }))
        .toBe('Δεν έχεις δικαίωμα να κάνεις αυτή την ενέργεια.')
})