import { describe, expect, it } from 'vitest'
import { emptyContent, sanitizeContent } from './lockedContent'

const SESSION = { revealedEvidenceIds: ['ev-open'], unlockedStageIds: ['stage-a'] }

const RAW = {
    stages: [
        {
            stageId: 'stage-a', title: 'Α',
            puzzles: [
                { puzzleId: 'p1', description: 'ΟΡΑΤΗ ΠΕΡΙΓΡΑΦΗ', solved: false, locked: false, missingPrerequisiteIds: [] },
                { puzzleId: 'p2', description: 'ΚΡΥΦΗ ΠΕΡΙΓΡΑΦΗ', solved: false, locked: true, missingPrerequisiteIds: ['p1'], answer: 'ΛΥΣΗ' },
            ],
        },
        { stageId: 'stage-secret', title: 'Κλειδωμένο στάδιο', puzzles: [{ puzzleId: 'p9', description: 'ΚΡΥΦΟ ΣΤΑΔΙΟ', locked: false }] },
    ],
    evidences: [
        { evidenceId: 'ev-open', title: 'Ανοιχτό', content: 'ΟΡΑΤΟ ΚΕΙΜΕΝΟ' },
        { evidenceId: 'ev-locked', title: 'Κλειδωμένο στοιχείο', content: 'ΚΡΥΦΟ ΚΕΙΜΕΝΟ' },
    ],
}

describe('sanitizeContent', () => {
    it('κρατά μόνο τα στοιχεία που έχουν αποκαλυφθεί', () => {
        const out = sanitizeContent(RAW, SESSION)
        expect(out.evidences.map(e => e.evidenceId)).toEqual(['ev-open'])
        expect(JSON.stringify(out)).not.toContain('ΚΡΥΦΟ ΚΕΙΜΕΝΟ')
        expect(JSON.stringify(out)).not.toContain('Κλειδωμένο στοιχείο')
    })

    it('κλειδωμένος γρίφος δεν κρατά περιγραφή ούτε άλλα πεδία', () => {
        const out = sanitizeContent(RAW, SESSION)
        const locked = out.stages[0].puzzles[1]
        expect(locked).toEqual({ puzzleId: 'p2', solved: false, locked: true, missingPrerequisiteIds: ['p1'] })
        expect(JSON.stringify(out)).not.toContain('ΚΡΥΦΗ ΠΕΡΙΓΡΑΦΗ')
        expect(JSON.stringify(out)).not.toContain('ΛΥΣΗ')
    })

    it('στάδιο που δεν έχει ξεκλειδωθεί δεν κρατιέται', () => {
        const out = sanitizeContent(RAW, SESSION)
        expect(out.stages.map(s => s.stageId)).toEqual(['stage-a'])
        expect(JSON.stringify(out)).not.toContain('ΚΡΥΦΟ ΣΤΑΔΙΟ')
    })

    it('χωρίς λίστα αποκαλυμμένων στοιχείων δεν κρατιέται κανένα στοιχείο', () => {
        expect(sanitizeContent(RAW, {}).evidences).toEqual([])
        expect(sanitizeContent(RAW, null).evidences).toEqual([])
    })

    it('άκυρη απάντηση δίνει κενό περιεχόμενο', () => {
        expect(sanitizeContent(null, SESSION)).toEqual(emptyContent())
        expect(sanitizeContent('x', SESSION)).toEqual(emptyContent())
    })
})