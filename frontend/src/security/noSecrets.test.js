// @vitest-environment node
import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

// E10/E15 (#247): αυτόματος έλεγχος αναζήτησης στον κώδικα του frontend.
// Δεν ελέγχονται τα αρχεία tests (έχουν ψεύτικα δεδομένα).
// Η διαδρομή βγαίνει από τη θέση του αρχείου, όχι από τον φάκελο που τρέχουν τα tests.
const FRONTEND = fileURLToPath(new URL('../..', import.meta.url))

function listFiles(dir) {
    return readdirSync(dir).flatMap(name => {
        const full = join(dir, name)
        return statSync(full).isDirectory() ? listFiles(full) : [full]
    })
}

const sources = [
    ...listFiles(join(FRONTEND, 'src')).filter(f => /\.(jsx?|tsx?)$/.test(f) && !/\.test\./.test(f)),
    ...listFiles(join(FRONTEND, 'mock')),
    join(FRONTEND, 'index.html'),
    join(FRONTEND, 'vite.config.js'),
].map(file => ({ file, text: readFileSync(file, 'utf8') }))

const find = regex => sources.filter(s => regex.test(s.text)).map(s => s.file)

describe('δεν υπάρχουν μυστικά στον κώδικα του frontend', () => {
    it('βρίσκει αρχεία να ελέγξει', () => {
        expect(sources.length).toBeGreaterThan(10)
    })

    it('χωρίς κλειδιά API ή tokens', () => {
        expect(find(/api[_-]?key\s*[:=]\s*['"`][^'"`]+['"`]/i)).toEqual([])
        expect(find(/\bsk-[A-Za-z0-9]{20,}/)).toEqual([])
        expect(find(/\bAKIA[0-9A-Z]{16}\b/)).toEqual([])
        expect(find(/Bearer\s+[A-Za-z0-9._-]{10,}/)).toEqual([])
        expect(find(/\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\./)).toEqual([]) // JWT
    })

    it('χωρίς κωδικούς γραμμένους μέσα στον κώδικα', () => {
        // τιμή χωρίς κενά, μόνο λατινικοί χαρακτήρες/σύμβολα (τα ελληνικά μηνύματα και ετικέτες δεν μετράνε)
        expect(find(/(password|passwd|secret)\s*[:=]\s*['"`][A-Za-z0-9!@#$%^&*_+=.-]{6,}['"`]/i)).toEqual([])
    })

    it('χωρίς αποθήκευση στον browser (localStorage, sessionStorage, IndexedDB, cookies, Cache API)', () => {
        expect(find(/\b(localStorage|sessionStorage|indexedDB)\b/)).toEqual([])
        expect(find(/document\.cookie/)).toEqual([])
        expect(find(/\bcaches\.(open|match)\b/)).toEqual([])
    })
})